package com.zombicity.client.boss;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.zombicity.ZombiCity;
import com.zombicity.entity.boss.BossKind;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Musica de los jefes ("GameChanger OST", de Carameii): la entrada suena una vez y luego se repite solo el cuerpo de la
 * cancion, sin corte. El jefe final lleva la version completa; los demas, una parte mas contenida.
 */
public final class BossMusic extends AbstractTickableSoundInstance {
    /** Donde vuelve y donde termina el bucle de cada archivo, en muestras (44100 por segundo). */
    public enum Track {
        NORMAL("boss_music", 103635, 3590129),
        FINAL("boss_music_final", 1503810, 6989623);

        public final ResourceLocation id;
        public final long loopStart, loopEnd;

        Track(String id, long loopStart, long loopEnd) {
            this.id = new ResourceLocation(ZombiCity.MODID, id);
            this.loopStart = loopStart;
            this.loopEnd = loopEnd;
        }

        public static Track of(BossKind kind) {
            return kind == BossKind.SHADE ? FINAL : NORMAL;
        }
    }

    private static final float FADE = 1.0F / 40;
    public final Track track;
    private boolean fading;

    public BossMusic(Track track) {
        // (sin registrar el sonido: asi un servidor con la version anterior sigue aceptando a este cliente)
        super(SoundEvent.createVariableRangeEvent(track.id), SoundSource.MUSIC, RandomSource.create());
        this.track = track;
        looping = true;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
    }

    /** true: se va apagando en 2 s; false: vuelve a subir (el jefe seguia ahi). */
    public void setFading(boolean fading) {
        this.fading = fading;
    }

    @Override
    public void tick() {
        volume = fading ? volume - FADE : Math.min(1.0F, volume + FADE * 2);
        if (volume <= 0) stop();
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new LoopStream(sound.getPath(), track.loopStart, track.loopEnd);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor());
    }

    /** Lee hasta el final del bucle y sigue, sin hueco, desde su principio (abierto ya de antes en otro hilo). */
    static final class LoopStream implements AudioStream {
        private final ResourceLocation file;
        private final AudioFormat format;
        private final long start, end;
        private AudioStream now;
        private CompletableFuture<AudioStream> next;
        /** Bytes que faltan para el final del bucle. */
        private long left;

        LoopStream(ResourceLocation file, long loopStart, long loopEnd) throws IOException {
            this.file = file;
            now = open();
            format = now.getFormat();
            start = loopStart * format.getFrameSize();
            end = loopEnd * format.getFrameSize();
            left = end;
            next = prepare();
        }

        private AudioStream open() throws IOException {
            return new OggAudioStream(Minecraft.getInstance().getResourceManager().open(file));
        }

        private CompletableFuture<AudioStream> prepare() {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    AudioStream s = open();
                    Rest rest = new Rest(s);
                    long skip = start;
                    while (skip > 0) {
                        ByteBuffer b = s.read(1 << 16);
                        if (!b.hasRemaining()) break;
                        if (b.remaining() > skip) {
                            b.position(b.position() + (int) skip);
                            rest.first = b;
                            break;
                        }
                        skip -= b.remaining();
                    }
                    return rest;
                } catch (IOException e) {
                    throw new CompletionException(e);
                }
            }, Util.backgroundExecutor());
        }

        @Override
        public AudioFormat getFormat() {
            return format;
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            ByteBuffer out = BufferUtils.createByteBuffer(size + 16384);
            while (out.position() < size) {
                ByteBuffer b = now.read(size - out.position());
                boolean ended = !b.hasRemaining();
                if (b.remaining() >= left) {
                    b.limit(b.position() + (int) left);
                    ended = true;
                }
                left -= b.remaining();
                if (b.remaining() > out.remaining()) out = grow(out, b.remaining());
                out.put(b);
                if (ended) {
                    now.close();
                    now = next.join();
                    next = prepare();
                    left = end - start;
                }
            }
            return out.flip();
        }

        private static ByteBuffer grow(ByteBuffer out, int more) {
            return BufferUtils.createByteBuffer(out.position() + more + 16384).put(out.flip());
        }

        @Override
        public void close() throws IOException {
            now.close();
            next.thenAcceptAsync(s -> {
                try {
                    s.close();
                } catch (IOException ignored) {
                }
            }, Util.backgroundExecutor());
        }
    }

    /** Un archivo ya adelantado: primero lo que sobro del ultimo trozo leido y despues lo demas. */
    private static final class Rest implements AudioStream {
        private final AudioStream in;
        private ByteBuffer first;

        Rest(AudioStream in) {
            this.in = in;
        }

        @Override
        public AudioFormat getFormat() {
            return in.getFormat();
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            if (first == null) return in.read(size);
            ByteBuffer b = first;
            first = null;
            return b;
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}
