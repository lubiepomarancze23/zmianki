package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;

import java.nio.file.Files;
import java.nio.file.Path;

/** Ustawienia wszystkich efektów oraz rzeczy rysowane na ekranie (procenty, klawisze, celownik). */
public final class Visuals {

    public static final class Settings {
        boolean percent;
        java.util.Map<String, Integer> opt = new java.util.HashMap<>();

        int get(String key, int def) {
            return opt == null ? def : opt.getOrDefault(key, def);
        }

        void set(String key, int value) {
            if (opt == null) opt = new java.util.HashMap<>();
            opt.put(key, value);
        }

        public void save() {
            try {
                Files.writeString(FILE, new Gson().toJson(this));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("zmianki-visuals.json");
    static final Settings S = load();

    static final String[] COLOR_NAMES = {"Fiolet", "Błękit", "Róż", "Zieleń", "Czerwień", "Złoto", "Biały", "Tęcza"};
    static final int[] COLORS = {0xA855F7, 0x22D3EE, 0xFF4FD8, 0x4ADE80, 0xFF4444, 0xFFD700, 0xFFFFFF};

    /** Skala z suwaka: 1.0 to normalna, zakres 0.5-1.5. */
    static float scale(String id) {
        return MathHelper.clamp(S.get(id + ".scale", 100), 50, 150) / 100f;
    }

    private static Settings load() {
        try {
            Settings s = new Gson().fromJson(Files.readString(FILE), Settings.class);
            return s != null ? s : new Settings();
        } catch (Exception e) {
            return new Settings();
        }
    }

    static boolean on(String id) {
        return S.get(id + ".on", 0) == 1;
    }

    static void toggle(String id) {
        S.set(id + ".on", on(id) ? 0 : 1);
        S.save();
    }

    static int opt(String key, int def, int count) {
        return Math.floorMod(S.get(key, def), count);
    }

    static int color(String key, int def) {
        int custom = S.get(key + ".rgb", -1);
        if (custom >= 0) return custom;
        int i = opt(key, def, COLOR_NAMES.length);
        if (i < COLORS.length) return COLORS[i];
        float hue = (System.currentTimeMillis() % 3000) / 3000f;
        return MathHelper.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    /** Czy zamiast zwykłego celownika rysować własny. */
    public static boolean customCrosshair() {
        return on("cross") && MinecraftClient.getInstance().options.getPerspective().isFirstPerson();
    }

    /** Własny kolor nieba albo null, gdy zostaje zwykły. */
    public static Integer skyColor() {
        Integer preset = Sky.color();
        if (preset != null) return preset;
        if (!on("sky") || opt("sky.color", 0, COLOR_NAMES.length + 1) == COLOR_NAMES.length) return null;
        return 0xFF000000 | color("sky.color", 0);
    }

    /** Własna pora dnia albo null, gdy zostaje ta z serwera. */
    public static Long time() {
        int i = opt("sky.time", 0, 5);
        if (!on("sky")) return null;
        if (i == 0) return Sky.time();
        return new long[]{6000L, 12500L, 14000L, 18000L}[i - 1];
    }

    static void init() {
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> hud(ctx));
        Effects.init();
        Extras.init();
        Sky.init();
        HitColor.init();
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (customCrosshair()) crosshair(ctx, w / 2, h / 2);
        if (on("keys")) keys(ctx, client, w, h);
        Extras.hud(ctx, client, w, h);
        if (S.percent) percent(ctx, client, w, h);
    }

    private static void percent(DrawContext ctx, MinecraftClient client, int w, int h) {
        Double p = null;
        if (client.targetedEntity instanceof PlayerEntity other && !other.isInvisible()) {
            ItemStack sword = other.getMainHandStack();
            if (sword.isIn(ItemTags.SWORDS)) p = Guard.percent(sword);
        }
        if (p == null && !Hud.editing) return;
        double value = p == null ? 50 : p;
        String text = "§l" + (value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value)) + "%";
        float s = 1.5f * scale("percent");
        int bw = (int) (client.textRenderer.getWidth(text) * s), bh = (int) (9 * s);
        int[] at = Hud.place("percent", bw, bh, w, h, w / 2 - bw / 2, h / 2 + 12);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(at[0], at[1], 0);
        ctx.getMatrices().scale(s, s, 1);
        ctx.drawTextWithShadow(client.textRenderer, text, 0, 0, 0xFF000000 | color("percent.color", 5));
        ctx.getMatrices().pop();
    }

    private static void crosshair(DrawContext ctx, int x, int y) {
        int c = 0xFF000000 | color("cross.color", 1);
        int len = Math.round(5 * scale("cross"));
        int gap = opt("cross.gap", 1, 4) * 2;
        switch (opt("cross.shape", 0, 6)) {
            case 0 -> { // krzyżyk
                ctx.fill(x - gap - len, y, x - gap, y + 1, c);
                ctx.fill(x + gap + 1, y, x + gap + 1 + len, y + 1, c);
                ctx.fill(x, y - gap - len, x + 1, y - gap, c);
                ctx.fill(x, y + gap + 1, x + 1, y + gap + 1 + len, c);
            }
            case 1 -> ctx.fill(x - 1, y - 1, x + 2, y + 2, c); // kropka
            case 2 -> { // kółko
                double r = len + gap / 2.0;
                for (int a = 0; a < 360; a += 10) {
                    int px = x + (int) Math.round(Math.cos(Math.toRadians(a)) * r);
                    int py = y + (int) Math.round(Math.sin(Math.toRadians(a)) * r);
                    ctx.fill(px, py, px + 1, py + 1, c);
                }
            }
            case 3 -> { // X
                for (int i = gap + 1; i <= gap + len; i++) {
                    ctx.fill(x - i, y - i, x - i + 1, y - i + 1, c);
                    ctx.fill(x + i, y - i, x + i + 1, y - i + 1, c);
                    ctx.fill(x - i, y + i, x - i + 1, y + i + 1, c);
                    ctx.fill(x + i, y + i, x + i + 1, y + i + 1, c);
                }
            }
            case 5 -> { // pełny X bez przerwy w środku
                for (int i = -len; i <= len; i++) {
                    ctx.fill(x + i, y + i, x + i + 1, y + i + 1, c);
                    ctx.fill(x + i, y - i, x + i + 1, y - i + 1, c);
                }
            }
            default -> { // ramka
                int r = len + gap / 2;
                ctx.fill(x - r, y - r, x + r + 1, y - r + 1, c);
                ctx.fill(x - r, y + r, x + r + 1, y + r + 1, c);
                ctx.fill(x - r, y - r, x - r + 1, y + r + 1, c);
                ctx.fill(x + r, y - r, x + r + 1, y + r + 1, c);
            }
        }
    }

    private static void keys(DrawContext ctx, MinecraftClient client, int w, int h) {
        float s = scale("keys");
        int bw = (int) (64 * s), bh = (int) (84 * s);
        int[] at = Hud.place("keys", bw, bh, w, h, 6, 48);
        int x = at[0], y = at[1];
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(s, s, 1);
        key(ctx, client, client.options.forwardKey, "W", 22, 0, 20);
        key(ctx, client, client.options.leftKey, "A", 0, 22, 20);
        key(ctx, client, client.options.backKey, "S", 22, 22, 20);
        key(ctx, client, client.options.rightKey, "D", 44, 22, 20);
        key(ctx, client, client.options.attackKey, "LPM", 0, 44, 31);
        key(ctx, client, client.options.useKey, "PPM", 33, 44, 31);
        key(ctx, client, client.options.jumpKey, "SPACJA", 0, 66, 64);
        ctx.getMatrices().pop();
    }

    private static void key(DrawContext ctx, MinecraftClient client, KeyBinding key, String name, int x, int y, int w) {
        int c = color("keys.color", 0);
        boolean down = key.isPressed();
        ctx.fill(x, y, x + w, y + 20, down ? 0xE0000000 | c : 0x90000000);
        ctx.fill(x, y + 19, x + w, y + 20, 0xFF000000 | c);
        ctx.drawCenteredTextWithShadow(client.textRenderer, name, x + w / 2, y + 6, down ? 0xFF000000 | (c == 0xFFFFFF ? 0x333333 : 0xFFFFFF) : 0xFF000000 | c);
    }
}
