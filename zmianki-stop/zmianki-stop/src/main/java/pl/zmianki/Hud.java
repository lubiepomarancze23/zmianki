package pl.zmianki;

import java.util.LinkedHashMap;
import java.util.Map;

/** Położenie elementów HUD-u, ustawiane przeciąganiem w HudEditScreen. */
final class Hud {
    /** Czy otwarty jest edytor: wtedy elementy pokazują przykładową zawartość. */
    static boolean editing;

    /** Ostatnio narysowane prostokąty: x, y, szerokość, wysokość. */
    static final Map<String, int[]> BOXES = new LinkedHashMap<>();

    private Hud() {}

    /**
     * Lewy górny róg elementu. Zapisane położenie to promile wolnego miejsca,
     * więc element przy krawędzi zostaje przy niej po zmianie rozmiaru okna.
     */
    static int[] place(String id, int w, int h, int screenW, int screenH, int defX, int defY) {
        int fx = Visuals.S.get(id + ".hudx", -1), fy = Visuals.S.get(id + ".hudy", -1);
        int freeW = Math.max(0, screenW - w), freeH = Math.max(0, screenH - h);
        int x = fx < 0 ? defX : Math.round(freeW * fx / 1000f);
        int y = fy < 0 ? defY : Math.round(freeH * fy / 1000f);
        x = Math.max(0, Math.min(x, freeW));
        y = Math.max(0, Math.min(y, freeH));
        BOXES.put(id, new int[]{x, y, w, h});
        return new int[]{x, y};
    }

    static void move(String id, int x, int y, int screenW, int screenH) {
        int[] box = BOXES.get(id);
        if (box == null) return;
        int freeW = Math.max(1, screenW - box[2]), freeH = Math.max(1, screenH - box[3]);
        Visuals.S.set(id + ".hudx", Math.max(0, Math.min(1000, Math.round(x * 1000f / freeW))));
        Visuals.S.set(id + ".hudy", Math.max(0, Math.min(1000, Math.round(y * 1000f / freeH))));
    }

    static void reset() {
        for (String id : new String[]{"keys", "potions", "watermark", "targethud", "combo", "percent", "hearts"}) {
            Visuals.S.set(id + ".hudx", -1);
            Visuals.S.set(id + ".hudy", -1);
        }
        Visuals.S.save();
    }
}
