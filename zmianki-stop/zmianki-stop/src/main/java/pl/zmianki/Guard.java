package pl.zmianki;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Guard {
    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*%");
    public static String lastTitle = "-";
    public static String lastPercent = "-";
    private static String pending;
    private static long pendingUntil;

    /** Procent z linii o obrażeniach, a jak takiej nie ma, to pierwszy znaleziony. */
    static Double percent(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;
        Double first = null;
        for (Text line : lore.lines()) {
            String s = line.getString().toLowerCase();
            Matcher m = PERCENT.matcher(s);
            if (!m.find()) continue;
            double v = Double.parseDouble(m.group(1).replace(',', '.'));
            if (s.contains("obraż") || s.contains("obraz")) return v;
            if (first == null) first = v;
        }
        return first;
    }

    public static boolean shouldBlock(int slotId, PlayerEntity player) {
        Config cfg = Config.INSTANCE;
        if (!(MinecraftClient.getInstance().currentScreen instanceof HandledScreen<?> screen)) return false;
        String title = screen.getTitle().getString();
        lastTitle = title;
        if (!cfg.enabled || !title.toLowerCase().contains(cfg.title.toLowerCase())) return false;

        var slots = player.currentScreenHandler.slots;
        if (slotId < 0 || slotId >= slots.size()) return false;
        Slot clicked = slots.get(slotId);
        // własny ekwipunek i sam miecz zawsze można klikać
        if (clicked.inventory instanceof PlayerInventory || clicked.getStack().isIn(ItemTags.SWORDS)) return false;

        ItemStack sword = null;
        for (Slot s : slots) {
            if (!(s.inventory instanceof PlayerInventory) && s.getStack().isIn(ItemTags.SWORDS)) {
                sword = s.getStack();
                break;
            }
        }
        if (sword == null) sword = player.getMainHandStack();
        if (!sword.isIn(ItemTags.SWORDS)) return false;

        Double p = percent(sword);
        String state = String.valueOf(sword.get(DataComponentTypes.LORE));
        if (p != null) {
            lastPercent = p + "%";
            if (p >= cfg.min && p <= cfg.max) {
                player.sendMessage(Text.literal("§aZatrzymano! Miecz ma " + p + "%"), true);
                return true;
            }
        }
        // czekamy na odpowiedź serwera, żeby szybkie klikanie nie przeskoczyło dobrego wyniku
        long now = System.currentTimeMillis();
        if (state.equals(pending) && now < pendingUntil) return true;
        pending = state;
        pendingUntil = now + 1500;
        return false;
    }
}
