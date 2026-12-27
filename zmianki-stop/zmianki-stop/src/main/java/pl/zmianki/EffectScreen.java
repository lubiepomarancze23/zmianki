package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Ustawienia jednego efektu (otwierane prawym przyciskiem). */
public class EffectScreen extends Screen {
    private static final int PANEL_W = 240, PANEL_H = 180;
    private static final String[] SIZE_NAMES = {"Bardzo mały", "Mały", "Normalny", "Duży", "Ogromny"};
    private final Screen parent;
    private final String id;
    private int row;

    public EffectScreen(Screen parent, String id, String name) {
        super(Text.literal("✦ " + name + " ✦"));
        this.parent = parent;
        this.id = id;
    }

    @Override
    protected void init() {
        row = 0;
        option("Rozmiar", "size", 2, SIZE_NAMES);
        option("Kolor", "color", 5, Visuals.COLOR_NAMES);
        button(Text.literal("« Wróć"), this::close);
    }

    private void option(String label, String key, int def, String[] values) {
        String full = id + "." + key;
        int current = Math.floorMod(Visuals.S.get(full, def), values.length);
        button(Text.literal(label + ": §e" + values[current]), () -> {
            Visuals.S.set(full, (current + 1) % values.length);
            Visuals.S.save();
            clearAndInit();
        });
    }

    private void button(Text text, Runnable action) {
        int y = (height - PANEL_H) / 2 + 36 + row++ * 27;
        addDrawableChild(new SpaceUi.Button(width / 2 - 100, y, 200, 22, text, () -> false, action));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, (height - PANEL_H) / 2 + 14, 0xFFC4B5FD);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
