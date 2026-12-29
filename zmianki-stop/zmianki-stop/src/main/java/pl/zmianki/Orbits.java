package pl.zmianki;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Target ESP: trzy świecące smugi latające wokół celu. */
final class Orbits {
    private Orbits() {}

    static void render(VertexConsumer out, Matrix4f m, Vec3d at, float r, float height, double time, int rgb) {
        int parts = 28;
        for (int orbit = 0; orbit < 3; orbit++) {
            double phase = orbit * Math.PI * 2 / 3;
            Vec3d last = point(at, r, height, time, phase);
            for (int i = 1; i <= parts; i++) {
                Vec3d next = point(at, r, height, time - i * 0.022, phase);
                double fade = 1 - (i - 1) / (double) parts;
                double thinner = 1 - i / (double) parts;
                Glow.line(out, m, last, next, 0.11 * fade, 0.11 * thinner, rgb, (int) (255 * fade));
                last = next;
            }
        }
    }

    private static Vec3d point(Vec3d at, float r, float height, double time, double phase) {
        double a = time * 4 + phase;
        double y = height * (0.5 + 0.42 * Math.sin(time * 2.3 + phase * 2));
        return at.add(Math.cos(a) * r, y, Math.sin(a) * r);
    }
}
