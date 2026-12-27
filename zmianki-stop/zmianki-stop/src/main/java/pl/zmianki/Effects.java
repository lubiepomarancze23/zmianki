package pl.zmianki;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Efekty w świecie. Wszystko dzieje się tylko po stronie klienta. */
public final class Effects {
    private static final Random R = new Random();
    private static final String[] HIT_SOUNDS = {
            "entity.experience_orb.pickup", "block.note_block.pling", "block.note_block.bell",
            "entity.arrow.hit_player", "block.anvil.land", "entity.cat.ambient",
            "entity.chicken.egg", "block.amethyst_block.chime", "block.glass.break"};

    private static final Map<UUID, Vec3d> LAST_POS = new HashMap<>();
    /** Gracze, których ostatnio uderzyłem: czas ostatniego ciosu. */
    private static final Map<PlayerEntity, Long> HIT = new HashMap<>();

    private static ClientWorld world;
    private static int ticks;
    private static int nextId = -1000;
    private static float savedRain, savedThunder;
    private static boolean weatherForced;

    static boolean fakeOn;
    private static OtherClientPlayerEntity fake;
    private static Vec3d fakeHome;
    private static int fakeHits;
    private static long fakeRespawn;

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(Effects::tick);
        AttackEntityCallback.EVENT.register((player, w, hand, entity, hit) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (player != client.player) return ActionResult.PASS;
            if (fake != null && entity == fake) {
                hitSound(client);
                hitFake(client);
                return ActionResult.FAIL; // serwer nic o nim nie wie, więc nic nie wysyłamy
            }
            if (entity instanceof PlayerEntity target) {
                hitSound(client);
                HIT.put(target, System.currentTimeMillis());
            }
            return ActionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, w, hand, entity, hit) ->
                fake != null && entity == fake ? ActionResult.FAIL : ActionResult.PASS);
    }

    private static void sound(MinecraftClient client, String id, float pitch, float volume) {
        client.getSoundManager().play(PositionedSoundInstance.master(
                SoundEvent.of(Identifier.ofVanilla(id)), pitch, volume));
    }

    static void hitSound(MinecraftClient client) {
        if (!Visuals.on("hit")) return;
        float volume = new float[]{0.3f, 0.6f, 1f}[Visuals.opt("hit.volume", 1, 3)];
        int i = Visuals.opt("hit.sound", 0, HIT_SOUNDS.length + 1);
        if (i == HIT_SOUNDS.length) i = R.nextInt(HIT_SOUNDS.length); // losowy
        float pitch = Visuals.opt("hit.pitch", 0, 2) == 1 ? 0.7f + R.nextFloat() * 0.8f : 1f;
        sound(client, HIT_SOUNDS[i], pitch, volume);
    }

    private static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            fake = null;
            weatherForced = false;
            LAST_POS.clear();
            HIT.clear();
        }
        if (world == null || client.player == null || client.isPaused()) return;
        ticks++;

        tickFake(client);
        tickKills(client);
        tickWeather(client);

        for (PlayerEntity p : world.getPlayers()) {
            Vec3d pos = p.getPos();
            Vec3d last = LAST_POS.put(p.getUuid(), pos);
            // tylko ci, których i tak widzę: nic nie zdradza graczy za ścianą ani skradających się
            if (p != client.player && (p.isInvisible() || p.isSneaking()
                    || client.player.squaredDistanceTo(p) > 32 * 32 || !client.player.canSee(p))) continue;
            if (p == client.player && p.isInvisible()) continue;
            boolean moving = last != null && (Math.abs(pos.x - last.x) > 0.03 || Math.abs(pos.z - last.z) > 0.03);
            if (Visuals.on("trail") && moving && allowed("trail", p == client.player)) trail(pos);
            if (Visuals.on("aura") && allowed("aura", p == client.player)) aura(client, p, pos);
        }
    }

    /** 0 = wszyscy, 1 = tylko ja, 2 = tylko inni. */
    private static boolean allowed(String id, boolean me) {
        int who = Visuals.opt(id + ".who", 0, 3);
        return who == 0 || (who == 1) == me;
    }

    private static ParticleEffect dust(String id, int def, float size) {
        return new DustParticleEffect(Visuals.color(id + ".color", def), size);
    }

    private static void particle(ParticleEffect p, double x, double y, double z) {
        world.addParticle(p, x, y, z, 0, 0, 0);
    }

    private static void trail(Vec3d pos) {
        int count = 1 + Visuals.opt("trail.amount", 1, 3) * 2;
        int style = Visuals.opt("trail.style", 0, 6);
        for (int i = 0; i < count; i++) {
            double x = pos.x + (R.nextDouble() - 0.5) * 0.5;
            double z = pos.z + (R.nextDouble() - 0.5) * 0.5;
            ParticleEffect p = switch (style) {
                case 1 -> ParticleTypes.FLAME;
                case 2 -> ParticleTypes.HEART;
                case 3 -> ParticleTypes.END_ROD;
                case 4 -> ParticleTypes.SOUL_FIRE_FLAME;
                case 5 -> ParticleTypes.CHERRY_LEAVES;
                default -> dust("trail", 0, 1f);
            };
            particle(p, x, pos.y + 0.1 + R.nextDouble() * 0.15, z);
        }
    }

    private static void aura(MinecraftClient client, PlayerEntity p, Vec3d pos) {
        int style = Visuals.opt("aura.style", 0, 4);
        // w pierwszej osobie u siebie tylko pierścień, żeby nic nie zasłaniało widoku
        if (p == client.player && client.options.getPerspective().isFirstPerson() && style != 0) return;
        if (ticks % 2 != 0) return;
        double r = new double[]{0.6, 0.85, 1.2}[Visuals.opt("aura.size", 1, 3)];
        ParticleEffect d = dust("aura", 1, 0.8f);
        double t = ticks * 0.15;
        switch (style) {
            case 0 -> { // pierścień
                for (int i = 0; i < 12; i++) {
                    double a = t + i * Math.PI / 6;
                    particle(d, pos.x + Math.cos(a) * r, pos.y + 0.1, pos.z + Math.sin(a) * r);
                }
            }
            case 1 -> { // spirala
                for (int i = 0; i < 4; i++) {
                    double a = t + i * Math.PI / 2;
                    particle(d, pos.x + Math.cos(a) * r, pos.y + (ticks % 40) / 20.0, pos.z + Math.sin(a) * r);
                }
            }
            case 2 -> { // orbita
                for (int i = 0; i < 2; i++) {
                    double a = t * 2 + i * Math.PI;
                    particle(ParticleTypes.END_ROD, pos.x + Math.cos(a) * r, pos.y + 1, pos.z + Math.sin(a) * r);
                    particle(d, pos.x + Math.cos(a) * r, pos.y + 1, pos.z + Math.sin(a) * r);
                }
            }
            default -> { // korona
                for (int i = 0; i < 10; i++) {
                    double a = t + i * Math.PI / 5;
                    particle(d, pos.x + Math.cos(a) * 0.4, pos.y + p.getHeight() + 0.3, pos.z + Math.sin(a) * 0.4);
                }
            }
        }
    }

    private static void tickKills(MinecraftClient client) {
        long now = System.currentTimeMillis();
        HIT.entrySet().removeIf(e -> {
            PlayerEntity p = e.getKey();
            if (now - e.getValue() > 5000) return true;
            if (p.isDead()) {
                kill(client, p.getPos());
                return true;
            }
            return false;
        });
    }

    private static void kill(MinecraftClient client, Vec3d pos) {
        if (!Visuals.on("kill")) return;
        int style = Visuals.opt("kill.style", 0, 4); // rozsypanie, piorun, plusk, wszystko
        if (style == 0 || style == 3) {
            ParticleEffect block = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
            ParticleEffect d = dust("kill", 4, 1.5f);
            for (int i = 0; i < 150; i++) {
                double x = pos.x + (R.nextDouble() - 0.5) * 0.8;
                double y = pos.y + R.nextDouble() * 1.8;
                double z = pos.z + (R.nextDouble() - 0.5) * 0.8;
                world.addParticle(i % 2 == 0 ? block : d, x, y, z,
                        (R.nextDouble() - 0.5) * 0.3, R.nextDouble() * 0.2, (R.nextDouble() - 0.5) * 0.3);
            }
            sound(client, "block.glass.break", 0.8f, 1f);
        }
        if (style == 1 || style == 3) {
            LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, world);
            bolt.setId(nextId--);
            bolt.refreshPositionAfterTeleport(pos.x, pos.y, pos.z);
            bolt.setCosmetic(true);
            world.addEntity(bolt);
        }
        if (style == 2 || style == 3) {
            for (int i = 0; i < 200; i++) {
                world.addParticle(ParticleTypes.SPLASH, pos.x + (R.nextDouble() - 0.5) * 1.5,
                        pos.y + R.nextDouble(), pos.z + (R.nextDouble() - 0.5) * 1.5, 0, 0.2, 0);
            }
            sound(client, "entity.generic.splash", 1f, 1f);
        }
    }

    private static void tickWeather(MinecraftClient client) {
        int type = Visuals.opt("weather.type", 0, 6); // czysto, deszcz, burza, śnieg, wiśnie, gwiazdki
        if (!Visuals.on("weather")) {
            if (weatherForced) {
                world.setRainGradient(savedRain);
                world.setThunderGradient(savedThunder);
                weatherForced = false;
            }
            return;
        }
        if (!weatherForced) {
            savedRain = world.getRainGradient(1f);
            savedThunder = world.getThunderGradient(1f);
            weatherForced = true;
        }
        world.setRainGradient(type == 1 || type == 2 ? 1f : 0f);
        world.setThunderGradient(type == 2 ? 1f : 0f);
        if (type < 3) return;
        ParticleEffect p = type == 3 ? ParticleTypes.SNOWFLAKE
                : type == 4 ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.END_ROD;
        Vec3d c = client.player.getPos();
        int count = type == 5 ? 2 : 12;
        for (int i = 0; i < count; i++) {
            particle(p, c.x + (R.nextDouble() - 0.5) * 24, c.y + 1 + R.nextDouble() * 7,
                    c.z + (R.nextDouble() - 0.5) * 24);
        }
    }

    private static void removeFake() {
        if (fake != null) world.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
        fake = null;
    }

    private static void spawnFake() {
        fake = new OtherClientPlayerEntity(world, new GameProfile(UUID.randomUUID(), "FakePlayer"));
        fake.setId(nextId--);
        fake.refreshPositionAndAngles(fakeHome.x, fakeHome.y, fakeHome.z, 0, 0);
        fake.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        fake.noClip = true; // nie popycha mnie
        world.addEntity(fake);
        fakeHits = 0;
    }

    private static void tickFake(MinecraftClient client) {
        if (!fakeOn) {
            removeFake();
            fakeHome = null;
            return;
        }
        if (fakeHome == null) {
            double yaw = Math.toRadians(client.player.getYaw());
            fakeHome = client.player.getPos().add(-Math.sin(yaw) * 3, 0, Math.cos(yaw) * 3);
            fakeRespawn = 0;
        }
        if (fake == null) {
            if (System.currentTimeMillis() >= fakeRespawn) spawnFake();
            return;
        }
        if (Visuals.opt("fake.move", 0, 2) == 1) { // chodzi w kółko
            double a = ticks * 0.08;
            fake.setPosition(fakeHome.x + Math.cos(a) * 2, fakeHome.y, fakeHome.z + Math.sin(a) * 2);
            float yaw = (float) Math.toDegrees(a);
            fake.setYaw(yaw);
            fake.setBodyYaw(yaw);
            fake.setHeadYaw(yaw);
        }
    }

    private static void hitFake(MinecraftClient client) {
        fake.animateDamage(0);
        sound(client, "entity.player.hurt", 1f, 0.7f);
        if (++fakeHits >= 5) {
            kill(client, fake.getPos());
            removeFake();
            fakeRespawn = System.currentTimeMillis() + 2000;
        }
    }
}
