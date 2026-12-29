package pl.zmianki;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Własne cząsteczki w wybranych kształtach, rysowane jako pełne figury. */
public final class Bits {
    static final String[] NAMES = {"Gwiazdki", "Serca", "Diamenty", "Kółka", "Śnieżynki",
            "Trójkąty", "Iskry", "Kwiatki", "Słońca", "Plusy", "Pierścienie", "Mix"};
    private static final Random R = new Random();

    private record Bit(Vec3d pos, Vec3d speed, double gravity, long born, int life, int shape, int color, float size) {}

    private static final List<Bit> BITS = new ArrayList<>();

    static void clear() {
        BITS.clear();
    }

    private static void add(Bit bit) {
        if (BITS.size() >= 900) BITS.remove(0);
        BITS.add(bit);
    }

    /** "Mix" losuje kształt dla każdej cząsteczki osobno. */
    private static int mix(int shape) {
        return shape == NAMES.length - 1 ? R.nextInt(NAMES.length - 1) : shape;
    }

    /** Wybuch: kształty rozlatują się na boki i opadają. */
    static void burst(int shape, int color, int count, double x, double y, double z, double power, float size) {
        for (int i = 0; i < count; i++) {
            Vec3d speed = new Vec3d((R.nextDouble() - 0.5) * power, R.nextDouble() * power,
                    (R.nextDouble() - 0.5) * power);
            add(new Bit(new Vec3d(x, y, z), speed, -3, System.currentTimeMillis(),
                    600 + R.nextInt(500), mix(shape), color, size));
        }
    }

    /** Pojedynczy kształt, który powoli się unosi albo opada. */
    static void drift(int shape, int color, double x, double y, double z, double fall, float size) {
        Vec3d speed = new Vec3d((R.nextDouble() - 0.5) * 0.3, fall, (R.nextDouble() - 0.5) * 0.3);
        add(new Bit(new Vec3d(x, y, z), speed, 0, System.currentTimeMillis(),
                2500 + R.nextInt(1500), mix(shape), color, size));
    }

    static void render(VertexConsumer out, Matrix4f m, Camera camera) {
        long now = System.currentTimeMillis();
        BITS.removeIf(b -> now - b.born() >= b.life());
        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.getRotation());
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.getRotation());
        Vec3d cam = camera.getPos();
        for (Bit b : BITS) {
            double t = (now - b.born()) / 1000.0;
            float left = 1 - (now - b.born()) / (float) b.life();
            Vec3d c = b.pos().add(b.speed().multiply(t)).add(0, b.gravity() * t * t / 2, 0).subtract(cam);
            int color = ((int) (255 * Math.min(1, left * 2)) << 24) | b.color();
            int points = switch (b.shape()) {
                case 0 -> 10;
                case 2 -> 4;
                case 4, 9 -> 12;
                case 5 -> 3;
                case 6 -> 8;
                case 7 -> 30;
                case 8 -> 24;
                default -> 16;
            };
            if (b.shape() == 10) { // pierścień
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8, d = (i + 1) * Math.PI / 8;
                    for (double[] v : new double[][]{{a, 1}, {d, 1}, {d, 0.65}, {a, 0.65}}) {
                        double r = b.size() * v[1];
                        vertex(out, m, c, right, up, (float) (Math.sin(v[0]) * r), (float) (Math.cos(v[0]) * r), color);
                    }
                }
                continue;
            }
            for (int i = 0; i < points; i++) {
                vertex(out, m, c, right, up, 0, 0, color);
                point(out, m, c, right, up, b, i, points, color);
                point(out, m, c, right, up, b, i + 1, points, color);
                vertex(out, m, c, right, up, 0, 0, color);
            }
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, Vec3d c, Vector3f right, Vector3f up,
                              Bit b, int i, int points, int color) {
        double a = i * Math.PI * 2 / points;
        double r = b.size();
        double x, y;
        if (b.shape() == 1) { // serce
            x = Math.pow(Math.sin(a), 3) * r;
            y = (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) / 16 * r;
        } else {
            if (b.shape() == 0 && i % 2 == 1) r *= 0.45;
            if (b.shape() == 4 && i % 2 == 1) r *= 0.22;
            if (b.shape() == 6) r *= i % 2 == 1 ? 0.18 : 1.4;
            if (b.shape() == 7) r *= 0.45 + 0.65 * Math.abs(Math.sin(a * 2.5));
            if (b.shape() == 8 && i % 2 == 1) r *= 0.65;
            x = Math.sin(a) * r;
            y = Math.cos(a) * r;
            if (b.shape() == 9) { // plus
                double[][] plus = {{-.3, 1}, {.3, 1}, {.3, .3}, {1, .3}, {1, -.3}, {.3, -.3},
                        {.3, -1}, {-.3, -1}, {-.3, -.3}, {-1, -.3}, {-1, .3}, {-.3, .3}};
                x = plus[i % 12][0] * b.size();
                y = plus[i % 12][1] * b.size();
            }
            if (b.shape() == 2) x *= 0.65;
        }
        vertex(out, m, c, right, up, (float) x, (float) y, color);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3d c, Vector3f right, Vector3f up,
                               float x, float y, int color) {
        out.vertex(m, (float) c.x + right.x * x + up.x * y, (float) c.y + right.y * x + up.y * y,
                (float) c.z + right.z * x + up.z * y).color(color);
    }
}
