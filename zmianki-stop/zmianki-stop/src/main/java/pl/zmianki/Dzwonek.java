package pl.zmianki;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Jedno "dzyń" jak z prawdziwego dzwonka, liczone w kodzie (bez pliku z dźwiękiem). */
final class Dzwonek {
    private static final int RATE = 44100;
    /** częstotliwość, głośność, jak szybko cichnie */
    private static final double[][] TONES = {
            {880, 1.00, 3}, {883, 0.40, 3}, {1760, 0.20, 5}, {2430, 0.06, 8}};

    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "dzwonek");
        t.setDaemon(true);
        return t;
    });

    private Dzwonek() {}

    static byte[] samples(float volume) {
        byte[] data = new byte[(int) (RATE * 1.2) * 2];
        for (int i = 0; i < data.length / 2; i++) {
            double t = i / (double) RATE, v = 0;
            for (double[] tone : TONES) {
                v += tone[1] * Math.exp(-t * tone[2]) * Math.sin(2 * Math.PI * tone[0] * t);
            }
            // miękki początek i koniec, żeby nie trzaskało
            v *= Math.min(1, t / 0.015) * Math.min(1, (1.2 - t) / 0.1);
            int s = (int) (v / 3.3 * volume * 32000);
            data[i * 2] = (byte) s;
            data[i * 2 + 1] = (byte) (s >> 8);
        }
        return data;
    }

    /** Dźwięki liczone w kodzie: skeet, pop, bąbelek, moneta, laser, bonk, dzyń. */
    static byte[] synth(int kind, float volume) {
        double length = new double[]{0.09, 0.11, 0.16, 0.35, 0.18, 0.22, 0.45}[kind];
        byte[] data = new byte[(int) (RATE * length) * 2];
        java.util.Random r = new java.util.Random(1);
        double phase = 0;
        for (int i = 0; i < data.length / 2; i++) {
            double t = i / (double) RATE;
            double freq = switch (kind) {
                case 0 -> 2100;
                case 1 -> 520 * Math.exp(-t * 14) + 140;
                case 2 -> 320 + t * 5200;
                case 3 -> t < 0.07 ? 988 : 1319;
                case 4 -> 2600 * Math.exp(-t * 14) + 200;
                case 5 -> 230;
                default -> 2093;
            };
            phase += 2 * Math.PI * freq / RATE;
            double v = Math.sin(phase);
            if (kind == 0) v = v * 0.6 + (r.nextDouble() * 2 - 1) * Math.exp(-t * 120);
            if (kind == 5) v += 0.5 * Math.sin(phase * 2.76);
            if (kind == 6) v += 0.4 * Math.sin(phase * 1.5);
            double fade = new double[]{55, 30, 16, 9, 12, 18, 10}[kind];
            v *= Math.exp(-t * fade) * Math.min(1, t / 0.002) * Math.min(1, (length - t) / 0.01);
            int s = (int) (Math.max(-1, Math.min(1, v * 0.7)) * volume * 30000);
            data[i * 2] = (byte) s;
            data[i * 2 + 1] = (byte) (s >> 8);
        }
        return data;
    }

    static void play(float volume, float pitch) {
        play(samples(volume), pitch);
    }

    static void play(byte[] data, float pitch) {
        PLAYER.execute(() -> {
            try {
                Clip clip = AudioSystem.getClip();
                clip.open(new AudioFormat(RATE * pitch, 16, 1, true, false), data, 0, data.length);
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) clip.close();
                });
                clip.start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
}
