package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Ustawienia jednego efektu (otwierane prawym przyciskiem). */
public class EffectScreen extends Screen {
    private static final int PANEL_W = 240, PANEL_H = 180;
    private static final String[] SIZE_NAMES = {"Bardzo mały", "Mały", "Normalny", "Duży", "Ogromny"};
    private static final String[] SPEED_NAMES = {"Wolno", "Normalnie", "Szybko"};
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
        switch (id) {
            case "ring", "ghosts", "spiral", "aura", "planets", "footring", "cape", "tail" -> {
                option("Rozmiar", "size", 2, SIZE_NAMES);
                option("Szybkość", "speed", 1, SPEED_NAMES);
                color();
            }
            case "wings" -> {
                option("Styl", "style", 0, new String[]{"Anioł", "Nietoperz", "Motyl"});
                option("Rozmiar", "size", 2, SIZE_NAMES);
                option("Szybkość", "speed", 1, SPEED_NAMES);
                color();
            }
            case "hat", "halo", "tophat", "crown", "horns", "ears", "jump", "land", "marker", "percent", "dust" -> {
                option("Rozmiar", "size", 2, SIZE_NAMES);
                color();
            }
            case "hit", "kill" -> {
                particle();
                option("Ilość", "size", 2, SIZE_NAMES);
            }
            case "sound" -> option("Ton", "speed", 1, new String[]{"Niski", "Normalny", "Wysoki"});
            case "tags" -> {
                option("Rozmiar", "size", 2, SIZE_NAMES);
                option("Zasięg", "range", 1, new String[]{"16 kratek", "32 kratki", "48 kratek"});
                option("Pasek HP", "bar", 1, new String[]{"Wyłączony", "Włączony"});
                color();
            }
            default -> color();
        }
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

    private void color() {
        option("Kolor", "color", id.equals("percent") ? 5 : 0, Visuals.COLOR_NAMES);
    }

    private void particle() {
        int current = Math.floorMod(Visuals.S.particle, Visuals.PARTICLE_NAMES.length);
        button(Text.literal("Cząsteczki: §e" + Visuals.PARTICLE_NAMES[current]), () -> {
            Visuals.S.particle = (current + 1) % Visuals.PARTICLE_NAMES.length;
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
