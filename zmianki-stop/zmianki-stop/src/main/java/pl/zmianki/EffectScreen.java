package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Ustawienia jednego efektu (otwierane prawym przyciskiem). */
public class EffectScreen extends Screen {
    private static final int PANEL_W = 240, PANEL_H = 258;
    private static final String[] WHO = {"Wszyscy", "Tylko ja", "Tylko inni"};

    private static final String[] ON_OFF = {"Wyłączone", "Włączone"};

    private record Option(String label, String key, int def, String[] values) {}

    private static Option o(String label, String key, int def, String... values) {
        return new Option(label, key, def, values);
    }

    /** Opcja bez listy wartości to suwak skali. */
    private static Option slider(String label, String key) {
        return new Option(label, key, 100, new String[0]);
    }

    private static Option color(int def) {
        return new Option("Kolor", "color", def, Visuals.COLOR_NAMES);
    }

    private static Option[] options(String id) {
        return switch (id) {
            case "percent" -> new Option[]{slider("Rozmiar", "scale"), color(5)};
            case "hit" -> new Option[]{
                    o("Dźwięk", "sound", 0, "Expa", "Pling", "Dzwonek", "Strzała", "Kowadło", "Kotek",
                            "Jajko", "Kryształ", "Szkło", "Skeet", "Pop", "Bąbelek", "Moneta", "Laser", "Bonk",
                            "Dzyń", "Losowy"),
                    o("Głosnosć", "volume", 1, "Cicho", "Srednio", "Głosno"),
                    o("Ton", "pitch", 0, "Stały", "Losowy"),
                    slider("Ton dzwonka", "scale"),
                    o("Zwykły dźwięk", "original", 0, ON_OFF[1], ON_OFF[0])};
            case "keys" -> new Option[]{color(0), slider("Rozmiar", "scale")};
            case "trail" -> new Option[]{
                    o("Wzór", "pattern", 0, "Gwiazdki", "Serca", "Motyle", "Snieżynki", "Fale", "Dym"),
                    color(0), o("Gęstosć", "amount", 1, "Mała", "Srednia", "Duża"),
                    o("Długosć", "life", 1, "Krótka", "Srednia", "Długa"), o("Kto", "who", 0, WHO)};
            case "aura" -> aura();
            case "birds" -> new Option[]{
                    color(6),
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo"),
                    o("Kto", "who", 0, WHO)};
            case "kill" -> new Option[]{
                    o("Rozsypanie", "burst", Effects.killDefault(0), ON_OFF),
                    o("Piorun", "bolt", Effects.killDefault(1), ON_OFF),
                    o("Plusk", "splash", Effects.killDefault(2), ON_OFF),
                    o("Duch", "figure", 3, "Wyłączony", "Biały duch", "Postać gracza", "Anioł do nieba"),
                    o("Specjalny", "special", 0, "Brak", "Wir", "Nova", "Słup światła", "Spirala serc", "Wszystkie"),
                    o("Kształt", "shape", 0, Bits.NAMES), color(4)};
            case "sky" -> new Option[]{
                    o("Preset", "preset", 0, Sky.NAMES),
                    o("Kolor nieba", "color", 0, skyColors()),
                    o("Pora", "time", 0, "Z serwera", "Dzień", "Zachód", "Noc", "Północ"),
                    slider("Gęstość piorunów", "bolts"),
                    slider("Grubość piorunów", "width"),
                    slider("Ilość gwiazd", "stars")};
            case "hitcolor" -> new Option[]{
                    color(0),
                    slider("Moc", "power")};
            case "hearts" -> new Option[]{color(4), slider("Rozmiar", "scale")};
            case "weather" -> new Option[]{
                    o("Pogoda", "type", 0, "Czysto", "Deszcz", "Burza", "Snieg", "Płatki wisni", "Gwiazdy")};
            case "cross" -> new Option[]{
                    o("Kształt", "shape", 0, "Krzyżyk", "Kropka", "Kółko", "Iks", "Ramka", "Pełny X"), color(1),
                    slider("Rozmiar", "scale"),
                    o("Przerwa", "gap", 1, "Brak", "Mała", "Srednia", "Duża")};
            case "fake" -> new Option[]{o("Zachowanie", "move", 0, "Stoi", "Chodzi w kółko")};
            case "marker" -> new Option[]{
                    color(6),
                    slider("Rozmiar", "scale"),
                    o("Kształt", "style", 0, "Iks", "Plus"),
                    o("Czas", "time", 1, "Krótko", "Średnio", "Długo")};
            case "damage" -> new Option[]{
                    color(4),
                    slider("Rozmiar", "scale"),
                    o("Czas", "time", 1, "Krótko", "Średnio", "Długo")};
            case "particles" -> new Option[]{
                    o("Kształt", "style", 0, Bits.NAMES),
                    color(0),
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo"),
                    slider("Rozmiar", "scale")};
            case "bubbles" -> new Option[]{
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo"),
                    o("Rozrzut", "spread", 1, "Mały", "Średni", "Duży")};
            case "esp" -> new Option[]{
                    color(4),
                    o("Wzór", "style", 0, "Falujący krąg", "Dwa kręgi", "Spirala", "Świecące duchy"),
                    slider("Rozmiar", "scale")};
            case "totem" -> new Option[]{
                    o("Kształt", "style", 0, Bits.NAMES),
                    color(5),
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo"),
                    slider("Totem na ekranie", "screen"),
                    o("Wejście", "enter", 0, "Zwykłe", "Od dołu", "Od góry", "Z boku", "Zoom", "Wyskok"),
                    o("Prędkość wejścia", "speed", 1, "Wolno", "Normalnie", "Szybko", "Błyskawicznie")};
            case "ribbon" -> new Option[]{
                    color(1),
                    o("Przezroczystość", "alpha", 1, "Mocna", "Średnia", "Słaba"),
                    o("Szerokość", "width", 1, "Cienka", "Średnia", "Szeroka"),
                    o("Długość", "life", 1, "Krótka", "Średnia", "Długa"), o("Kto", "who", 0, WHO)};
            case "targethud" -> new Option[]{
                    color(0),
                    slider("Rozmiar", "scale")};
            case "combo" -> new Option[]{
                    color(5),
                    slider("Rozmiar", "scale"),
                    o("Przerwa", "time", 1, "Krótko", "Średnio", "Długo")};
            case "ring" -> new Option[]{
                    color(1),
                    slider("Rozmiar", "scale"),
                    o("Grubość", "thick", 1, "Cienki", "Normalny", "Gruby")};
            case "watermark" -> new Option[]{
                    color(0),
                    slider("Rozmiar", "scale"),
                    o("Treść", "mode", 0, "Nazwa i FPS", "Nazwa", "FPS")};
            case "potions" -> new Option[]{
                    color(6),
                    slider("Rozmiar", "scale")};
            case "jumpcircle" -> new Option[]{
                    color(1),
                    slider("Rozmiar", "scale"),
                    o("Czas", "time", 1, "Krótko", "Średnio", "Długo")};
            case "jumpfx" -> new Option[]{
                    o("Kształt", "style", 0, Bits.NAMES),
                    color(1),
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo"),
                    slider("Rozmiar", "scale")};
            case "ambient" -> new Option[]{
                    o("Kształt", "style", 0, Bits.NAMES),
                    color(0),
                    o("Ilość", "amount", 1, "Mało", "Średnio", "Dużo")};
            case "hat" -> new Option[]{
                    color(4),
                    slider("Rozmiar", "scale"),
                    o("Kto", "who", 0, WHO)};
            case "swing" -> new Option[]{
                    o("Szybkość", "speed", 2, "Szybka", "Średnia", "Wolna", "Bardzo wolna")};
            case "hurtcam" -> new Option[]{
                    o("Ramki po ciosie", "flash", 0, "Wyłączone", "Cienkie", "Grube"),
                    color(4)};
            case "bright" -> new Option[]{
                    o("Kiedy", "when", 0, "Zawsze", "Tylko pod dachem")};
            default -> new Option[0];
        };
    }

    /** Wybór skrzydeł pojawia się tylko przy wzorze "Skrzydła". */
    private static Option[] aura() {
        java.util.List<Option> list = new java.util.ArrayList<>();
        list.add(o("Wzór", "style", 0, "Magiczny krąg", "Skrzydła", "Aureola", "Helisa", "Atom", "Korona"));
        if (Visuals.opt("aura.style", 0, 6) == 1) {
            list.add(o("Skrzydła", "wing", 0, "Anielskie", "Demoniczne", "Motyle", "Kryształowe", "Ogniste"));
        }
        list.add(color(1));
        list.add(slider("Rozmiar", "scale"));
        list.add(o("Kto", "who", 0, WHO));
        return list.toArray(new Option[0]);
    }

    /** Kolory z listy i na końcu opcja bez zmiany koloru. */
    private static String[] skyColors() {
        String[] all = java.util.Arrays.copyOf(Visuals.COLOR_NAMES, Visuals.COLOR_NAMES.length + 1);
        all[all.length - 1] = "Zwykły";
        return all;
    }

    private final Screen parent;
    private final String id;
    private int row;

    public EffectScreen(Screen parent, String id, String name) {
        super(Text.literal(name));
        this.parent = parent;
        this.id = id;
    }

    @Override
    protected void init() {
        row = 0;
        for (Option option : options(id)) {
            if (option.values().length == 0) {
                // totem na ekranie ma osobny klucz, reszta to "<nazwa>.scale"
                String key = option.key().equals("scale") ? id + ".scale" : id + option.key() + ".scale";
                int y = (height - PANEL_H) / 2 + 36 + row++ * 27;
                addDrawableChild(new SpaceUi.Scale(width / 2 - 100, y, 200, option.label(), key));
                continue;
            }
            String full = id + "." + option.key();
            int current = Visuals.opt(full, option.def(), option.values().length);
            if (option.key().equals("color")) {
                button(Text.literal("Wybierz kolor"),
                        () -> client.setScreen(new ColorScreen(this, full, option.def(), id.equals("sky"))));
                continue;
            }
            button(Text.literal(option.label() + ": §e" + option.values()[current]), () -> {
                Visuals.S.set(full, (current + 1) % option.values().length);
                Visuals.S.save();
                clearAndInit();
            });
        }
        if (java.util.List.of("keys", "potions", "watermark", "targethud", "combo", "percent", "hearts").contains(id)) {
            button(Text.literal("Przesuń na ekranie"), () -> client.setScreen(new HudEditScreen(this)));
        }
        button(Text.literal("« Wróć"), this::close);
    }

    private void button(Text text, Runnable action) {
        int y = (height - PANEL_H) / 2 + 36 + row++ * 27;
        addDrawableChild(new SpaceUi.Button(width / 2 - 100, y, 200, 22, text, () -> false, action));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        applyBlur();
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        SpaceUi.centered(ctx, title.getString(), width / 2, (height - PANEL_H) / 2 + 14, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        Visuals.S.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
