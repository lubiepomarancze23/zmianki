package pl.zmianki;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Kopia pokonanego gracza z jego skinem: unosi się, obraca i znika. Istnieje tylko u mnie. */
final class SkinGhost extends OtherClientPlayerEntity {
    private static final List<SkinGhost> ALL = new ArrayList<>();
    private final SkinTextures skin;
    private int time;
    final boolean angel;
    private static final int[] LENGTHS = {60, 90, 120, 180, 240};
    /** Ile ticków trwa ta animacja i jak szybko płynie w niej czas (1 = 4,5 s). */
    private final int life;
    private final double pace;

    private SkinGhost(ClientWorld world, AbstractClientPlayerEntity from, boolean angel) {
        super(world, new GameProfile(UUID.randomUUID(), "Duch"));
        this.angel = angel;
        this.life = angel ? LENGTHS[Visuals.opt("kill.length", 1, LENGTHS.length)] : 45;
        this.pace = angel ? 90.0 / life : 1;
        this.skin = from.getSkinTextures();
        getDataTracker().set(PLAYER_MODEL_PARTS, (byte) 127);
        refreshPositionAndAngles(from.getX(), from.getY(), from.getZ(), from.getYaw(), 0);
        noClip = true;
    }

    static void spawn(ClientWorld world, AbstractClientPlayerEntity from, int id, boolean angel) {
        SkinGhost ghost = new SkinGhost(world, from, angel);
        ghost.setId(id);
        world.addEntity(ghost);
        ALL.add(ghost);
    }

    static List<SkinGhost> all() {
        return ALL;
    }

    static void tickAll(ClientWorld world) {
        ALL.removeIf(g -> {
            g.time++;
            // anioł startuje powoli i przyspiesza, bez kręcenia się
            double rise = g.angel ? speed(g.time * g.pace) * g.pace : 0.07;
            g.setPosition(g.getX(), g.getY() + rise, g.getZ());
            float yaw = g.getYaw() + (g.angel ? 0 : 14);
            g.setYaw(yaw);
            g.setBodyYaw(yaw);
            g.setHeadYaw(yaw);
            if (g.time < g.life) return false;
            world.removeEntity(g.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    /** Anioł: najpierw wisi i rozkłada skrzydła, potem przyspiesza w górę. */
    static double speed(double tick) {
        return tick < 20 ? 0.025 : Math.min(0.4, 0.025 + (tick - 20) * 0.006);
    }

    double age(float delta) {
        return (time + delta) * pace;
    }

    static void clear() {
        ALL.clear();
    }

    @Override
    public SkinTextures getSkinTextures() {
        return skin;
    }

    @Override
    public boolean canHit() {
        return false;
    }
}
