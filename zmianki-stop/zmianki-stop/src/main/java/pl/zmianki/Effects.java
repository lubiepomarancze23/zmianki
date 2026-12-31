package pl.zmianki;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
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
            "entity.experience_orb.pickup", "block.note_block.pling", "block.bell.use",
            "entity.arrow.hit_player", "block.anvil.land", "entity.cat.ambient",
            "entity.chicken.egg", "block.amethyst_block.chime", "block.glass.break"};

    /** Gracze, których ostatnio uderzyłem: czas ostatniego ciosu. */
    private static final Map<PlayerEntity, Long> HIT = new HashMap<>();

    private static ClientWorld world;
    private static int ticks;
    static int nextId = -1000;
    private static float savedRain, savedThunder;
    private static boolean weatherForced;

    static boolean fakeOn;
    private static OtherClientPlayerEntity fake;
    private static Vec3d fakeHome;
    private static int fakeHits;
    private static long fakeRespawn;

    static void init() {
        Shapes.init();
        ClientTickEvents.END_CLIENT_TICK.register(Effects::tick);
        AttackEntityCallback.EVENT.register((player, w, hand, entity, hit) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (player != client.player) return ActionResult.PASS;
            if (entity instanceof SkinGhost) return ActionResult.FAIL;
            lastHit = System.currentTimeMillis();
            if (fake != null && entity == fake) {
                hitSound(client);
                Extras.attack(entity);
                hitFake(client);
                return ActionResult.FAIL; // serwer nic o nim nie wie, więc nic nie wysyłamy
            }
            if (entity instanceof PlayerEntity target) {
                hitSound(client);
                HIT.put(target, System.currentTimeMillis());
            }
            Extras.attack(entity);
            return ActionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, w, hand, entity, hit) ->
                fake != null && entity == fake ? ActionResult.FAIL : ActionResult.PASS);
    }

    private static long lastHit;

    /** Czy wyciszyć zwykły dźwięk ciosu z gry (używane przez mixin). */
    public static boolean muted(Identifier id) {
        if (!Visuals.on("hit") || Visuals.opt("hit.original", 0, 2) != 1) return false;
        String path = id.getPath();
        return path.startsWith("entity.player.attack.")
                || path.startsWith("entity.player.hurt") && System.currentTimeMillis() - lastHit < 600;
    }

    static void sound(MinecraftClient client, String id, float pitch, float volume) {
        client.getSoundManager().play(PositionedSoundInstance.master(
                SoundEvent.of(Identifier.ofVanilla(id)), pitch, volume));
    }

    /** Dzwonek z tonem z suwaka (0.50 - 1.50). */
    static void bell(MinecraftClient client, float pitch) {
        float volume = new float[]{0.3f, 0.6f, 1f}[Visuals.opt("hit.volume", 1, 3)];
        Dzwonek.play(-1, volume, pitch * Visuals.scale("hit"));
    }

    static void hitSound(MinecraftClient client) {
        if (!Visuals.on("hit")) return;
        float volume = new float[]{0.3f, 0.6f, 1f}[Visuals.opt("hit.volume", 1, 3)];
        int all = HIT_SOUNDS.length + 7; // 7 własnych dźwięków po tych z gry
        int i = Visuals.opt("hit.sound", 0, all + 1);
        if (i == all) i = R.nextInt(all); // losowy
        float pitch = Visuals.opt("hit.pitch", 0, 2) == 1 ? 0.7f + R.nextFloat() * 0.8f : 1f;
        if (i == 2) { // prawdziwy dzwonek; słucha też głównej głośności gry
            bell(client, pitch);
            return;
        }
        if (i >= HIT_SOUNDS.length) {
            Dzwonek.play(i - HIT_SOUNDS.length, volume, pitch);
            return;
        }
        sound(client, HIT_SOUNDS[i], pitch, volume);
    }

    private static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            fake = null;
            weatherForced = false;
            Shapes.clear();
            SkinGhost.clear();
            HIT.clear();
        }
        if (world == null || client.player == null || client.isPaused()) return;
        ticks++;

        tickFake(client);
        SkinGhost.tickAll(world);
        tickKills(client);
        tickWeather(client);

        for (PlayerEntity p : world.getPlayers()) {
            if (Visuals.on("trail") && visible(p) && allowed("trail", p == client.player)) {
                if (Visuals.opt("trail.pattern", 0, 6) == 5) Soft.smokeStep(p);
                else Shapes.step(p);
            }
            if (Visuals.on("ribbon") && visible(p) && allowed("ribbon", p == client.player)) Shapes.ribbonStep(p);
        }
    }

    /** Tylko gracze, których i tak widzę: nic nie zdradza tych za ścianą ani skradających się. */
    static boolean visible(PlayerEntity p) {
        ClientPlayerEntity me = MinecraftClient.getInstance().player;
        if (me == null || p.isInvisible() || p instanceof SkinGhost) return false;
        return p == me || (!p.isSneaking() && me.squaredDistanceTo(p) <= 32 * 32 && me.canSee(p));
    }

    /** 0 = wszyscy, 1 = tylko ja, 2 = tylko inni. */
    static boolean allowed(String id, boolean me) {
        int who = Visuals.opt(id + ".who", 0, 3);
        return who == 0 || (who == 1) == me;
    }

    private static void particle(ParticleEffect p, double x, double y, double z) {
        world.addParticle(p, x, y, z, 0, 0, 0);
    }

    private static void tickKills(MinecraftClient client) {
        long now = System.currentTimeMillis();
        HIT.entrySet().removeIf(e -> {
            PlayerEntity p = e.getKey();
            if (now - e.getValue() > 5000) return true;
            if (p.isDead()) {
                kill(client, p);
                return true;
            }
            return false;
        });
    }

    /** Czy dany efekt po zabiciu jest włączony; domyślnie jak w dawnym wyborze "Efekt". */
    static int killDefault(int which) {
        int style = Visuals.opt("kill.style", 0, 4);
        return style == which || style == 3 ? 1 : 0;
    }

    private static void kill(MinecraftClient client, PlayerEntity target) {
        Vec3d pos = target.getPos();
        if (!Visuals.on("kill")) return;
        int ghost = Visuals.opt("kill.figure", 3, 4);
        if (ghost == 1) Duch.spawn(pos);
        if (ghost == 2 && target instanceof net.minecraft.client.network.AbstractClientPlayerEntity skin) {
            SkinGhost.spawn(world, skin, nextId--, false);
        }
        if (ghost == 3 && target instanceof net.minecraft.client.network.AbstractClientPlayerEntity skin) {
            SkinGhost.spawn(world, skin, nextId--, true);
        }
        int special = Visuals.opt("kill.special", 0, 6);
        for (int kind = 1; kind <= 4; kind++) {
            if (special == kind || special == 5) Shapes.finisher(kind, pos, Visuals.color("kill.color", 4));
        }
        if (Visuals.opt("kill.burst", killDefault(0), 2) == 1) {
            Bits.burst(Visuals.opt("kill.shape", 0, Bits.NAMES.length), Visuals.color("kill.color", 4), 90,
                    pos.x, pos.y + 1, pos.z, 4, 0.11f);
            sound(client, "block.glass.break", 0.8f, 1f);
        }
        if (Visuals.opt("kill.bolt", killDefault(1), 2) == 1) {
            LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, world);
            bolt.setId(nextId--);
            bolt.refreshPositionAfterTeleport(pos.x, pos.y, pos.z);
            bolt.setCosmetic(true);
            world.addEntity(bolt);
        }
        if (Visuals.opt("kill.splash", killDefault(2), 2) == 1) {
            Shapes.finisher(0, pos, 0x38BDF8);
            Bits.burst(3, 0x7DD3FC, 110, pos.x, pos.y + 0.3, pos.z, 4.5, 0.07f);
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
                : ParticleTypes.CHERRY_LEAVES;
        Vec3d c = client.player.getPos();
        int count = 12;
        if (type == 5) { // gwiazdy
            for (int i = 0; i < 2; i++) {
                Bits.drift(0, 0xFFF3B0, c.x + (R.nextDouble() - 0.5) * 24, c.y + 2 + R.nextDouble() * 6,
                        c.z + (R.nextDouble() - 0.5) * 24, -0.8, 0.09f);
            }
            return;
        }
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
        fake = FakeSkin.create(world);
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
            kill(client, fake);
            removeFake();
            fakeRespawn = System.currentTimeMillis() + 2000;
        }
    }
}
