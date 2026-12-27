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

    static void play(float volume, float pitch) {
        PLAYER.execute(() -> {
            try {
                byte[] data = samples(volume);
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
