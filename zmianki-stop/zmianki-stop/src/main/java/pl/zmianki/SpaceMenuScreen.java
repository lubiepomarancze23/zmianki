package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Główne menu z zakładkami Bomba Mod, Visuals i Cheaty. */
public class SpaceMenuScreen extends Screen {
    private static final int PANEL_W = 320, PANEL_H = 232;
    private static final int ROWS = 7, RANGE = 30;
    private static final long TIME = 60_000, BOOM = 3_000;

    /** 0 = Bomba Mod, 1 = Visuals, 2 = Cheaty. */
    private static int tab = 0;

    private static final String[][] EFFECTS = {
            {"hit", "Dźwięki trafień"}, {"keys", "Klawisze WSAD"},
            {"trail", "Ślady kroków"}, {"aura", "Aury"},
            {"kill", "Efekt zabicia"}, {"cross", "Celownik"},
            {"sky", "Niebo"}, {"weather", "Pogoda"},
            {"fake", "FakePlayer"}};

    /** Odliczania działają dalej po zamknięciu menu. */
    private static final Map<UUID, Bomb> BOMBS = new LinkedHashMap<>();

    private record Bomb(String name, long end) {}

    private Map<UUID, String> shown = new LinkedHashMap<>();
    private int scroll;

    public SpaceMenuScreen() {
        super(Text.literal("★ MENU ★"));
    }

    /** Gracze z odliczaniem oraz widoczni w promieniu 30 kratek. */
    private Map<UUID, String> findPlayers() {
        long now = System.currentTimeMillis();
        BOMBS.values().removeIf(b -> now > b.end() + BOOM);
        Map<UUID, String> found = new LinkedHashMap<>();
        BOMBS.forEach((id, bomb) -> found.put(id, bomb.name()));
        if (client.world == null || client.player == null) return found;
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
        return found;
    }

    private PlayerListEntry entry(UUID id) {
        return client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(id);
    }

    @Override
    protected void init() {
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        addDrawableChild(new SpaceUi.Button(left + 16, top + 28, 94, 20, Text.literal("● Bomba Mod"),
                () -> tab == 0, () -> { tab = 0; clearAndInit(); }));
        addDrawableChild(new SpaceUi.Button(left + 113, top + 28, 94, 20, Text.literal("✦ Visuals"),
                () -> tab == 1, () -> { tab = 1; clearAndInit(); }));
        addDrawableChild(new SpaceUi.Button(left + 210, top + 28, 94, 20, Text.literal("☄ Cheaty"),
                () -> tab == 2, () -> { tab = 2; clearAndInit(); }));

        if (tab == 1) {
            for (int i = 0; i < EFFECTS.length; i++) {
                String id = EFFECTS[i][0], name = EFFECTS[i][1];
                boolean on = id.equals("fake") ? Effects.fakeOn : Visuals.on(id);
                addDrawableChild(new SpaceUi.Button(left + 16 + (i % 2) * 146, top + 58 + (i / 2) * 28, 142, 24,
                        Text.literal((on ? "§a● " : "§7○ ") + name), () -> on, () -> {
                            if (id.equals("fake")) Effects.fakeOn = !Effects.fakeOn;
                            else Visuals.toggle(id);
                            clearAndInit();
                        }).onRight(() -> client.setScreen(new EffectScreen(this, id, name))));
            }
            return;
        }

        if (tab == 2) {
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

        shown = findPlayers();
        scroll = Math.max(0, Math.min(scroll, shown.size() - ROWS));
        List<Map.Entry<UUID, String>> list = new ArrayList<>(shown.entrySet());
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            Map.Entry<UUID, String> e = list.get(scroll + i);
            addDrawableChild(new BombButton(left + 218, top + 56 + i * 24, e.getKey(), e.getValue()));
        }
    }

    @Override
    public void tick() {
        if (tab == 0 && !findPlayers().equals(shown)) clearAndInit();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (tab == 0 && vertical != 0) {
            scroll = Math.max(0, Math.min(scroll - (int) Math.signum(vertical), shown.size() - ROWS));
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
        if (tab == 1) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Lewy: włącz / wyłącz   Prawy: ustawienia",
                    width / 2, (height - PANEL_H) / 2 + PANEL_H - 24, 0xFF8B8BB5);
        }
        if (tab != 0) return;
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        List<Map.Entry<UUID, String>> list = new ArrayList<>(shown.entrySet());
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            int y = top + 56 + i * 24;
            ctx.fill(left + 16, y, left + 304, y + 22, 0xFF7B2FF7);
            ctx.fill(left + 17, y + 1, left + 303, y + 21, 0xFF140F2E);
            String nick = list.get(scroll + i).getValue();
            PlayerListEntry entry = entry(list.get(scroll + i).getKey());
            if (entry != null) PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), left + 21, y + 3, 16);
            ctx.drawTextWithShadow(textRenderer, nick, left + 42, y + 7, 0xFFFFFFFF);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int top = (height - PANEL_H) / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, 0xFFC4B5FD);
        if (tab == 0 && shown.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Nie widać graczy w promieniu 30 kratek",
                    width / 2, top + 110, 0xFF8B8BB5);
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
            super(x, y + 2, 84, 18, Text.literal("BOMBA"));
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
            ctx.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), color);
            ctx.drawCenteredTextWithShadow(textRenderer, label, getX() + getWidth() / 2, getY() + 5, 0xFFFFFFFF);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }
}
