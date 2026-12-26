package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.sounds.SoundSource;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Eigene Töne: .wav-Dateien aus config/wynnpath/sounds, höchstens zehn Sekunden. Copyright (c) 2026 WynnPath. */
public final class Sounds {
    private static volatile boolean playing;

    private Sounds() {}

    private static Path folder() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("wynnpath").resolve("sounds");
    }

    /** Dateinamen im Ordner; legt ihn beim ersten Mal an. */
    static List<String> files() {
        try {
            Files.createDirectories(folder());
            try (Stream<Path> all = Files.list(folder())) {
                return all.map(p -> p.getFileName().toString()).filter(n -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".wav")).sorted().limit(100).toList();
            }
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Der nächste Name in der Liste; leer, wenn sie leer ist. */
    public static String next(List<String> files, String now) {
        return files.isEmpty() ? "" : files.get((files.indexOf(now) + 1) % files.size());
    }

    static void play(String name) {
        if (name == null || name.isEmpty() || playing || !files().contains(name)) return;
        float volume = McUtils.mc().options.getFinalSoundSourceVolume(SoundSource.MASTER);
        if (volume <= 0) return;
        File file = folder().resolve(name).toFile();
        playing = true;
        Thread thread = new Thread(() -> {
            try {
                stream(file, volume);
            } catch (Exception e) {
                System.err.println("WynnPath: Ton " + name + " nicht abspielbar: " + e);
            } finally {
                playing = false;
            }
        }, "WynnPath-Ton");
        thread.setDaemon(true);
        thread.start();
    }

    private static void stream(File file, float volume) throws Exception {
        try (AudioInputStream raw = AudioSystem.getAudioInputStream(file)) {
            AudioFormat f = raw.getFormat();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16, f.getChannels(), f.getChannels() * 2, f.getSampleRate(), false);
            try (AudioInputStream in = AudioSystem.getAudioInputStream(pcm, raw); SourceDataLine line = AudioSystem.getSourceDataLine(pcm)) {
                line.open(pcm);
                line.start();
                byte[] buffer = new byte[4096 / pcm.getFrameSize() * pcm.getFrameSize()];
                long left = (long) (pcm.getFrameRate() * pcm.getFrameSize() * 10);
                for (int n; left > 0 && (n = in.read(buffer)) > 0; left -= n) {
                    louder(buffer, n, volume);
                    line.write(buffer, 0, n);
                }
                line.drain();
            }
        }
    }

    /** Lautstärke auf 16-Bit-Werte (kleines Ende zuerst) anwenden. */
    public static void louder(byte[] data, int n, float volume) {
        for (int i = 0; i + 1 < n; i += 2) {
            int v = Math.round((short) (data[i] & 0xFF | data[i + 1] << 8) * Math.min(1, volume));
            data[i] = (byte) v;
            data[i + 1] = (byte) (v >> 8);
        }
    }
}
