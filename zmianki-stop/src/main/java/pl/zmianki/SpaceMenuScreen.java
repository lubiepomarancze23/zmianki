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
    private static final int PANEL_W = 400, PANEL_H = 244, SIDE = 96;
    private static final int ROWS = 8, RANGE = 30;
    private static final long TIME = 60_000, BOOM = 3_000;

    /** 0 = Bomba Mod, 1 = Visuals, 2 = Peleryny, 3 = Cheaty. */
    private static int tab = 0;

    /** id, nazwa, krótki opis */
    private static final String[][] EFFECTS = {
            {"hit", "Hit Sounds", "Dźwięk przy trafieniu"}, {"keys", "Keystrokes", "Klawisze na ekranie"},
            {"trail", "Slady", "Wzory pod nogami"}, {"aura", "Aury", "Kręgi i skrzydła"},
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

    private static final String[] TABS = {"Bomba Mod", "Visuals", "Peleryny", "Cheaty"};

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
        return left() + PANEL_W - 130;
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
        return java.util.Arrays.stream(EFFECTS).filter(e -> matches(e[1] + " " + e[2])).toList();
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
        if (tab != next) tabAt = Util.getMeasuringTimeMs();
        tab = next;
    }

    @Override
    protected void init() {
        if (openedAt < 0) {
            openedAt = Util.getMeasuringTimeMs();
            tabAt = openedAt;
        }
        int left = left(), top = top();
        for (int i = 0; i < TABS.length; i++) {
            addDrawableChild(new NavButton(left + 8, top + 72 + i * 24, i));
        }
        addDrawableChild(new SpaceUi.Button(left + 8, top + PANEL_H - 52, SIDE - 16, 18, Text.literal("● Motyw"),
                () -> false, () -> client.setScreen(new ColorScreen(this, "gui.color", 0, false))).faded());

        addDrawableChild(new SpaceUi.Button(left + 8, top + PANEL_H - 74, SIDE - 16, 18, Text.literal("Edytuj HUD"),
                () -> false, () -> client.setScreen(new HudEditScreen(this))).faded());

        if (search == null) {
            search = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, 0, 0, 100, 10,
                    Text.literal("Szukaj"));
            search.setDrawsBackground(false);
            search.setPlaceholder(Text.literal("§8Szukaj..."));
            search.setMaxLength(20);
            search.setChangedListener(value -> {
                effectRow = 0;
                scroll = 0;
                rebuild();
            });
        }
        search.setPosition(searchX() + 18, top + 14);
        addDrawableChild(search);

        addDrawableChild(new SpaceUi.Button(searchX() - 62, top + 9, 56, 17, Text.literal("Configi"),
                () -> false, () -> client.setScreen(new ProfileScreen(this))));

        int x = left + SIDE + 8, y = top + 38;
        if (tab == 1) {
            List<String[]> effects = effects();
            for (int i = effectRow * 2; i < effects.size() && i < effectRow * 2 + 10; i++) {
                int n = i - effectRow * 2;
                String[] effect = effects.get(i);
                String id = effect[0], name = effect[1];
                addDrawableChild(new Card(x + (n % 2) * 146, y + (n / 2) * 39, 142, 35, n, id, name, effect[2],
                        () -> id.equals("fake") ? Effects.fakeOn : Visuals.on(id),
                        () -> {
                            if (id.equals("fake")) Effects.fakeOn = !Effects.fakeOn;
                            else Visuals.toggle(id);
                        },
                        () -> client.setScreen(new EffectScreen(this, id, name))));
            }
            return;
        }

        if (tab == 2) {
            for (int i = 0; i < Capes.NAMES.length; i++) {
                if (matches(Capes.NAMES[i])) {
                    addDrawableChild(new CapeButton(x + (i % 6) * 48, y + (i / 6) * 96, i));
                }
            }
            return;
        }

        if (tab == 3) {
            int row = 0;
            if (matches("Zmianki losowanie")) addDrawableChild(new Card(x, y + 39 * row++, 288, 35, 0, "zmianki", "Zmianki", "Blokuje losowanie w wybranym zakresie",
                    () -> Config.INSTANCE.enabled,
                    () -> {
                        Config.INSTANCE.enabled = !Config.INSTANCE.enabled;
                        Config.INSTANCE.save();
                    },
                    () -> client.setScreen(new ConfigScreen(this))));
            if (matches("Procenty miecz")) addDrawableChild(new Card(x, y + 39 * row, 288, 35, 1, "percent", "Procenty", "Procent z miecza pod celownikiem",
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
            addDrawableChild(new BombButton(left + PANEL_W - 74, y + i * 25, e.getKey(), e.getValue()));
        }
    }

    @Override
    public void tick() {
        if (tab == 0 && !findPlayers().equals(shown)) rebuild();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (tab == 1 && vertical != 0) {
            int max = Math.max(0, (effects().size() + 1) / 2 - 5);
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
        applyBlur();
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
        int left = left(), top = top();

        // pasek boczny
        ctx.fill(left + SIDE, top + 8, left + SIDE + 1, top + PANEL_H - 8, 0xFF26243F);
        ctx.drawTexture(RenderLayer::getGuiTextured, LOGO, left + 13, top + 9, 0f, 0f, 70, 56, 70, 56, 0xB0FFFFFF);

        // podświetlenie przesuwa się do wybranej zakładki
        int glide = Math.round(SpaceUi.anim("nav", tab * 24));
        SpaceUi.round(ctx, left + 8, top + 72 + glide, SIDE - 16, 20, 6, SpaceUi.alpha(SpaceUi.accent(), 60));
        SpaceUi.round(ctx, left + 8, top + 76 + glide, 2, 12, 1, 0xFF000000 | SpaceUi.accent());

        if (client.player != null) {
            PlayerListEntry me = entry(client.player.getUuid());
            if (me != null) PlayerSkinDrawer.draw(ctx, me.getSkinTextures(), left + 10, top + PANEL_H - 26, 16, 0xB0FFFFFF);
            SpaceUi.text(ctx, client.player.getName().getString(), left + 31, top + PANEL_H - 21, 0.7f, 0xB0CFCFE8);
        }

        // nagłówek
        int x = left + SIDE + 8;
        SpaceUi.text(ctx, TABS[tab], x, top + 13, 1.3f, 0xFFFFFFFF);
        int sx = searchX(), sy = top + 9;
        SpaceUi.box(ctx, sx, sy, 120, 17, 7, getFocused() == search ? 0xB0000000 | SpaceUi.accent() : 0x804A4770,
                0x6015141F);
        // lupa
        SpaceUi.round(ctx, sx + 6, sy + 4, 7, 7, 3, 0xC0CFCFE8);
        SpaceUi.round(ctx, sx + 7, sy + 5, 5, 5, 2, 0xFF1D1B2D);
        for (int i = 0; i < 3; i++) ctx.fill(sx + 11 + i, sy + 10 + i, sx + 13 + i, sy + 11 + i, 0xC0CFCFE8);
        ctx.fill(x, top + 30, left + PANEL_W - 10, top + 31, 0xFF26243F);

        // pasek przewijania płynnie goni pozycję
        if (tab == 1) {
            int rows = (effects().size() + 1) / 2;
            if (rows > 5) {
                int track = PANEL_H - 50, thumb = track * 5 / rows;
                float pos = SpaceUi.anim("scrollbar", effectRow);
                int ty = top + 38 + Math.round((track - thumb) * pos / (rows - 5));
                SpaceUi.round(ctx, left + PANEL_W - 6, top + 38, 3, track, 1, 0x6026243F);
                SpaceUi.round(ctx, left + PANEL_W - 6, ty, 3, thumb, 1, 0xFF000000 | SpaceUi.accent());
            }
        }

        if (tab != 0) return;
        List<Map.Entry<UUID, String>> list = new ArrayList<>(shown.entrySet());
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            int y = top + 38 + i * 25;
            SpaceUi.box(ctx, x, y, PANEL_W - SIDE - 16, 22, 6, 0xFF26243F, 0xFF15141F);
            String nick = list.get(scroll + i).getValue();
            PlayerListEntry entry = entry(list.get(scroll + i).getKey());
            if (entry != null) PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), x + 5, y + 3, 16);
            ctx.drawTextWithShadow(textRenderer, nick, x + 27, y + 7, 0xFFFFFFFF);
        }
        if (shown.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, search.getText().isEmpty() ? "Brak graczy w promieniu 30 kratek" : "Nic nie znaleziono",
                    x + (PANEL_W - SIDE - 16) / 2, top + 120, 0xFF6F6D90);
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
            super(x, y, 46, 92, Text.literal(Capes.NAMES[index]));
            this.index = index;
        }

        @Override
        public void onPress() {
            Capes.select(index);
        }

        @Override
        protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            boolean active = Capes.selected() == index;
            SpaceUi.box(ctx, getX(), getY(), width, height, 6,
                    active || isSelected() ? 0xFF000000 | SpaceUi.accent() : 0xFF26243F, 0xFF15141F);
            Identifier cape = Capes.texture(index);
            if (cape != null) {
                ctx.drawTexture(RenderLayer::getGuiTextured, cape, getX() + 3, getY() + 6, 12f, 12f,
                        40, 64, 120, 192, 768, 384);
            }
            SpaceUi.text(ctx, Capes.NAMES[index], getX() + 5, getY() + 78, 0.7f,
                    active ? 0xFFFFFFFF : 0xB0CFCFE8);
        }

        @Override
        protected void appendClickableNarrations(net.minecraft.client.gui.screen.narration.NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Zakładka w pasku bocznym. */
    private class NavButton extends PressableWidget {
        private final int index;

        NavButton(int x, int y, int index) {
            super(x, y, SIDE - 16, 20, Text.literal(TABS[index]));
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
            ctx.drawTextWithShadow(textRenderer, getMessage(), getX() + 8 + Math.round(h * 3), getY() + 6,
                    SpaceUi.mix(0xFF8B89AC, 0xFFFFFFFF, h));
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Karta funkcji z przełącznikiem i przyciskiem ustawień. */
    private class Card extends PressableWidget {
        private final int order;
        private final String id, name, description;
        private final BooleanSupplier state;
        private final Runnable flip, settings;

        Card(int x, int y, int w, int h, int order, String id, String name, String description,
             BooleanSupplier state, Runnable flip, Runnable settings) {
            super(x, y, w, h, Text.literal(name));
            this.order = order;
            this.id = id;
            this.name = name;
            this.description = description;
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
            if (isMouseOver(mouseX, mouseY) && (button == 1 || button == 0 && mouseX > getX() + getWidth() - 16)) {
                settings.run();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            // karty wjeżdżają jedna po drugiej
            float in = Math.max(0, Math.min(1, (Util.getMeasuringTimeMs() - tabAt - order * 30) / 200f));
            float slide = (1 - in) * (1 - in) * 24;
            float hover = SpaceUi.anim("hover." + id, isHovered() ? 1 : 0);
            float on = SpaceUi.anim("on." + id, state.getAsBoolean() ? 1 : 0);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();

            ctx.getMatrices().push();
            // po najechaniu karta lekko się przybliża
            ctx.getMatrices().translate(slide + x + w / 2f, y + h / 2f, 0);
            float zoom = 1 + 0.06f * hover;
            ctx.getMatrices().scale(zoom, zoom, 1);
            ctx.getMatrices().translate(-x - w / 2f, -y - h / 2f, 0);
            int border = SpaceUi.mix(SpaceUi.mix(0xFF26243F, 0xFF4A4770, hover), 0xFF000000 | SpaceUi.accent(), on * 0.8f);
            SpaceUi.box(ctx, x, y, w, h, 7, border, SpaceUi.mix(0xFF15141F, 0xFF1D1B2D, Math.max(hover, on)));
            SpaceUi.round(ctx, x + 5, y + 8, 2, h - 16, 1, SpaceUi.mix(0xFF3A3858, 0xFF000000 | SpaceUi.accent2(), on));
            SpaceUi.text(ctx, name, x + 12, y + 8, 0.8f, SpaceUi.mix(0xFFB9B7D6, 0xFFFFFFFF, on));
            SpaceUi.text(ctx, description, x + 12, y + 22, 0.55f, 0xFF6F6D90);
            SpaceUi.toggle(ctx, x + w - 39, y + 6, on);
            SpaceUi.text(ctx, "•••", x + w - 14, y + 7, 0.75f, SpaceUi.mix(0xFF6F6D90, 0xFFFFFFFF, hover));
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
            ctx.drawCenteredTextWithShadow(textRenderer, label, getX() + getWidth() / 2, getY() + 5, 0xFFFFFFFF);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }
}
