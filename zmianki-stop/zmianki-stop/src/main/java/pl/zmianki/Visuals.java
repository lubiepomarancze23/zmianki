package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

/** Kosmetyczne efekty widoczne tylko u Ciebie. */
public final class Visuals {

    public static final class Settings {
        boolean ring, ghosts, hit, kill, hat, halo, aura, wings, trail, jump, targetHud, marker, sound, keys;
        int color, particle;

        public void save() {
            try {
                Files.writeString(FILE, new Gson().toJson(this));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("zmianki-visuals.json");
    static final Settings S = load();

    static final String[] COLOR_NAMES = {"Fiolet", "Błękit", "Róż", "Zieleń", "Czerwień", "Złoto", "Tęcza"};
    private static final int[] COLORS = {0xA855F7, 0x22D3EE, 0xFF4FD8, 0x4ADE80, 0xFF4444, 0xFFD700};

    static final String[] PARTICLE_NAMES = {"Gwiazdki", "Serca", "Płomienie", "Iskry", "Krytyki", "Magia",
            "Dusze", "Portal", "Nutki", "Totem", "Wiśnia", "Śnieg"};
    private static final ParticleEffect[] PARTICLES = {ParticleTypes.END_ROD, ParticleTypes.HEART,
            ParticleTypes.FLAME, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CRIT, ParticleTypes.ENCHANTED_HIT,
            ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.PORTAL, ParticleTypes.NOTE,
            ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.CHERRY_LEAVES, ParticleTypes.SNOWFLAKE};

    private static LivingEntity target;
    private static long hitAt;
    private static int age;
    private static boolean wasOnGround = true;
    private static double jumpX, jumpY, jumpZ;
    private static int jumpAge = 100;

    private static Settings load() {
        try {
            Settings s = new Gson().fromJson(Files.readString(FILE), Settings.class);
            return s != null ? s : new Settings();
        } catch (Exception e) {
            return new Settings();
        }
    }

    static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (world.isClient && player == client.player && entity instanceof LivingEntity living) {
                target = living;
                hitAt = System.currentTimeMillis();
                if (S.hit) burst(world, living, 14);
                if (S.sound) client.player.playSound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.4f);
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Visuals::tick);
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> hud(ctx));
    }

    private static void burst(World world, LivingEntity e, int count) {
        ParticleEffect effect = PARTICLES[Math.floorMod(S.particle, PARTICLES.length)];
        for (int i = 0; i < count; i++) {
            world.addParticle(effect,
                    e.getX() + (Math.random() - 0.5) * 0.8,
                    e.getY() + Math.random() * e.getHeight(),
                    e.getZ() + (Math.random() - 0.5) * 0.8,
                    (Math.random() - 0.5) * 0.3, Math.random() * 0.2, (Math.random() - 0.5) * 0.3);
        }
    }

    private static int color(double offset) {
        int i = Math.floorMod(S.color, COLOR_NAMES.length);
        if (i < COLORS.length) return COLORS[i];
        float hue = (float) (((System.currentTimeMillis() % 3000) / 3000.0 + offset) % 1.0);
        return MathHelper.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    private static void dot(World world, double x, double y, double z, double offset) {
        world.addParticle(new DustParticleEffect(color(offset), 0.55f), x, y, z, 0, 0, 0);
    }

    private static void circle(World world, double x, double y, double z, double radius, int points, double spin) {
        for (int i = 0; i < points; i++) {
            double a = spin + i * Math.PI * 2 / points;
            dot(world, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, i / (double) points);
        }
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null || client.world == null) {
            target = null;
            return;
        }
        if (client.isPaused()) return;
        World w = client.world;
        age++;

        if (target != null) {
            boolean recent = System.currentTimeMillis() - hitAt < 3000;
            if (recent && target.isDead()) {
                if (S.kill) burst(w, target, 60);
                target = null;
            } else if (!recent || target.isRemoved() || target.isInvisible()
                    || p.squaredDistanceTo(target) > 256 || !p.canSee(target)) {
                target = null;
            }
        }

        if (target != null) {
            double x = target.getX(), y = target.getY(), z = target.getZ(), h = target.getHeight();
            if (S.ring) {
                circle(w, x, y + h * (0.5 + 0.5 * Math.sin(age * 0.2)), z, 0.7, 20, age * 0.1);
            }
            if (S.ghosts) {
                for (int i = 0; i < 3; i++) {
                    double a = age * 0.35 + i * Math.PI * 2 / 3;
                    dot(w, x + Math.cos(a) * 0.8, y + h / 2 + Math.sin(a + i) * 0.6, z + Math.sin(a) * 0.8, i / 3.0);
                }
            }
        }

        double x = p.getX(), y = p.getY(), z = p.getZ(), h = p.getHeight();
        // efekty na sobie tylko w widoku z trzeciej osoby (F5), żeby nie zasłaniały ekranu
        if (!client.options.getPerspective().isFirstPerson() && !p.isInvisible()) {
            if (S.hat && age % 2 == 0) {
                for (int level = 0; level < 4; level++) {
                    circle(w, x, y + h + 0.05 + level * 0.09, z, 0.6 - level * 0.17, 16 - level * 4, age * 0.05);
                }
            }
            if (S.halo && age % 2 == 0) circle(w, x, y + h + 0.45, z, 0.32, 12, age * 0.1);
            if (S.aura) {
                for (int i = 0; i < 2; i++) {
                    double a = age * 0.25 + i * Math.PI;
                    dot(w, x + Math.cos(a) * 0.9, y + (age % 40) / 40.0 * h, z + Math.sin(a) * 0.9, i * 0.5);
                }
            }
            if (S.wings && age % 3 == 0) wings(w, p);
        }
        if (S.trail && p.squaredDistanceTo(p.prevX, p.prevY, p.prevZ) > 0.003) {
            dot(w, x, y + 0.15, z, 0);
            dot(w, (x + p.prevX) / 2, y + 0.15, (z + p.prevZ) / 2, 0.1);
        }

        boolean onGround = p.isOnGround();
        if (wasOnGround && !onGround && p.getVelocity().y > 0) {
            jumpX = x;
            jumpY = y;
            jumpZ = z;
            jumpAge = 0;
        }
        wasOnGround = onGround;
        if (S.jump && jumpAge < 10) {
            circle(w, jumpX, jumpY + 0.05, jumpZ, 0.3 + jumpAge * 0.15, 12 + jumpAge * 3, 0);
        }
        jumpAge++;
    }

    private static void wings(World w, ClientPlayerEntity p) {
        double yaw = Math.toRadians(p.bodyYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // przód
        double rx = -fz, rz = fx;                       // prawo
        double flap = 0.15 * Math.sin(age * 0.2);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 1; i <= 8; i++) {
                double out = i * 0.14;
                double up = 1.2 + Math.sin(i / 8.0 * Math.PI * 0.8) * 0.5;
                double back = 0.3 + flap * i / 8.0;
                for (int j = 0; j < 3; j++) {
                    dot(w, p.getX() - fx * back + rx * out * side,
                            p.getY() + up - j * (0.12 + i * 0.012),
                            p.getZ() - fz * back + rz * out * side, i / 8.0);
                }
            }
        }
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int accent = 0xFF000000 | color(0);

        if (S.marker && System.currentTimeMillis() - hitAt < 200) {
            int cx = w / 2, cy = h / 2;
            for (int i = 4; i < 8; i++) {
                ctx.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, accent);
                ctx.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, accent);
                ctx.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, accent);
                ctx.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, accent);
            }
        }

        if (S.targetHud && target != null) {
            int x = w / 2 + 14, y = h / 2 + 14;
            float hp = MathHelper.clamp(target.getHealth() / Math.max(1f, target.getMaxHealth()), 0f, 1f);
            ctx.fill(x, y, x + 120, y + 32, 0xD0120B2E);
            ctx.fill(x, y, x + 120, y + 1, accent);
            ctx.drawTextWithShadow(client.textRenderer, target.getName().getString(), x + 5, y + 5, 0xFFFFFFFF);
            ctx.drawTextWithShadow(client.textRenderer, String.format("%.1f HP", target.getHealth()),
                    x + 5, y + 16, 0xFFCFCFF5);
            ctx.fill(x + 5, y + 26, x + 115, y + 29, 0xFF302050);
            ctx.fill(x + 5, y + 26, x + 5 + (int) (110 * hp), y + 29, accent);
        }

        if (S.keys) {
            int x = 8, y = h - 110;
            key(ctx, client, client.options.forwardKey, "W", x + 22, y, 20, accent);
            key(ctx, client, client.options.leftKey, "A", x, y + 22, 20, accent);
            key(ctx, client, client.options.backKey, "S", x + 22, y + 22, 20, accent);
            key(ctx, client, client.options.rightKey, "D", x + 44, y + 22, 20, accent);
            key(ctx, client, client.options.attackKey, "LPM", x, y + 44, 31, accent);
            key(ctx, client, client.options.useKey, "PPM", x + 33, y + 44, 31, accent);
        }
    }

    private static void key(DrawContext ctx, MinecraftClient client, KeyBinding binding, String label,
                            int x, int y, int width, int accent) {
        ctx.fill(x, y, x + width, y + 20, binding.isPressed() ? accent : 0xA0120B2E);
        ctx.drawCenteredTextWithShadow(client.textRenderer, label, x + width / 2, y + 6, 0xFFFFFFFF);
    }
}
