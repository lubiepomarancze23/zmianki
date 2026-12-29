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

    private SkinGhost(ClientWorld world, AbstractClientPlayerEntity from) {
        super(world, new GameProfile(UUID.randomUUID(), "Duch"));
        this.skin = from.getSkinTextures();
        getDataTracker().set(PLAYER_MODEL_PARTS, (byte) 127);
        refreshPositionAndAngles(from.getX(), from.getY(), from.getZ(), from.getYaw(), 0);
        noClip = true;
    }

    static void spawn(ClientWorld world, AbstractClientPlayerEntity from, int id) {
        SkinGhost ghost = new SkinGhost(world, from);
        ghost.setId(id);
        world.addEntity(ghost);
        ALL.add(ghost);
    }

    static void tickAll(ClientWorld world) {
        ALL.removeIf(g -> {
            g.time++;
            g.setPosition(g.getX(), g.getY() + 0.07, g.getZ());
            float yaw = g.getYaw() + 14;
            g.setYaw(yaw);
            g.setBodyYaw(yaw);
            g.setHeadYaw(yaw);
            if (g.time < 45) return false;
            world.removeEntity(g.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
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
