package pl.zmianki;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Po zabiciu: typ z pałką wali gracza, a jego skin odlatuje jako duch. Tylko u mnie. */
final class Duch {
    private static final int SWING = 14, HIT = 18, END = 70;

    /** Postać tylko na ekranie: nie da się jej trafić ani popchnąć. */
    static final class Actor extends OtherClientPlayerEntity {
        private final SkinTextures skin;
        private boolean ghost;

        private Actor(ClientWorld world, SkinTextures skin) {
            super(world, new GameProfile(UUID.randomUUID(), "Duch"));
            this.skin = skin;
            this.noClip = true;
            setId(Effects.nextId--);
            getDataTracker().set(PLAYER_MODEL_PARTS, (byte) 0x7F); // wszystkie warstwy skina
        }

        @Override
        public SkinTextures getSkinTextures() {
            return skin != null ? skin : super.getSkinTextures();
        }

        @Override
        public boolean canHit() {
            return false; // serwer o niej nie wie, więc nie może dostać ciosu
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        public void pushAwayFrom(Entity entity) {
        }

        @Override
        public boolean isInvisible() {
            return ghost; // razem z isInvisibleTo daje półprzezroczysty wygląd
        }

        @Override
        public boolean isInvisibleTo(PlayerEntity player) {
            return false;
        }

        @Override
        public Text getDisplayName() {
            return Text.empty();
        }
    }

    private static final class Scene {
        private Actor victim, batter;
        private Vec3d pos, away;
        private int age;
    }

    private static final List<Scene> SCENES = new ArrayList<>();

    private Duch() {}

    static void spawn(MinecraftClient client, PlayerEntity target) {
        if (client.world == null || client.player == null || SCENES.size() >= 4) return;
        Scene s = new Scene();
        s.pos = target.getPos();
        // pałkarz staje z boku, żebym widział zamach
        Vec3d look = s.pos.subtract(client.player.getPos()).multiply(1, 0, 1);
        look = look.lengthSquared() < 0.01 ? new Vec3d(0, 0, 1) : look.normalize();
        Vec3d side = new Vec3d(-look.z, 0, look.x);
        s.away = side.multiply(-1);

        s.victim = new Actor(client.world,
                target instanceof AbstractClientPlayerEntity p ? p.getSkinTextures() : null);
        place(s.victim, s.pos, side);
        s.batter = new Actor(client.world, null);
        place(s.batter, s.pos.add(side.multiply(1.4)), s.away);
        s.batter.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));

        client.world.addEntity(s.victim);
        client.world.addEntity(s.batter);
        SCENES.add(s);
    }

    private static float yaw(Vec3d dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    private static void turn(Actor actor, float yaw) {
        actor.setYaw(yaw);
        actor.setBodyYaw(yaw);
        actor.setHeadYaw(yaw);
    }

    private static void place(Actor actor, Vec3d pos, Vec3d facing) {
        actor.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw(facing), 0);
        turn(actor, yaw(facing));
    }

    static void tick(MinecraftClient client) {
        SCENES.removeIf(s -> {
            s.age++;
            if (s.age == SWING) s.batter.swingHand(Hand.MAIN_HAND);
            if (s.age == HIT) {
                Effects.sound(client, "entity.player.attack.knockback", 0.8f, 1f);
                Effects.sound(client, "entity.player.attack.crit", 1f, 1f);
                for (int i = 0; i < 30; i++) {
                    client.world.addParticle(ParticleTypes.CRIT, s.pos.x, s.pos.y + 1.2, s.pos.z,
                            s.away.x + Math.sin(i) * 0.5, Math.cos(i) * 0.5, s.away.z + Math.sin(i * 2) * 0.5);
                }
            }
            if (s.age > HIT) {
                double t = s.age - HIT;
                Vec3d at = s.pos.add(s.away.multiply(t * 0.14)).add(0, t * 0.08 + t * t * 0.001, 0);
                s.victim.setPosition(at.x, at.y, at.z);
                turn(s.victim, s.victim.getYaw() + 28); // kręci się w locie
                s.victim.ghost = t > 16;
                client.world.addParticle(ParticleTypes.SOUL, at.x, at.y + 0.8, at.z, 0, 0.02, 0);
            }
            if (s.age < END) return false;
            client.world.addParticle(ParticleTypes.POOF, s.victim.getX(), s.victim.getY() + 1, s.victim.getZ(), 0, 0, 0);
            client.world.removeEntity(s.victim.getId(), Entity.RemovalReason.DISCARDED);
            client.world.removeEntity(s.batter.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    static void clear() {
        SCENES.clear();
    }
}
