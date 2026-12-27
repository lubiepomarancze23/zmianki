package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;

import java.nio.file.Files;
import java.nio.file.Path;

/** Procenty na mieczu gracza pod celownikiem i ich ustawienia. */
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

    static final String[] COLOR_NAMES = {"Fiolet", "Błękit", "Róż", "Zieleń", "Czerwień", "Złoto", "Tęcza"};
    private static final int[] COLORS = {0xA855F7, 0x22D3EE, 0xFF4FD8, 0x4ADE80, 0xFF4444, 0xFFD700};
    static final float[] SIZES = {0.6f, 0.8f, 1f, 1.3f, 1.6f};

    private static Settings load() {
        try {
            Settings s = new Gson().fromJson(Files.readString(FILE), Settings.class);
            return s != null ? s : new Settings();
        } catch (Exception e) {
            return new Settings();
        }
    }

    static void init() {
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> hud(ctx));
    }

    private static int color() {
        int i = Math.floorMod(S.get("percent.color", 5), COLOR_NAMES.length);
        if (i < COLORS.length) return COLORS[i];
        float hue = (System.currentTimeMillis() % 3000) / 3000f;
        return MathHelper.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (S.percent && client.targetedEntity instanceof PlayerEntity other && !other.isInvisible()) {
            ItemStack sword = other.getMainHandStack();
            Double p = sword.isIn(ItemTags.SWORDS) ? Guard.percent(sword) : null;
            if (p != null) {
                String text = (p == Math.floor(p) ? String.valueOf(p.intValue()) : String.valueOf(p)) + "%";
                float s = 1.5f * SIZES[Math.floorMod(S.get("percent.size", 2), SIZES.length)];
                ctx.getMatrices().push();
                ctx.getMatrices().translate(w / 2f, h / 2f + 12, 0);
                ctx.getMatrices().scale(s, s, 1);
                ctx.drawCenteredTextWithShadow(client.textRenderer, "§l" + text, 0, 0, 0xFF000000 | color());
                ctx.getMatrices().pop();
            }
        }
    }
}
