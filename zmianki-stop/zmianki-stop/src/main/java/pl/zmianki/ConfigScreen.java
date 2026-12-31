package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class ConfigScreen extends Screen {
    private static final int PANEL_W = 240, PANEL_H = 228;
    private final Screen parent;
    private int min = (int) Config.INSTANCE.min;
    private int max = (int) Config.INSTANCE.max;
    private boolean enabled = Config.INSTANCE.enabled;

    public ConfigScreen(Screen parent) {
        super(Text.literal("ZMIANKI"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = (height - PANEL_H) / 2 + 56;
        addDrawableChild(new SpaceUi.Percent(x, y, 200, "Minimum", min, v -> min = v));
        addDrawableChild(new SpaceUi.Percent(x, y + 30, 200, "Maksimum", max, v -> max = v));
        addDrawableChild(new SpaceUi.Button(x, y + 60, 200, 22, label(), () -> false, () -> {
            enabled = !enabled;
            clearAndInit();
        }));
        addDrawableChild(new SpaceUi.Button(x, y + 90, 200, 22, Text.literal("§a§lZAPISZ"), () -> false, () -> {
            Config c = Config.INSTANCE;
            c.min = Math.min(min, max);
            c.max = Math.max(min, max);
            c.enabled = enabled;
            c.save();
            close();
        }));
        addDrawableChild(new SpaceUi.Button(x, y + 120, 200, 22, Text.literal("« Wróć"), () -> false, this::close));
    }

    private Text label() {
        return Text.literal(enabled ? "§a● Blokada włączona" : "§c● Blokada wyłączona");
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        SpaceUi.centered(ctx, "Zmianki", width / 2, (height - PANEL_H) / 2 + 12, 0xFFFFFFFF);
        SpaceUi.description(ctx, "Blokuje losowanie, gdy procent mieści się w wybranym zakresie.",
                width / 2, (height - PANEL_H) / 2 + 27, PANEL_W - 24);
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
