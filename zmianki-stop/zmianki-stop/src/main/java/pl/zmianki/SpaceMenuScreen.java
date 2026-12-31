package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Główne menu z zakładkami Bomba Mod, Visuals, Peleryny i Cheaty. */
public class SpaceMenuScreen extends Screen {
    private static final int PANEL_W = 420, PANEL_H = 252;
    private static final int COLS = 4, SHOWN = 3, CARD_W = 97, CARD_H = 58, GAP = 4;
    private static final int ROWS = 7, RANGE = 30;
    private static final long TIME = 60_000, BOOM = 3_000;

    /** 0 = Bomba Mod, 1 = PvP, 2 = Visuals, 3 = Peleryny, 4 = Cheaty. */
    private static int tab = 0;

    /** id, nazwa, krótki opis */
    private static final String[][] EFFECTS = {
            {"hit", "Hit Sounds", "Dźwięk przy trafieniu"}, {"keys", "Keystrokes", "Klawisze na ekranie"},
            {"trail", "Ślady", "Wzory i dym za tobą"}, {"viewmodel", "View Model", "Wygląd ręki"}, {"birds", "Ptaki", "Latają nad głową"}, {"aura", "Aura", "Kręgi i skrzydła"},
            {"kill", "Finisher", "Efekt po zabiciu"}, {"cross", "Celownik", "Własny kształt"},
            {"ribbon", "Trails", "Wstęga za plecami"},
            {"sky", "Niebo", "Presety, burza, kolor"}, {"hitcolor", "Hit Color", "Kolor po uderzeniu"},
            {"hearts", "Serca", "Serca nad głowami"}, {"weather", "Pogoda", "Deszcz, snieg i inne"},
            {"fake", "FakePlayer", "Manekin do testów"},
            {"marker", "Hit Marker", "Znacznik trafienia"},
            {"damage", "Obrażenia", "Liczby obrażeń"},
            {"particles", "Hit Particles", "Cząsteczki po ciosie"},
            {"bubbles", "Hit Bubbles", "Bąbelki po ciosie"},
            {"esp", "Target ESP", "Efekt na widocznym celu"},
            {"totem", "Totem Pop", "Efekt pękniętego totemu"},
            {"targethud", "Target HUD", "Życie przeciwnika"},
            {"combo", "Combo", "Licznik ciosów"},
            {"ring", "Cooldown Ring", "Ładowanie ataku"},
            {"watermark", "Watermark", "Nazwa i FPS"},
            {"potions", "Mikstury", "Efekty i czas"},
            {"jumpcircle", "Jump Circles", "Kręgi po skoku"},
            {"jumpfx", "Jump Particles", "Cząsteczki po skoku"},
            {"ambient", "Ambient", "Cząsteczki wokół"},
            {"hat", "China Hat", "Kapelusz nad głową"},
            {"swing", "Animacje", "Szybkość machania"},
            {"hurtcam", "No Hurt Cam", "Bez trzęsienia kamery"},
            {"bright", "Fullbright", "Jasno w ciemności"}};

    private static final Identifier LOGO = Identifier.of("zmianki", "textures/gui/logo.png");

    private static final String[] TABS = {"Bomba Mod", "PvP", "Visuals", "Peleryny", "Cheaty"};
    private static final java.util.Set<String> PVP = java.util.Set.of("hit", "kill", "cross", "hitcolor", "marker",
            "damage", "particles", "bubbles", "esp", "totem", "targethud", "combo", "ring", "hearts", "keys",
            "potions", "hurtcam", "swing", "viewmodel");

    private long openedAt = -1;
    private static long tabAt;

    /** Odliczania działają dalej po zamknięciu menu. */
    private static final Map<UUID, Bomb> BOMBS = new LinkedHashMap<>();

    private record Bomb(String name, long end) {}

    private Map<UUID, String> shown = new LinkedHashMap<>();
    private int scroll;
    private net.minecraft.client.gui.widget.TextFieldWidget search;

    /** Przebudowuje ekran bez gubienia kursora w wyszukiwarce. */
    private void rebuild() {
        boolean typing = search != null && getFocused() == search;
        clearAndInit();
        if (typing) setFocused(search);
    }

    private boolean matches(String text) {
        return search == null || text.toLowerCase().contains(search.getText().trim().toLowerCase());
    }

    private int searchX() {
        return left() + PANEL_W - 104;
    }
    private static int effectRow;

    public SpaceMenuScreen() {
        super(Text.literal("MENU"));
    }

    /** Gracze z odliczaniem oraz widoczni w promieniu 30 kratek. */
    private Map<UUID, String> findPlayers() {
        long now = System.currentTimeMillis();
        BOMBS.values().removeIf(b -> now > b.end() + BOOM);
        Map<UUID, String> found = new LinkedHashMap<>();
        BOMBS.forEach((id, bomb) -> found.put(id, bomb.name()));
        if (client.world == null || client.player == null) {
            found.values().removeIf(n -> !matches(n));
            return found;
        }
        List<PlayerEntity> near = new ArrayList<>(client.world.getPlayers());
        near.sort((a, b) -> a.getName().getString().compareToIgnoreCase(b.getName().getString()));
        for (PlayerEntity p : near) {
            if (p == client.player || p.isInvisible()
                    || client.player.squaredDistanceTo(p) > RANGE * RANGE
                    || !client.player.canSee(p)) continue;
            PlayerListEntry entry = entry(p.getUuid());
            if (entry == null) continue;
            String nick = entry.getProfile().getName();
            if (!nick.matches("\\.?[A-Za-z0-9_]{3,16}")) continue;
            found.putIfAbsent(p.getUuid(), nick);
        }
        found.values().removeIf(n -> !matches(n));
        return found;
    }

    private List<String[]> effects() {
        return java.util.Arrays.stream(EFFECTS).filter(e -> PVP.contains(e[0]) == (tab == 1) && matches(e[1] + " " + e[2])).toList();
    }

    private PlayerListEntry entry(UUID id) {
        return client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(id);
    }

    private int left() {
        return (width - PANEL_W) / 2;
    }

    private int top() {
        return (height - PANEL_H) / 2;
    }

    private static void switchTab(int next) {
        if (tab != next) {
            tabAt = Util.getMeasuringTimeMs();
            effectRow = 0;
        }
        tab = next;
    }

    @Override
    protected void init() {
        if (openedAt < 0) {
            openedAt = Util.getMeasuringTimeMs();
            tabAt = openedAt;
        }
        int left = left(), top = top();
        int tx = left + 46;
        for (int i = 0; i < TABS.length; i++) {
            NavButton nav = new NavButton(tx, top + 9, i);
            addDrawableChild(nav);
            tx += nav.getWidth() + 2;
        }
        int by = top + PANEL_H - 23;
        addDrawableChild(new SpaceUi.Button(left + PANEL_W - 66, by, 58, 16, Text.literal("Motyw"),
                () -> false, () -> client.setScreen(new ColorScreen(this, "gui.color", 0, false))));
        addDrawableChild(new SpaceUi.Button(left + PANEL_W - 138, by, 68, 16, Text.literal("Edytuj HUD"),
                () -> false, () -> client.setScreen(new HudEditScreen(this))));
        addDrawableChild(new SpaceUi.Button(left + PANEL_W - 196, by, 54, 16, Text.literal("Configi"),
                () -> false, () -> client.setScreen(new ProfileScreen(this))));

        if (search == null) {
            search = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, 0, 0, 74, 10,
                    Text.literal("Szukaj"));
            search.setDrawsBackground(false);
            search.setPlaceholder(SpaceUi.font("§8Szukaj..."));
            search.setMaxLength(20);
            search.setChangedListener(value -> {
                effectRow = 0;
                scroll = 0;
                rebuild();
            });
        }
        search.setPosition(searchX() + 18, top + 14);
        addDrawableChild(search);

        int x = left + 10, y = top + 38;
        if (tab == 1 || tab == 2) {
            List<String[]> effects = effects();
            for (int i = effectRow * COLS; i < effects.size() && i < (effectRow + SHOWN) * COLS; i++) {
                int n = i - effectRow * COLS;
                String[] effect = effects.get(i);
                String id = effect[0], name = effect[1];
                addDrawableChild(new Card(x + (n % COLS) * (CARD_W + GAP), y + (n / COLS) * (CARD_H + GAP), n,
                        id, name,
                        () -> id.equals("fake") ? Effects.fakeOn : Visuals.on(id),
                        () -> {
                            if (id.equals("fake")) Effects.fakeOn = !Effects.fakeOn;
                            else Visuals.toggle(id);
                        },
                        () -> client.setScreen(new EffectScreen(this, id, name))));
            }
            return;
        }

        if (tab == 3) {
            for (int i = 0; i < Capes.NAMES.length; i++) {
                if (matches(Capes.NAMES[i])) {
                    addDrawableChild(new CapeButton(x + (i % 6) * 68, y + (i / 6) * 93, i));
                }
            }
            return;
        }

        if (tab == 4) {
            int column = 0;
            if (matches("Zmianki losowanie")) addDrawableChild(new Card(x + (CARD_W + GAP) * column++, y, 0, "zmianki", "Zmianki",
                    () -> Config.INSTANCE.enabled,
                    () -> {
                        Config.INSTANCE.enabled = !Config.INSTANCE.enabled;
                        Config.INSTANCE.save();
                    },
                    () -> client.setScreen(new ConfigScreen(this))));
            if (matches("Procenty miecz")) addDrawableChild(new Card(x + (CARD_W + GAP) * column, y, 1, "percent", "Procenty",
                    () -> Visuals.S.percent,
                    () -> {
                        Visuals.S.percent = !Visuals.S.percent;
                        Visuals.S.save();
                    },
                    () -> client.setScreen(new EffectScreen(this, "percent", "Procenty"))));
            return;
        }

        shown = findPlayers();
        scroll = Math.max(0, Math.min(scroll, shown.size() - ROWS));
        List<Map.Entry<UUID, String>> list = new ArrayList<>(shown.entrySet());
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            Map.Entry<UUID, String> e = list.get(scroll + i);
            addDrawableChild(new BombButton(left + PANEL_W - 76, y + i * 25, e.getKey(), e.getValue()));
        }
    }

    @Override
    public void tick() {
        if (tab == 0 && !findPlayers().equals(shown)) rebuild();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if ((tab == 1 || tab == 2) && vertical != 0) {
            int max = Math.max(0, (effects().size() + COLS - 1) / COLS - SHOWN);
            int next = Math.max(0, Math.min(effectRow - (int) Math.signum(vertical), max));
            if (next != effectRow) {
                effectRow = next;
                rebuild();
            }
            return true;
        }
        if (tab == 0 && vertical != 0) {
            scroll = Math.max(0, Math.min(scroll - (int) Math.signum(vertical), shown.size() - ROWS));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
        int left = left(), top = top();

        ctx.getMatrices().push();
        ctx.getMatrices().translate(left + 10, top + 6, 0);
        ctx.getMatrices().scale(0.45f, 0.45f, 1);
        ctx.drawTexture(RenderLayer::getGuiTextured, LOGO, 0, 0, 0f, 0f, 70, 56, 70, 56, 0xFFFFFFFF);
        ctx.getMatrices().pop();

        // pigułka pod wybraną zakładką płynnie przesuwa się w bok
        int tx = left + 46, targetX = tx, targetW = 0;
        for (int i = 0; i < TABS.length; i++) {
            int w = tabWidth(i);
            if (i == tab) {
                targetX = tx;
                targetW = w;
            }
            tx += w + 2;
        }
        int px = left + Math.round(SpaceUi.anim("nav.x", targetX - left));
        int pw = Math.round(SpaceUi.anim("nav.w", targetW));
        SpaceUi.round(ctx, px, top + 9, pw, 18, 9, 0xFF26262D);
        SpaceUi.round(ctx, px + pw / 2 - 7, top + 28, 14, 2, 1, 0xFF000000 | SpaceUi.accent());

        int sx = searchX(), sy = top + 9;
        SpaceUi.round(ctx, sx, sy, 96, 18, 9, getFocused() == search ? 0xB82C2C35 : 0x901A1A1F);
        SpaceUi.round(ctx, sx + 6, sy + 5, 7, 7, 3, 0xC0CFCFE8);
        SpaceUi.round(ctx, sx + 7, sy + 6, 5, 5, 2, 0xD01A1A1F);
        for (int i = 0; i < 3; i++) ctx.fill(sx + 11 + i, sy + 11 + i, sx + 13 + i, sy + 12 + i, 0xC0CFCFE8);

        // stopka z graczem
        ctx.fill(left + 10, top + PANEL_H - 29, left + PANEL_W - 10, top + PANEL_H - 28, 0xFF222228);
        if (client.player != null) {
            PlayerListEntry me = entry(client.player.getUuid());
            if (me != null) PlayerSkinDrawer.draw(ctx, me.getSkinTextures(), left + 10, top + PANEL_H - 22, 14, 0xFFFFFFFF);
            SpaceUi.text(ctx, client.player.getName().getString(), left + 29, top + PANEL_H - 19, 0.75f, 0xFFC4C4CC);
        }

        int x = left + 10;
        if (tab == 1 || tab == 2) {
            int rows = (effects().size() + COLS - 1) / COLS;
            if (rows > SHOWN) {
                int track = SHOWN * (CARD_H + GAP) - GAP, thumb = track * SHOWN / rows;
                float pos = SpaceUi.anim("scrollbar", effectRow);
                int ty = top + 38 + Math.round((track - thumb) * pos / (rows - SHOWN));
                SpaceUi.round(ctx, left + PANEL_W - 6, top + 38, 3, track, 1, 0x6026243F);
                SpaceUi.round(ctx, left + PANEL_W - 6, ty, 3, thumb, 1, 0xFF000000 | SpaceUi.accent());
            }
        }

        if (tab != 0) return;
        List<Map.Entry<UUID, String>> list = new ArrayList<>(shown.entrySet());
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            int y = top + 38 + i * 25;
            SpaceUi.round(ctx, x, y, PANEL_W - 20, 22, 7, 0x901A1A1F);
            String nick = list.get(scroll + i).getValue();
            PlayerListEntry entry = entry(list.get(scroll + i).getKey());
            if (entry != null) PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), x + 5, y + 3, 16);
            SpaceUi.draw(ctx, nick, x + 27, y + 7, 0xFFFFFFFF);
        }
        if (shown.isEmpty()) {
            SpaceUi.centered(ctx, search.getText().isEmpty() ? "Brak graczy w promieniu 30 kratek" : "Nic nie znaleziono",
                    x + (PANEL_W - 20) / 2, top + 110, 0xFF6F6D90);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // płynne powiększenie przy otwieraniu
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - openedAt) / 220f);
        float scale = 0.85f + 0.15f * (1 - (1 - t) * (1 - t) * (1 - t));
        ctx.getMatrices().push();
        ctx.getMatrices().translate(width / 2f, height / 2f, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.getMatrices().translate(-width / 2f, -height / 2f, 0);
        super.render(ctx, mouseX, mouseY, delta);
        ctx.getMatrices().pop();
    }

    /** Podgląd peleryny do wybrania. */
    private class CapeButton extends PressableWidget {
        private final int index;

        CapeButton(int x, int y, int index) {
            super(x, y, 62, 90, Text.literal(Capes.NAMES[index]));
            this.index = index;
        }

        @Override
        public void onPress() {
            Capes.select(index);
        }

        @Override
        protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            boolean active = Capes.selected() == index;
            SpaceUi.box(ctx, getX(), getY(), width, height, 8,
                    active || isSelected() ? 0xFF000000 | SpaceUi.accent() : 0xFF1A1A1F, 0xFF1A1A1F);
            Identifier cape = Capes.texture(index);
            if (cape != null) {
                ctx.drawTexture(RenderLayer::getGuiTextured, cape, getX() + 11, getY() + 6, 12f, 12f,
                        40, 64, 120, 192, 768, 384);
            }
            SpaceUi.text(ctx, Capes.NAMES[index], getX() + (width - Math.round(SpaceUi.width(Capes.NAMES[index]) * 0.7f)) / 2,
                    getY() + 76, 0.7f, active ? 0xFFFFFFFF : 0xB0CFCFE8);
        }

        @Override
        protected void appendClickableNarrations(net.minecraft.client.gui.screen.narration.NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    private static int tabWidth(int index) {
        return Math.round(SpaceUi.width(TABS[index]) * 0.85f) + 12;
    }

    /** Zakładka na górze. */
    private class NavButton extends PressableWidget {
        private final int index;

        NavButton(int x, int y, int index) {
            super(x, y, tabWidth(index), 18, Text.literal(TABS[index]));
            this.index = index;
        }

        @Override
        public void playDownSound(net.minecraft.client.sound.SoundManager sounds) {
            sounds.play(net.minecraft.client.sound.PositionedSoundInstance.master(
                    net.minecraft.sound.SoundEvent.of(Identifier.ofVanilla("block.amethyst_block.chime")), 1.2f, 0.6f));
        }

        @Override
        public void onPress() {
            switchTab(index);
            SpaceMenuScreen.this.rebuild();
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            float h = SpaceUi.anim("nav." + index, isHovered() || tab == index ? 1 : 0);
            SpaceUi.text(ctx, getMessage().getString(), getX() + 6, getY() + 5, 0.85f,
                    SpaceUi.mix(0xFF85858F, 0xFFFFFFFF, h));
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Kafelek funkcji: ikona, nazwa, pasek stanu i zębatka ustawień. */
    private class Card extends PressableWidget {
        private final int order;
        private final String id, name;
        private final BooleanSupplier state;
        private final Runnable flip, settings;

        Card(int x, int y, int order, String id, String name, BooleanSupplier state, Runnable flip, Runnable settings) {
            super(x, y, CARD_W, CARD_H, Text.literal(name));
            this.order = order;
            this.id = id;
            this.name = name;
            this.state = state;
            this.flip = flip;
            this.settings = settings;
        }

        @Override
        public void onPress() {
            flip.run();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            boolean gear = mouseX > getX() + getWidth() - 17 && mouseY < getY() + 17;
            if (isMouseOver(mouseX, mouseY) && (button == 1 || button == 0 && gear)) {
                settings.run();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        private void icon(DrawContext ctx, String icon, float x, float y, float size, int color) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x, y, 0);
            ctx.getMatrices().scale(size / 64, size / 64, 1);
            ctx.drawTexture(RenderLayer::getGuiTextured, Identifier.of("zmianki", "textures/icon/" + icon + ".png"),
                    0, 0, 0f, 0f, 64, 64, 64, 64, color);
            ctx.getMatrices().pop();
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            float in = Math.max(0, Math.min(1, (Util.getMeasuringTimeMs() - tabAt - order * 18) / 180f));
            float hover = SpaceUi.anim("hover." + id, isHovered() ? 1 : 0);
            float on = SpaceUi.anim("on." + id, state.getAsBoolean() ? 1 : 0);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int accent = 0xFF000000 | SpaceUi.accent();

            ctx.getMatrices().push();
            ctx.getMatrices().translate(0, (1 - in) * (1 - in) * 14 - hover * 1.5f, 0);
            SpaceUi.round(ctx, x, y, w, h, 9, SpaceUi.alpha(SpaceUi.mix(0xFF19191E, 0xFF2C2C35, hover), 0x90));
            icon(ctx, id, x + w / 2f - 9, y + 9, 18, SpaceUi.mix(0xFF9A9AA5, accent, on));
            SpaceUi.text(ctx, name, x + (w - Math.round(SpaceUi.width(name) * 0.75f)) / 2, y + 31, 0.75f,
                    SpaceUi.mix(0xFFB0B0BA, 0xFFFFFFFF, on));
            SpaceUi.round(ctx, x + 6, y + h - 15, w - 12, 10, 5,
                    SpaceUi.mix(0xFF26262D, 0xFF16A34A, on));
            String label = state.getAsBoolean() ? "Włączone" : "Wyłączone";
            SpaceUi.text(ctx, label, x + (w - Math.round(SpaceUi.width(label) * 0.6f)) / 2, y + h - 13, 0.6f,
                    SpaceUi.mix(0xFFA8A8B2, 0xFFFFFFFF, on));
            icon(ctx, "gear", x + w - 13, y + 5, 8, SpaceUi.mix(0xFF4A4A54, 0xFFFFFFFF, hover));
            ctx.getMatrices().pop();
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Zielony kwadracik: lewy przycisk startuje 60 s, prawy kasuje. */
    private class BombButton extends PressableWidget {
        private final UUID id;
        private final String name;

        BombButton(int x, int y, UUID id, String name) {
            super(x, y + 2, 58, 18, Text.literal("BOMBA"));
            this.id = id;
            this.name = name;
        }

        @Override
        public void onPress() {
            long now = System.currentTimeMillis();
            BOMBS.put(id, new Bomb(name, now + TIME));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 1 && isMouseOver(mouseX, mouseY)) {
                BOMBS.remove(id);
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            Bomb bomb = BOMBS.get(id);
            String label = "BOMBA";
            int color = isSelected() ? 0xFF22C55E : 0xFF16A34A;
            if (bomb != null) {
                long ms = bomb.end() - System.currentTimeMillis();
                label = ms > 0 ? (ms + 999) / 1000 + " s" : "BUM!";
                if (ms <= 0) color = 0xFFDC2626;
            }
            SpaceUi.round(ctx, getX(), getY(), getWidth(), getHeight(), 5, color);
            SpaceUi.centered(ctx, label, getX() + getWidth() / 2, getY() + 5, 0xFFFFFFFF);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }
}
