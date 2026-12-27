package pl.zmianki;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Duch, który po zabiciu powoli wylatuje znad gracza. */
final class Duch {
    private static final int LIFE = 3500;
    private static final float R = 0.4f;

    private record Ghost(Vec3d pos, long born) {}

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    private Duch() {}

    static void spawn(Vec3d pos) {
        GHOSTS.add(new Ghost(pos.add(0, 1.2, 0), System.currentTimeMillis()));
    }

    static void clear() {
        GHOSTS.clear();
    }

    static void render(VertexConsumer out, Matrix4f m, Camera camera) {
        long now = System.currentTimeMillis();
        GHOSTS.removeIf(g -> now - g.born() >= LIFE);
        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.getRotation());
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.getRotation());
        Vector3f front = new Vector3f(0, 0, 1).rotate(camera.getRotation());
        for (Ghost g : GHOSTS) {
            float age = (now - g.born()) / (float) LIFE;
            float time = (now - g.born()) / 1000f;
            // unosi się o 3 kratki, lekko kołysząc, i na końcu znika
            Vec3d c = g.pos().add(0, age * 3, 0).subtract(camera.getPos())
                    .add(new Vec3d(right.x, right.y, right.z).multiply(Math.sin(time * 2.5) * 0.15));
            float fade = Math.min(1, age * 8) * Math.min(1, (1 - age) * 2.5f);
            int body = ((int) (190 * fade) << 24) | 0xEAF6FF;
            int eyes = ((int) (230 * fade) << 24) | 0x14141F;

            int parts = 24;
            for (int i = 0; i < parts; i++) {
                float x1 = -R + 2 * R * i / parts, x2 = -R + 2 * R * (i + 1) / parts;
                quad(out, m, c, right, up, x1, bottom(x1, time), x2, bottom(x2, time), x2, top(x2), x1, top(x1), body);
            }
            Vec3d face = c.add(front.x * 0.02, front.y * 0.02, front.z * 0.02);
            for (float x : new float[]{-0.17f, 0.07f}) {
                quad(out, m, face, right, up, x, 0.45f, x + 0.1f, 0.45f, x + 0.1f, 0.62f, x, 0.62f, eyes);
            }
            quad(out, m, face, right, up, -0.06f, 0.24f, 0.06f, 0.24f, 0.06f, 0.36f, -0.06f, 0.36f, eyes);
        }
    }

    /** Okrągła głowa. */
    private static float top(float x) {
        return 0.5f + (float) Math.sqrt(Math.max(0, R * R - x * x));
    }

    /** Falujący dół. */
    private static float bottom(float x, float time) {
        return (float) Math.sin(x * 22 + time * 7) * 0.08f;
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vec3d c, Vector3f right, Vector3f up,
                             float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4,
                             int color) {
        vertex(out, m, c, right, up, x1, y1, color);
        vertex(out, m, c, right, up, x2, y2, color);
        vertex(out, m, c, right, up, x3, y3, color);
        vertex(out, m, c, right, up, x4, y4, color);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3d c, Vector3f right, Vector3f up,
                               float x, float y, int color) {
        out.vertex(m, (float) c.x + right.x * x + up.x * y, (float) c.y + right.y * x + up.y * y,
                (float) c.z + right.z * x + up.z * y).color(color);
    }
}
