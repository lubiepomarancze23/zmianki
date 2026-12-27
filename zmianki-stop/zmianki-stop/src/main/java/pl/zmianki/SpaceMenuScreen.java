package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

/** Główne menu z zakładkami Visuals i Cheaty. */
public class SpaceMenuScreen extends Screen {
    private static final int PANEL_W = 320, PANEL_H = 232;
    /** Ostatnio otwarta zakładka: false = Visuals, true = Cheaty. */
    private static boolean cheats = true;
    /** Podstrona w Visuals: false = Efekty, true = Kosmetyki. */
    private static boolean cosmetics = false;

    public SpaceMenuScreen() {
        super(Text.literal("★ MENU ★"));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        addDrawableChild(new SpaceUi.Button(left + 16, top + 28, 140, 20, Text.literal("✦ Visuals"),
                () -> !cheats, () -> { cheats = false; clearAndInit(); }));
        addDrawableChild(new SpaceUi.Button(left + 164, top + 28, 140, 20, Text.literal("☄ Cheaty"),
                () -> cheats, () -> { cheats = true; clearAndInit(); }));

        if (cheats) {
            boolean on = Config.INSTANCE.enabled;
            addDrawableChild(new SpaceUi.Button(left + 16, top + 60, 288, 24,
                    Text.literal((on ? "§a● " : "§7○ ") + "Zmianki"), () -> on, () -> {
                        Config.INSTANCE.enabled = !on;
                        Config.INSTANCE.save();
                        clearAndInit();
                    }).onRight(() -> client.setScreen(new ConfigScreen(this))));
            Visuals.Settings c = Visuals.S;
            addDrawableChild(new SpaceUi.Button(left + 16, top + 90, 288, 24,
                    Text.literal((c.percent ? "§a● " : "§7○ ") + "Procenty"), () -> c.percent, () -> {
                        c.percent = !c.percent;
                        c.save();
                        clearAndInit();
                    }).onRight(() -> client.setScreen(new EffectScreen(this, "percent", "Procenty"))));
            return;
        }

        addDrawableChild(new SpaceUi.Button(left + 16, top + 54, 140, 18, Text.literal("Efekty"),
                () -> !cosmetics, () -> { cosmetics = false; clearAndInit(); }));
        addDrawableChild(new SpaceUi.Button(left + 164, top + 54, 140, 18, Text.literal("Kosmetyki"),
                () -> cosmetics, () -> { cosmetics = true; clearAndInit(); }));

        Visuals.Settings s = Visuals.S;
        if (cosmetics) {
            toggle(0, "hat", "Chiński kapelusz", () -> s.hat, () -> s.hat = !s.hat);
            toggle(1, "tophat", "Cylinder", () -> s.tophat, () -> s.tophat = !s.tophat);
            toggle(2, "crown", "Korona", () -> s.crown, () -> s.crown = !s.crown);
            toggle(3, "halo", "Aureola", () -> s.halo, () -> s.halo = !s.halo);
            toggle(4, "horns", "Rogi", () -> s.horns, () -> s.horns = !s.horns);
            toggle(5, "ears", "Kocie uszy", () -> s.ears, () -> s.ears = !s.ears);
            toggle(6, "wings", "Skrzydła", () -> s.wings, () -> s.wings = !s.wings);
            toggle(7, "cape", "Peleryna", () -> s.cape, () -> s.cape = !s.cape);
            toggle(8, "tail", "Ogon", () -> s.tail, () -> s.tail = !s.tail);
            toggle(9, "aura", "Aura", () -> s.aura, () -> s.aura = !s.aura);
            toggle(10, "planets", "Planety", () -> s.planets, () -> s.planets = !s.planets);
            toggle(11, "footring", "Krąg pod nogami", () -> s.footring, () -> s.footring = !s.footring);
        } else {
            toggle(0, "ring", "Obręcz na celu", () -> s.ring, () -> s.ring = !s.ring);
            toggle(1, "ghosts", "Duszki na celu", () -> s.ghosts, () -> s.ghosts = !s.ghosts);
            toggle(2, "spiral", "Spirala na celu", () -> s.spiral, () -> s.spiral = !s.spiral);
            toggle(3, "hit", "Cząsteczki ciosu", () -> s.hit, () -> s.hit = !s.hit);
            toggle(4, "kill", "Wybuch po zabiciu", () -> s.kill, () -> s.kill = !s.kill);
            toggle(5, "trail", "Smuga", () -> s.trail, () -> s.trail = !s.trail);
            toggle(6, "jump", "Kółko skoku", () -> s.jump, () -> s.jump = !s.jump);
            toggle(7, "land", "Kółko lądowania", () -> s.land, () -> s.land = !s.land);
            toggle(8, "dust", "Gwiezdny pył", () -> s.dust, () -> s.dust = !s.dust);
            toggle(9, "targetHud", "Target HUD", () -> s.targetHud, () -> s.targetHud = !s.targetHud);
            toggle(10, "marker", "Znacznik trafienia", () -> s.marker, () -> s.marker = !s.marker);
            toggle(11, "sound", "Dźwięk ciosu", () -> s.sound, () -> s.sound = !s.sound);
            toggle(12, "keys", "Klawisze", () -> s.keys, () -> s.keys = !s.keys);
            toggle(13, "tags", "Nametagi", () -> s.tags, () -> s.tags = !s.tags);
        }
    }

    private void toggle(int index, String id, String name, BooleanSupplier on, Runnable flip) {
        int x = (width - PANEL_W) / 2 + 16 + (index % 2) * 148;
        int y = (height - PANEL_H) / 2 + 77 + (index / 2) * 21;
        addDrawableChild(new SpaceUi.Button(x, y, 140, 19,
                Text.literal((on.getAsBoolean() ? "§a● " : "§7○ ") + name), on, () -> {
                    flip.run();
                    Visuals.S.save();
                    clearAndInit();
                }).onRight(() -> client.setScreen(new EffectScreen(this, id, name))));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, (height - PANEL_H) / 2 + 12, 0xFFC4B5FD);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
