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
            addDrawableChild(new SpaceUi.Button(left + 16, top + 60, 288, 24, Text.literal("Zmianki"),
                    () -> false, () -> client.setScreen(new ConfigScreen(this))));
            return;
        }

        Visuals.Settings s = Visuals.S;
        toggle(0, "Obręcz na celu", () -> s.ring, () -> s.ring = !s.ring);
        toggle(1, "Duszki na celu", () -> s.ghosts, () -> s.ghosts = !s.ghosts);
        toggle(2, "Cząsteczki ciosu", () -> s.hit, () -> s.hit = !s.hit);
        toggle(3, "Wybuch po zabiciu", () -> s.kill, () -> s.kill = !s.kill);
        toggle(4, "Chiński kapelusz", () -> s.hat, () -> s.hat = !s.hat);
        toggle(5, "Aureola", () -> s.halo, () -> s.halo = !s.halo);
        toggle(6, "Aura", () -> s.aura, () -> s.aura = !s.aura);
        toggle(7, "Skrzydła", () -> s.wings, () -> s.wings = !s.wings);
        toggle(8, "Smuga", () -> s.trail, () -> s.trail = !s.trail);
        toggle(9, "Kółko skoku", () -> s.jump, () -> s.jump = !s.jump);
        toggle(10, "Target HUD", () -> s.targetHud, () -> s.targetHud = !s.targetHud);
        toggle(11, "Znacznik trafienia", () -> s.marker, () -> s.marker = !s.marker);
        toggle(12, "Dźwięk ciosu", () -> s.sound, () -> s.sound = !s.sound);
        toggle(13, "Klawisze", () -> s.keys, () -> s.keys = !s.keys);
        option(14, "Kolor: " + Visuals.COLOR_NAMES[Math.floorMod(s.color, Visuals.COLOR_NAMES.length)],
                () -> s.color = (s.color + 1) % Visuals.COLOR_NAMES.length);
        option(15, "Cios: " + Visuals.PARTICLE_NAMES[Math.floorMod(s.particle, Visuals.PARTICLE_NAMES.length)],
                () -> s.particle = (s.particle + 1) % Visuals.PARTICLE_NAMES.length);
    }

    private void toggle(int index, String name, BooleanSupplier on, Runnable flip) {
        add(index, (on.getAsBoolean() ? "§a● " : "§7○ ") + name, on, flip);
    }

    private void option(int index, String label, Runnable next) {
        add(index, label, () -> false, next);
    }

    private void add(int index, String label, BooleanSupplier lit, Runnable action) {
        int x = (width - PANEL_W) / 2 + 16 + (index % 2) * 148;
        int y = (height - PANEL_H) / 2 + 56 + (index / 2) * 21;
        addDrawableChild(new SpaceUi.Button(x, y, 140, 19, Text.literal(label), lit, () -> {
            action.run();
            Visuals.S.save();
            clearAndInit();
        }));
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
