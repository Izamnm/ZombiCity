package com.zombicity.client;

import com.zombicity.ModConfigs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/** Boton "Config" de La Grieta en la lista de mods: opciones de accesibilidad. */
public class AccessibilityScreen extends Screen {
    private final Screen parent;

    public AccessibilityScreen(Screen parent) {
        super(Component.translatable("zombicity.access.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 125, y = height / 4 + 10;
        addToggle(ModConfigs.REDUCE_FLASHES, "reduce_flashes", x, y);
        addToggle(ModConfigs.SOFT_DARKNESS, "soft_darkness", x, y + 26);
        addToggle(ModConfigs.REDUCED_PARTICLES, "reduced_particles", x, y + 52);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 100, y + 100, 200, 20).build());
    }

    private void addToggle(ForgeConfigSpec.BooleanValue value, String key, int x, int y) {
        addRenderableWidget(CycleButton.onOffBuilder(ModConfigs.b(value))
                .withTooltip(v -> Tooltip.create(Component.translatable("zombicity.access." + key + ".desc")))
                .create(x, y, 250, 20, Component.translatable("zombicity.access." + key), (button, on) -> {
                    value.set(on);
                    value.save();
                    AccessibilityClient.sendPrefs();
                }));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 4 - 16, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }
}
