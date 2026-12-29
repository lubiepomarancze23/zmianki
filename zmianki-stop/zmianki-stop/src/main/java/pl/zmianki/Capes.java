package pl.zmianki;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;

/** Peleryny widoczne tylko u nas. Plik peleryny to pionowy pasek klatek 120x192. */
public final class Capes {
    public static final String[] NAMES = {"Brak", "Shark", "Runy", "Tai", "Las", "Wąż", "Portal",
            "Kanji", "Kot", "Kosmos", "Chmury", "Marmur"};
    private static final int S = 12, W = 10 * S, H = 16 * S;
    private static final long FRAME_MS = 80;

    private static final NativeImage[] STRIPS = new NativeImage[NAMES.length];
    private static final NativeImageBackedTexture[] TEXTURES = new NativeImageBackedTexture[NAMES.length];
    private static final int[] SHOWN = new int[NAMES.length];

    private Capes() {}

    static int selected() {
        return Visuals.opt("cape.sel", 0, NAMES.length);
    }

    static void select(int i) {
        Visuals.S.set("cape.sel", i);
        Visuals.S.save();
    }

    /** Wybrana peleryna albo null. */
    public static Identifier current() {
        return texture(selected());
    }

    /** Tekstura peleryny z aktualną klatką animacji. */
    static Identifier texture(int i) {
        if (i == 0) return null;
        Identifier id = Identifier.of("zmianki", "cape_live/" + i);
        if (TEXTURES[i] == null) {
            if (STRIPS[i] == null) {
                Identifier file = Identifier.of("zmianki", "textures/cape/" + i + ".png");
                try (InputStream in = MinecraftClient.getInstance().getResourceManager().open(file)) {
                    STRIPS[i] = NativeImage.read(in);
                } catch (Exception e) {
                    return null;
                }
            }
            TEXTURES[i] = new NativeImageBackedTexture(new NativeImage(64 * S, 32 * S, true));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, TEXTURES[i]);
            SHOWN[i] = -1;
        }
        int frame = (int) (System.currentTimeMillis() / FRAME_MS % (STRIPS[i].getHeight() / H));
        if (frame != SHOWN[i]) {
            NativeImage to = TEXTURES[i].getImage();
            int y = frame * H;
            // peleryna: przód, tył, boki i góra
            copy(STRIPS[i], to, y, S, S, W, H);
            copy(STRIPS[i], to, y, 12 * S, S, W, H);
            copy(STRIPS[i], to, y, 0, S, S, H);
            copy(STRIPS[i], to, y, 11 * S, S, S, H);
            copy(STRIPS[i], to, y, S, 0, W, S);
            // elytra
            copy(STRIPS[i], to, y, 24 * S, 2 * S, W, H);
            copy(STRIPS[i], to, y, 36 * S, 2 * S, W, H);
            TEXTURES[i].upload();
            SHOWN[i] = frame;
        }
        return id;
    }

    private static void copy(NativeImage from, NativeImage to, int fromY, int x, int y, int w, int h) {
        from.copyRect(to, 0, fromY, x, y, w, h, false, false);
    }
}
