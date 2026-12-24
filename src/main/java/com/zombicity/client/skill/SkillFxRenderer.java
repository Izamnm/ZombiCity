package com.zombicity.client.skill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.SkillFx;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Efectos 3D de las runas legendarias:
 * - estela: una cinta de sombra (dos planos cruzados) del punto de salida al de llegada, que se adelgaza;
 * - tajo: una media luna de luz que gira alrededor del jugador;
 * - cupula: media esfera de runas que late (Dominio del Monarca);
 * - columna: cilindro de luz que sube del piso (Autoridad, marca del Intercambio, Sigilo).
 */
public class SkillFxRenderer extends EntityRenderer<SkillFx> {
    private static final ResourceLocation BEAM = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/beam.png");
    private static final ResourceLocation SLASH = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/slash.png");
    private static final ResourceLocation DOME = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/dome.png");
    private static final ResourceLocation GLOW = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/circle_glow.png");

    private static final ResourceLocation WHITE = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/white.png");
    private static final ResourceLocation ORB = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;

    public SkillFxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
        blocks = ctx.getBlockRenderDispatcher();
    }

    /**
     * Cuanto se ve un efecto que rodea al jugador desde adentro: si la camara esta dentro de la burbuja, la cupula
     * o la columna, el efecto casi desaparece para no tapar la vista (los demas lo siguen viendo completo).
     */
    private static float insideFade(Vec3 center, float radius, boolean horizontalOnly) {
        Vec3 cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = cam.x - center.x, dy = horizontalOnly ? 0 : cam.y - center.y, dz = cam.z - center.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d >= radius + 0.6D) return 1.0F;
        if (d <= radius - 0.4D) return 0.22F;
        return (float) (0.22D + 0.78D * (d - (radius - 0.4D)));
    }

    @Override
    public void render(SkillFx fx, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = fx.tickCount + pt;
        float life = fx.getLife();
        int col = fx.getColor();
        float r = FxDraw.red(col), g = FxDraw.green(col), b = FxDraw.blue(col);
        switch (fx.getKind()) {
            case SkillFx.TRAIL -> trail(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.SLASH -> slash(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.DOME -> dome(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.PILLAR -> pillar(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.VORTEX -> vortex(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.SPHERE -> sphere(fx, t, pt, life, pose, buffers, r, g, b);
            case SkillFx.SPIKE -> spike(fx, t, life, pose, buffers);
            case SkillFx.METEOR -> meteor(fx, t, life, pose, buffers, r, g, b);
            case SkillFx.CROSS -> cross(fx, t, life, pose, buffers, r, g, b);
            default -> {}
        }
        super.render(fx, yaw, pt, pose, buffers, light);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v,
                            float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FxDraw.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }

    // ------------------------------------------------------------------ estela

    private void trail(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        Vec3 d = fx.getDelta();
        float len = (float) d.length();
        if (len < 0.1F) return;
        float k = Mth.clamp(1.0F - t / life, 0.0F, 1.0F);
        float w = fx.getRadius() * (0.3F + 0.7F * k);
        pose.pushPose();
        float yawDeg = (float) Math.toDegrees(Mth.atan2(d.x, d.z));
        float pitchDeg = (float) Math.toDegrees(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        pose.mulPose(Axis.XP.rotationDegrees(-pitchDeg));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float scroll = t * 0.15F;
        // dos planos cruzados a lo largo de Z: oscuro por fuera, color en el centro
        for (int plane = 0; plane < 2; plane++) {
            for (int layer = 0; layer < 2; layer++) {
                float ww = layer == 0 ? w : w * 0.4F;
                float cr = layer == 0 ? r * 0.5F : 1.0F, cg = layer == 0 ? g * 0.5F : 1.0F, cb = layer == 0 ? b * 0.6F : 1.0F;
                float a = (layer == 0 ? 0.85F : 0.9F) * k;
                float ax = plane == 0 ? ww : 0, ay = plane == 0 ? 0 : ww;
                // la punta de llegada mas ancha que la de salida (como una sombra que corre)
                put(vc, m, n, -ax * 0.3F, -ay * 0.3F, 0, 0, scroll, cr, cg, cb, a * 0.3F);
                put(vc, m, n, ax * 0.3F, ay * 0.3F, 0, 1, scroll, cr, cg, cb, a * 0.3F);
                put(vc, m, n, ax, ay, len, 1, scroll + len * 0.3F, cr, cg, cb, a);
                put(vc, m, n, -ax, -ay, len, 0, scroll + len * 0.3F, cr, cg, cb, a);
            }
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ tajo circular

    private void slash(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float k = Mth.clamp(t / life, 0.0F, 1.0F);
        float fade = 1.0F - k * k;
        float rad = fx.getRadius() * (0.75F + 0.25F * k);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-fx.getYRot() - k * 300.0F));
        pose.mulPose(Axis.XP.rotationDegrees(8.0F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(SLASH));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int seg = 28;
        float arc = Mth.PI * 1.5F;
        for (int ring = 0; ring < 2; ring++) {
            float inner = rad * (ring == 0 ? 0.62F : 0.82F), outer = rad * (ring == 0 ? 1.0F : 0.95F);
            float cr = ring == 0 ? r : 1, cg = ring == 0 ? g : 1, cb = ring == 0 ? b : 1;
            float a = (ring == 0 ? 0.9F : 0.8F) * fade;
            for (int i = 0; i < seg; i++) {
                float a0 = arc * i / seg, a1 = arc * (i + 1) / seg;
                float u0 = (float) i / seg, u1 = (float) (i + 1) / seg;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                // u = 0 es el filo de adelante (brillante), u = 1 la cola (se desvanece)
                put(vc, m, n, c0 * inner, 0, s0 * inner, u0, 1, cr, cg, cb, a);
                put(vc, m, n, c0 * outer, 0, s0 * outer, u0, 0, cr, cg, cb, a);
                put(vc, m, n, c1 * outer, 0, s1 * outer, u1, 0, cr, cg, cb, a);
                put(vc, m, n, c1 * inner, 0, s1 * inner, u1, 1, cr, cg, cb, a);
            }
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ cupula

    private void dome(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float in = Mth.clamp(t / 10.0F, 0.0F, 1.0F), out = Mth.clamp((life - t) / 12.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0) return;
        float rad = fx.getRadius() * (0.3F + 0.7F * in);
        a *= insideFade(fx.getPosition(0), rad, true);
        float pulse = 0.8F + 0.2F * Mth.sin(t * 0.25F);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(DOME));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int lon = 32, lat = 10;
        float spin = t * 0.004F;
        for (int j = 0; j < lat; j++) {
            float p0 = Mth.HALF_PI * j / lat, p1 = Mth.HALF_PI * (j + 1) / lat;
            float y0 = Mth.sin(p0) * rad, y1 = Mth.sin(p1) * rad, r0 = Mth.cos(p0) * rad, r1 = Mth.cos(p1) * rad;
            // mas visible abajo (el borde) y casi transparente arriba
            float a0 = a * pulse * (0.55F - 0.4F * j / lat), a1 = a * pulse * (0.55F - 0.4F * (j + 1) / lat);
            for (int i = 0; i < lon; i++) {
                float q0 = Mth.TWO_PI * i / lon, q1 = Mth.TWO_PI * (i + 1) / lon;
                float u0 = i * 0.5F + spin * 40, u1 = (i + 1) * 0.5F + spin * 40;
                float v0 = j * 0.5F, v1 = (j + 1) * 0.5F;
                put(vc, m, n, Mth.cos(q0) * r0, y0, Mth.sin(q0) * r0, u0, v0, r, g, b, a0);
                put(vc, m, n, Mth.cos(q0) * r1, y1, Mth.sin(q0) * r1, u0, v1, r, g, b, a1);
                put(vc, m, n, Mth.cos(q1) * r1, y1, Mth.sin(q1) * r1, u1, v1, r, g, b, a1);
                put(vc, m, n, Mth.cos(q1) * r0, y0, Mth.sin(q1) * r0, u1, v0, r, g, b, a0);
            }
        }
        // borde que brilla en el piso
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        for (int i = 0; i < lon; i++) {
            float q0 = Mth.TWO_PI * i / lon, q1 = Mth.TWO_PI * (i + 1) / lon;
            float h = 1.2F * pulse;
            put(glow, m, n, Mth.cos(q0) * rad, 0, Mth.sin(q0) * rad, i * 0.25F, 1, 1, 1, 1, a * 0.9F);
            put(glow, m, n, Mth.cos(q0) * rad, h, Mth.sin(q0) * rad, i * 0.25F, 0, r, g, b, 0);
            put(glow, m, n, Mth.cos(q1) * rad, h, Mth.sin(q1) * rad, (i + 1) * 0.25F, 0, r, g, b, 0);
            put(glow, m, n, Mth.cos(q1) * rad, 0, Mth.sin(q1) * rad, (i + 1) * 0.25F, 1, 1, 1, 1, a * 0.9F);
        }
    }

    // ------------------------------------------------------------------ columna de luz

    private void pillar(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float in = Mth.clamp(t / 5.0F, 0.0F, 1.0F), out = Mth.clamp((life - t) / 8.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0) return;
        float rad = fx.getRadius();
        a *= insideFade(fx.getPosition(0), rad + 0.2F, true);
        float h = 3.2F * in * (0.9F + 0.1F * Mth.sin(t * 0.4F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int seg = 16;
        for (int layer = 0; layer < 2; layer++) {
            float rr = layer == 0 ? rad : rad * 0.45F;
            float cr = layer == 0 ? r : 1, cg = layer == 0 ? g : 1, cb = layer == 0 ? b : 1;
            float aa = a * (layer == 0 ? 0.75F : 0.6F);
            for (int i = 0; i < seg; i++) {
                float q0 = Mth.TWO_PI * i / seg, q1 = Mth.TWO_PI * (i + 1) / seg;
                float u0 = i * 0.25F + t * 0.05F, u1 = (i + 1) * 0.25F + t * 0.05F;
                put(vc, m, n, Mth.cos(q0) * rr, 0, Mth.sin(q0) * rr, u0, 1, cr, cg, cb, aa);
                put(vc, m, n, Mth.cos(q0) * rr, h, Mth.sin(q0) * rr, u0, 0, cr, cg, cb, 0);
                put(vc, m, n, Mth.cos(q1) * rr, h, Mth.sin(q1) * rr, u1, 0, cr, cg, cb, 0);
                put(vc, m, n, Mth.cos(q1) * rr, 0, Mth.sin(q1) * rr, u1, 1, cr, cg, cb, aa);
            }
        }
    }

    // ------------------------------------------------------------------ esfera (lat/long)

    private static void ball(VertexConsumer vc, Matrix4f m, Matrix3f n, float rad, int lon, int lat, float uScroll,
                             float r, float g, float b, float a) {
        for (int j = 0; j < lat; j++) {
            float p0 = -Mth.HALF_PI + Mth.PI * j / lat, p1 = -Mth.HALF_PI + Mth.PI * (j + 1) / lat;
            float y0 = Mth.sin(p0) * rad, y1 = Mth.sin(p1) * rad, r0 = Mth.cos(p0) * rad, r1 = Mth.cos(p1) * rad;
            for (int i = 0; i < lon; i++) {
                float q0 = Mth.TWO_PI * i / lon, q1 = Mth.TWO_PI * (i + 1) / lon;
                float u0 = i * 0.5F + uScroll, u1 = (i + 1) * 0.5F + uScroll, v0 = j * 0.5F, v1 = (j + 1) * 0.5F;
                put(vc, m, n, Mth.cos(q0) * r0, y0, Mth.sin(q0) * r0, u0, v0, r, g, b, a);
                put(vc, m, n, Mth.cos(q0) * r1, y1, Mth.sin(q0) * r1, u0, v1, r, g, b, a);
                put(vc, m, n, Mth.cos(q1) * r1, y1, Mth.sin(q1) * r1, u1, v1, r, g, b, a);
                put(vc, m, n, Mth.cos(q1) * r0, y0, Mth.sin(q1) * r0, u1, v0, r, g, b, a);
            }
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Matrix3f n, float inner, float outer, int seg, float spin,
                             float r, float g, float b, float a) {
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg + spin, a1 = Mth.TWO_PI * (i + 1) / seg + spin;
            float u0 = (float) i / seg, u1 = (float) (i + 1) / seg;
            put(vc, m, n, Mth.cos(a0) * inner, 0, Mth.sin(a0) * inner, u0, 1, r, g, b, a);
            put(vc, m, n, Mth.cos(a0) * outer, 0, Mth.sin(a0) * outer, u0, 0, r, g, b, a);
            put(vc, m, n, Mth.cos(a1) * outer, 0, Mth.sin(a1) * outer, u1, 0, r, g, b, a);
            put(vc, m, n, Mth.cos(a1) * inner, 0, Mth.sin(a1) * inner, u1, 1, r, g, b, a);
        }
    }

    // ------------------------------------------------------------------ vortice: hoyo negro con disco que gira

    private void vortex(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float in = Mth.clamp(t / 8.0F, 0.0F, 1.0F), out = Mth.clamp((life - t) / 6.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0) return;
        float rad = fx.getRadius();
        // nucleo negro
        pose.pushPose();
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        ball(buffers.getBuffer(RenderType.entityTranslucent(WHITE)), m, n, 0.85F * in, 16, 10, 0, 0.02F, 0.0F, 0.05F, 0.97F * a);
        ball(buffers.getBuffer(RenderType.entityTranslucentEmissive(ORB)), m, n, 1.05F * in, 16, 10, t * 0.02F, r, g, b, 0.35F * a);
        // discos de acrecion inclinados
        for (int k = 0; k < 2; k++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(k == 0 ? 14.0F : -22.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(k == 0 ? 8.0F : -6.0F));
            Matrix4f mm = pose.last().pose();
            Matrix3f nn = pose.last().normal();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(SLASH));
            float spin = -t * (k == 0 ? 0.35F : 0.5F);
            ring(vc, mm, nn, 1.1F, rad * 0.75F * in, 32, spin, r, g, b, 0.85F * a);
            ring(vc, mm, nn, 1.0F, rad * 0.45F * in, 32, spin * 1.4F, 1, 0.85F, 1, 0.7F * a);
            pose.popPose();
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ burbuja de la Barrera (sigue al jugador)

    private void sphere(SkillFx fx, float t, float pt, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float in = Mth.clamp(t / 5.0F, 0.0F, 1.0F), out = Mth.clamp((life - t) / 10.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0) return;
        pose.pushPose();
        var target = fx.level().getEntity(fx.getFollow());
        Vec3 center = (target != null ? target.getPosition(pt) : fx.getPosition(pt)).add(0, 0.95D, 0);
        float fade = insideFade(center, fx.getRadius(), false);
        a *= fade;
        if (target != null) {
            double fx0 = Mth.lerp(pt, fx.xo, fx.getX()), fy0 = Mth.lerp(pt, fx.yo, fx.getY()), fz0 = Mth.lerp(pt, fx.zo, fx.getZ());
            double tx = Mth.lerp(pt, target.xo, target.getX()), ty = Mth.lerp(pt, target.yo, target.getY()), tz = Mth.lerp(pt, target.zo, target.getZ());
            pose.translate(tx - fx0, ty - fy0, tz - fz0);
        }
        pose.translate(0, 0.95F, 0);
        float pulse = 1.0F + 0.04F * Mth.sin(t * 0.5F);
        // parpadea los ultimos 2 segundos
        float blink = life - t < 40 && ((int) t / 3) % 2 == 0 ? 0.4F : 1.0F;
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        // burbuja azul transparente con runas; el relleno solo se ve desde afuera
        ball(buffers.getBuffer(RenderType.entityTranslucentEmissive(DOME)), m, n, fx.getRadius() * pulse * in, 24, 14, t * 0.01F,
                r, g, b, 0.5F * a * blink);
        if (fade > 0.9F) ball(buffers.getBuffer(RenderType.entityTranslucentEmissive(ORB)), m, n, fx.getRadius() * 0.98F * in, 16, 10, 0,
                r * 0.6F, g * 0.8F, b, 0.08F * a * blink);
        pose.popPose();
    }

    // ------------------------------------------------------------------ pico de piedra que sale del piso

    private void spike(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers) {
        float rise = Mth.clamp(t / 3.0F, 0.0F, 1.0F);
        float sink = Mth.clamp((life - t) / 6.0F, 0.0F, 1.0F);
        float h = Math.min(rise, sink);
        if (h <= 0) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(fx.getYRot()));
        pose.translate(0, -3.2F * (1.0F - h), 0);
        pose.scale(1.4F, 1.0F, 1.4F);
        pose.translate(-0.5F, 0, -0.5F);
        var base = net.minecraft.world.level.block.Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, net.minecraft.core.Direction.UP);
        var parts = new net.minecraft.world.level.block.state.properties.DripstoneThickness[]{
                net.minecraft.world.level.block.state.properties.DripstoneThickness.BASE,
                net.minecraft.world.level.block.state.properties.DripstoneThickness.MIDDLE,
                net.minecraft.world.level.block.state.properties.DripstoneThickness.FRUSTUM,
                net.minecraft.world.level.block.state.properties.DripstoneThickness.TIP};
        int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(fx.level(), fx.blockPosition().above());
        for (int i = 0; i < parts.length; i++) {
            blocks.renderSingleBlock(base.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.THICKNESS, parts[i]), pose, buffers,
                    light, OverlayTexture.NO_OVERLAY);
            pose.translate(0, 1, 0);
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ meteoro: bloque de magma en llamas que cae

    private void meteor(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float k = Mth.clamp(t / life, 0.0F, 1.0F);
        if (k >= 1.0F) return;
        Vec3 d = fx.getDelta().scale(1.0F - k * k); // acelera al caer
        pose.pushPose();
        pose.translate(d.x, d.y + 0.8F, d.z);
        // estela de fuego hacia atras
        pose.pushPose();
        Vec3 back = fx.getDelta().normalize();
        float yawDeg = (float) Math.toDegrees(Mth.atan2(back.x, back.z));
        float pitchDeg = (float) Math.toDegrees(Mth.atan2(back.y, Math.sqrt(back.x * back.x + back.z * back.z)));
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        pose.mulPose(Axis.XP.rotationDegrees(-pitchDeg));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float len = 7.0F, w = 1.1F;
        for (int plane = 0; plane < 2; plane++) {
            float ax = plane == 0 ? w : 0, ay = plane == 0 ? 0 : w;
            put(vc, m, n, -ax, -ay, 0, 0, t * 0.2F, 1, 0.85F, 0.3F, 0.95F);
            put(vc, m, n, ax, ay, 0, 1, t * 0.2F, 1, 0.85F, 0.3F, 0.95F);
            put(vc, m, n, ax * 0.2F, ay * 0.2F, len, 1, t * 0.2F + 2, r, g * 0.5F, b * 0.3F, 0);
            put(vc, m, n, -ax * 0.2F, -ay * 0.2F, len, 0, t * 0.2F + 2, r, g * 0.5F, b * 0.3F, 0);
        }
        pose.popPose();
        // halo y bloque girando
        FxDraw.cube(buffers.getBuffer(RenderType.entityTranslucentEmissive(ORB)), pose, 1.3F, 1.0F, 0.55F, 0.15F, 0.55F);
        pose.mulPose(Axis.YP.rotationDegrees(t * 25.0F));
        pose.mulPose(Axis.XP.rotationDegrees(t * 18.0F));
        pose.scale(1.5F, 1.5F, 1.5F);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(), pose, buffers,
                FxDraw.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    // ------------------------------------------------------------------ X del Corte Dimensional (y la grieta que queda)

    private void cross(SkillFx fx, float t, float life, PoseStack pose, MultiBufferSource buffers, float r, float g, float b) {
        float draw = Mth.clamp(t / 3.0F, 0.0F, 1.0F);
        float flash = Mth.clamp(1.0F - (t - 3.0F) / 8.0F, 0.0F, 1.0F);
        if (com.zombicity.client.AccessibilityClient.reduceFlashes()) flash = Math.min(flash, 0.35F);
        float out = Mth.clamp((life - t) / 8.0F, 0.0F, 1.0F);
        float len = fx.getRadius() * 2.0F;
        pose.pushPose();
        pose.translate(0, 1.0F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-fx.getYRot()));
        VertexConsumer slash = buffers.getBuffer(RenderType.entityTranslucentEmissive(SLASH));
        VertexConsumer rift = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int k = 0; k < 2; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k == 0 ? 45.0F : -45.0F));
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            float l = len * draw;
            // el corte brillante (se desvanece rapido)
            lens(slash, m, n, l, 0.55F, r, g, b, 0.95F * flash * out);
            lens(slash, m, n, l, 0.2F, 1, 1, 1, 0.9F * flash * out);
            // la grieta oscura que queda abierta
            lens(rift, m, n, l * 0.92F, 0.12F + 0.03F * Mth.sin(t * 0.8F), 0.06F, 0.0F, 0.12F, 0.95F * out);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Lente (huso) en el plano XY de largo 2*len y ancho maximo 2*w, por las dos caras. */
    private static void lens(VertexConsumer vc, Matrix4f m, Matrix3f n, float len, float w, float r, float g, float b, float a) {
        if (a <= 0.01F || len <= 0.01F) return;
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            float x0 = -len + 2 * len * i / seg, x1 = -len + 2 * len * (i + 1) / seg;
            float w0 = w * (1 - (x0 / len) * (x0 / len)), w1 = w * (1 - (x1 / len) * (x1 / len));
            float u0 = Math.abs(x0) / len, u1 = Math.abs(x1) / len;
            for (int side = 0; side < 2; side++) {
                float z = side == 0 ? 0.01F : -0.01F;
                put(vc, m, n, x0, -w0, z, u0, 1, r, g, b, a);
                put(vc, m, n, x1, -w1, z, u1, 1, r, g, b, a);
                put(vc, m, n, x1, w1, z, u1, 0, r, g, b, a);
                put(vc, m, n, x0, w0, z, u0, 0, r, g, b, a);
            }
        }
    }

    /** La cupula y la estela son mas grandes que la entidad: se dibujan aunque el centro quede fuera de la vista. */
    @Override
    public boolean shouldRender(SkillFx fx, Frustum frustum, double x, double y, double z) {
        return fx.distanceToSqr(x, y, z) < 96 * 96;
    }

    @Override
    public ResourceLocation getTextureLocation(SkillFx fx) {
        return GLOW;
    }
}
