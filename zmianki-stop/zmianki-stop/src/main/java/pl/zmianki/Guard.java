package pl.zmianki;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Guard {
    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*%");
    private static long waitUntil;
    private static String before = "";

    /** Największy procent z linii o obrażeniach, a jak takiej nie ma, to największy w ogóle. */
    static Double percent(ItemStack stack) {
        List<Text> lines = new ArrayList<>();
        lines.add(stack.getName());
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) lines.addAll(lore.lines());
        Double any = null, dmg = null;
        for (Text line : lines) {
            String s = Normalizer.normalize(line.getString(), Normalizer.Form.NFKC).toLowerCase();
            Matcher m = PERCENT.matcher(s);
            while (m.find()) {
                double v = Double.parseDouble(m.group(1).replace(',', '.'));
                if (any == null || v > any) any = v;
                if ((s.contains("obraż") || s.contains("obraz")) && (dmg == null || v > dmg)) dmg = v;
            }
        }
        return dmg != null ? dmg : any;
    }

    /** Miecz z okna zmianek, potem z kursora, potem z ręki. */
    static ItemStack findSword(PlayerEntity player) {
        for (Slot s : player.currentScreenHandler.slots) {
            if (!(s.inventory instanceof PlayerInventory) && s.getStack().isIn(ItemTags.SWORDS)) return s.getStack();
        }
        ItemStack cursor = player.currentScreenHandler.getCursorStack();
        return cursor.isIn(ItemTags.SWORDS) ? cursor : player.getMainHandStack();
    }

    private static String letters(String s) {
        return s.replaceAll("[^\\p{L}]", "");
    }

    static boolean isZmianki(HandledScreen<?> screen) {
        return letters(screen.getTitle().getString()).equals(letters(Config.INSTANCE.title));
    }

    static boolean inRange(Double p) {
        return p != null && p >= Config.INSTANCE.min && p <= Config.INSTANCE.max;
    }

    public static void mark(HandledScreen<?> screen, Slot slot, PlayerEntity player) {
        if (slot == null || slot.inventory instanceof PlayerInventory) {
            player.sendMessage(Text.literal("§cNajedź na przycisk losowania i wciśnij K"), false);
            return;
        }
        Config cfg = Config.INSTANCE;
        cfg.title = screen.getTitle().getString();
        cfg.slot = slot.id;
        cfg.save();
        player.sendMessage(Text.literal("§aZapisano przycisk losowania"), false);
    }

    public static boolean shouldBlock(int slotId, PlayerEntity player) {
        Config cfg = Config.INSTANCE;
        if (!cfg.enabled || slotId != cfg.slot) return false;
        if (!(MinecraftClient.getInstance().currentScreen instanceof HandledScreen<?> screen)) return false;
        if (!isZmianki(screen)) return false;

        ItemStack sword = findSword(player);
        boolean found = sword.isIn(ItemTags.SWORDS);
        Double p = found ? percent(sword) : null;
        if (inRange(p)) {
            player.sendMessage(Text.literal("§aZatrzymano! Miecz ma " + p + "%"), false);
            return true;
        }
        // nie klikaj drugi raz, dopóki nie przyjdzie nowy wynik (albo miecz zniknął na animację)
        String state = found ? String.valueOf(sword.get(DataComponentTypes.LORE)) + sword.getName().getString() : "";
        long now = System.currentTimeMillis();
        if (now < waitUntil && (!found || state.equals(before))) return true;
        before = state;
        waitUntil = now + 2000;
        return false;
    }
}
