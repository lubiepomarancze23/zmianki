package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.Vec3d;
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
        boolean ring, ghosts, hit, kill, hat, halo, aura, wings, trail, jump, targetHud, marker, sound, keys, tags;
        boolean spiral, land, dust, tophat, crown, horns, ears, cape, tail, planets, footring, percent;
        int particle;
        java.util.Map<String, Integer> opt = new java.util.HashMap<>();

        int get(String key, int def) {
            return opt == null ? def : opt.getOrDefault(key, def);
        }

        void set(String key, int value) {
            if (opt == null) opt = new java.util.HashMap<>();
            opt.put(key, value);
        }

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

    static final float[] SIZES = {0.6f, 0.8f, 1f, 1.3f, 1.6f};
    static final float[] SPEEDS = {0.5f, 1f, 2f};
    static final int[] RANGES = {16, 32, 48};

    private static float size(String id) {
        return SIZES[Math.floorMod(S.get(id + ".size", 2), SIZES.length)];
    }

    private static float speed(String id) {
        return SPEEDS[Math.floorMod(S.get(id + ".speed", 1), SPEEDS.length)];
    }

    private static LivingEntity target;
    private static long hitAt;
    private static int age;
    private static boolean wasOnGround = true;
    private static double jumpX, jumpY, jumpZ;
    private static int jumpAge = 100;
    private static double landX, landY, landZ;
    private static int landAge = 100;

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
                if (S.hit) burst(world, living, (int) (14 * size("hit")));
                if (S.sound) client.player.playSound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.4f * speed("sound"));
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Visuals::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(Visuals::nametags);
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

    private static int color(String id, double offset) {
        int i = Math.floorMod(S.get(id + ".color", id.equals("percent") ? 5 : 0), COLOR_NAMES.length);
        if (i < COLORS.length) return COLORS[i];
        float hue = (float) (((System.currentTimeMillis() % 3000) / 3000.0 + offset) % 1.0);
        return MathHelper.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    private static void dot(World world, String id, double x, double y, double z, double offset) {
        world.addParticle(new DustParticleEffect(color(id, offset), 0.55f), x, y, z, 0, 0, 0);
    }

    private static void circle(World world, String id, double x, double y, double z, double radius, int points, double spin) {
        for (int i = 0; i < points; i++) {
            double a = spin + i * Math.PI * 2 / points;
            dot(world, id, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, i / (double) points);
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
                if (S.kill) burst(w, target, (int) (60 * size("kill")));
                target = null;
            } else if (!recent || target.isRemoved() || target.isInvisible()
                    || p.squaredDistanceTo(target) > 256 || !p.canSee(target)) {
                target = null;
            }
        }

        if (target != null) {
            double x = target.getX(), y = target.getY(), z = target.getZ(), h = target.getHeight();
            if (S.ring) {
                double t = age * speed("ring");
                circle(w, "ring", x, y + h * (0.5 + 0.5 * Math.sin(t * 0.2)), z, 0.7 * size("ring"), 20, t * 0.1);
            }
            if (S.spiral) {
                double t = age * 0.3 * speed("spiral");
                for (int i = 0; i < 2; i++) {
                    double a = t + i * Math.PI;
                    double r = 0.7 * size("spiral");
                    dot(w, "spiral", x + Math.cos(a) * r, y + (t * 0.25 % 1.0) * h, z + Math.sin(a) * r, i * 0.5);
                }
            }
            if (S.ghosts) {
                for (int i = 0; i < 3; i++) {
                    double a = age * 0.35 * speed("ghosts") + i * Math.PI * 2 / 3;
                    double r = 0.8 * size("ghosts");
                    dot(w, "ghosts", x + Math.cos(a) * r, y + h / 2 + Math.sin(a + i) * 0.6, z + Math.sin(a) * r, i / 3.0);
                }
            }
        }

        double x = p.getX(), y = p.getY(), z = p.getZ(), h = p.getHeight();
        // efekty na sobie tylko w widoku z trzeciej osoby (F5), żeby nie zasłaniały ekranu
        if (!client.options.getPerspective().isFirstPerson() && !p.isInvisible()) {
            if (S.hat && age % 2 == 0) {
                for (int level = 0; level < 4; level++) {
                    circle(w, "hat", x, y + h + 0.05 + level * 0.09, z, (0.6 - level * 0.17) * size("hat"), 16 - level * 4, age * 0.05);
                }
            }
            if (S.halo && age % 2 == 0) circle(w, "halo", x, y + h + 0.45, z, 0.32 * size("halo"), 12, age * 0.1);
            if (S.aura) {
                for (int i = 0; i < 2; i++) {
                    double a = age * 0.25 * speed("aura") + i * Math.PI;
                    double r = 0.9 * size("aura");
                    dot(w, "aura", x + Math.cos(a) * r, y + (age % 40) / 40.0 * h, z + Math.sin(a) * r, i * 0.5);
                }
            }
            if (S.wings && age % 3 == 0) wings(w, p);
            if (age % 3 == 0) cosmetics(w, p);
            if (S.planets) {
                for (int i = 0; i < 3; i++) {
                    double a = age * (0.12 + i * 0.05) * speed("planets") + i * 2.1;
                    double r = (0.7 + i * 0.25) * size("planets");
                    dot(w, "planets", x + Math.cos(a) * r, y + h * 0.6 + Math.sin(a) * 0.25 * (i - 1),
                            z + Math.sin(a) * r, i / 3.0);
                }
            }
            if (S.footring && age % 2 == 0) {
                circle(w, "footring", x, y + 0.05, z, 0.8 * size("footring"), 14, age * 0.08 * speed("footring"));
            }
        }
        if (S.trail && p.squaredDistanceTo(p.prevX, p.prevY, p.prevZ) > 0.003) {
            dot(w, "trail", x, y + 0.15, z, 0);
            dot(w, "trail", (x + p.prevX) / 2, y + 0.15, (z + p.prevZ) / 2, 0.1);
        }

        if (S.dust && age % 2 == 0) {
            double r = 5 * size("dust");
            dot(w, "dust", x + (Math.random() - 0.5) * r * 2, y + Math.random() * 3,
                    z + (Math.random() - 0.5) * r * 2, Math.random());
        }

        boolean onGround = p.isOnGround();
        if (!wasOnGround && onGround) {
            landX = x;
            landY = y;
            landZ = z;
            landAge = 0;
        }
        if (S.land && landAge < 8) {
            circle(w, "land", landX, landY + 0.05, landZ, (1.4 - landAge * 0.12) * size("land"), 24 - landAge * 2, 0);
        }
        landAge++;
        if (wasOnGround && !onGround && p.getVelocity().y > 0) {
            jumpX = x;
            jumpY = y;
            jumpZ = z;
            jumpAge = 0;
        }
        wasOnGround = onGround;
        if (S.jump && jumpAge < 10) {
            circle(w, "jump", jumpX, jumpY + 0.05, jumpZ, (0.3 + jumpAge * 0.15) * size("jump"), 12 + jumpAge * 3, 0);
        }
        jumpAge++;
    }

    private static void wings(World w, ClientPlayerEntity p) {
        double yaw = Math.toRadians(p.bodyYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // przód
        double rx = -fz, rz = fx;                       // prawo
        double flap = 0.15 * Math.sin(age * 0.2 * speed("wings"));
        float s = size("wings");
        for (int side = -1; side <= 1; side += 2) {
            int style = Math.floorMod(S.get("wings.style", 0), 3);
            for (int i = 1; i <= 8; i++) {
                double out = i * 0.14 * s;
                double back = 0.3 + flap * i / 8.0;
                double top = 1.2 + Math.sin(i / 8.0 * Math.PI * 0.8) * 0.5;
                double[] ups;
                if (style == 1) {          // nietoperz: postrzępiony dół
                    double low = top - (i % 3 == 0 ? 0.55 : 0.2);
                    ups = new double[]{top, low};
                } else if (style == 2) {   // motyl: dwa płaty
                    double lobe = Math.sin(i / 8.5 * Math.PI);
                    ups = new double[]{1.25 + lobe * 0.55, 1.2, 1.15 - lobe * 0.65};
                } else {                   // anioł
                    ups = new double[]{top, top - 0.12 - i * 0.012, top - 0.24 - i * 0.024};
                }
                for (double up : ups) {
                    dot(w, "wings", p.getX() - fx * back + rx * out * side, p.getY() + up,
                            p.getZ() - fz * back + rz * out * side, i / 8.0);
                }
            }
        }
    }

    /** Punkt względem gracza: w prawo, w górę, do przodu. */
    private static void at(World w, ClientPlayerEntity p, String id, float yawDegrees,
                           double right, double up, double forward) {
        double yaw = Math.toRadians(yawDegrees);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        dot(w, id, p.getX() + fx * forward - fz * right, p.getY() + up,
                p.getZ() + fz * forward + fx * right, up * 0.4);
    }

    private static void cosmetics(World w, ClientPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ(), h = p.getHeight();
        if (S.tophat) {
            float s = size("tophat");
            circle(w, "tophat", x, y + h + 0.03, z, 0.45 * s, 18, 0);
            for (int i = 1; i <= 4; i++) circle(w, "tophat", x, y + h + 0.03 + i * 0.1 * s, z, 0.25 * s, 12, 0);
        }
        if (S.crown) {
            float s = size("crown");
            circle(w, "crown", x, y + h + 0.08, z, 0.32 * s, 18, 0);
            circle(w, "crown", x, y + h + 0.18, z, 0.32 * s, 6, 0);
            circle(w, "crown", x, y + h + 0.27, z, 0.32 * s, 6, 0);
        }
        if (S.horns) {
            float s = size("horns");
            for (int i = 0; i < 6; i++) {
                for (int side = -1; side <= 1; side += 2) {
                    at(w, p, "horns", p.headYaw, side * (0.22 + i * 0.035 * s), h - 0.05 + i * 0.07 * s, 0);
                }
            }
        }
        if (S.ears) {
            float s = size("ears");
            for (int i = 0; i <= 3; i++) {
                for (int side = -1; side <= 1; side += 2) {
                    at(w, p, "ears", p.headYaw, side * (0.3 - i * 0.03), h + i * 0.07 * s, 0);
                    at(w, p, "ears", p.headYaw, side * (0.06 + i * 0.05), h + i * 0.07 * s, 0);
                }
            }
        }
        if (S.cape) {
            float s = size("cape");
            double sway = Math.sin(age * 0.15 * speed("cape")) * 0.02;
            for (int j = 0; j < 9; j++) {
                for (int k = -3; k <= 3; k++) {
                    at(w, p, "cape", p.bodyYaw, k * 0.09 * s, h - 0.45 - j * 0.11 * s, -0.22 - j * (0.035 + sway));
                }
            }
        }
        if (S.tail) {
            float s = size("tail");
            for (int i = 1; i <= 11; i++) {
                double swing = Math.sin(age * 0.2 * speed("tail") + i * 0.35) * 0.035 * i;
                at(w, p, "tail", p.bodyYaw, swing, 0.75 - Math.sin(i / 11.0 * Math.PI) * 0.3, -0.15 - i * 0.075 * s);
            }
        }
    }

    /** Nametagi z HP, tylko dla graczy, których i tak widzisz (nie przez ściany). */
    private static void nametags(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (!S.tags || client.player == null || client.world == null || matrices == null
                || consumers == null || client.options.hudHidden) return;

        Vec3d camera = context.camera().getPos();
        float delta = context.tickCounter().getTickDelta(false);
        double range = RANGES[Math.floorMod(S.get("tags.range", 1), RANGES.length)];
        float scale = 0.025f * size("tags");

        for (PlayerEntity other : client.world.getPlayers()) {
            if (other == client.player || other.isInvisible() || other.isSneaking()
                    || client.player.squaredDistanceTo(other) > range * range
                    || !client.player.canSee(other)) continue;

            Vec3d pos = other.getLerpedPos(delta);
            matrices.push();
            matrices.translate(pos.x - camera.x, pos.y + other.getHeight() + 0.8 - camera.y, pos.z - camera.z);
            matrices.multiply(context.camera().getRotation());
            matrices.scale(scale, -scale, scale);

            line(client, matrices, consumers, other.getName().getString(), 0, 0xFF000000 | color("tags", 0));
            if (S.get("tags.bar", 1) == 1) {
                float hp = MathHelper.clamp(other.getHealth() / Math.max(1f, other.getMaxHealth()), 0f, 1f);
                int full = Math.round(hp * 20);
                String colorCode = hp > 0.6f ? "§a" : hp > 0.3f ? "§e" : "§c";
                line(client, matrices, consumers, colorCode + "|".repeat(full) + "§8" + "|".repeat(20 - full)
                        + " §f" + Math.round(other.getHealth()), 10, 0xFFFFFFFF);
            }
            matrices.pop();
        }
    }

    private static void line(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider consumers,
                             String text, int y, int color) {
        client.textRenderer.draw(text, -client.textRenderer.getWidth(text) / 2f, y, color, false,
                matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.NORMAL,
                0x80120B2E, LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int accent = 0xFF000000 | color("marker", 0);

        if (S.marker && System.currentTimeMillis() - hitAt < 200) {
            int cx = w / 2, cy = h / 2;
            for (int i = 4; i < (int) (8 * size("marker")) + 1; i++) {
                ctx.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, accent);
                ctx.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, accent);
                ctx.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, accent);
                ctx.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, accent);
            }
        }

        if (S.percent && client.targetedEntity instanceof PlayerEntity other && !other.isInvisible()) {
            ItemStack sword = other.getMainHandStack();
            Double p = sword.isIn(ItemTags.SWORDS) ? Guard.percent(sword) : null;
            if (p != null) {
                String text = (p == Math.floor(p) ? String.valueOf(p.intValue()) : String.valueOf(p)) + "%";
                float s = 1.5f * size("percent");
                ctx.getMatrices().push();
                ctx.getMatrices().translate(w / 2f, h / 2f + 12, 0);
                ctx.getMatrices().scale(s, s, 1);
                ctx.drawCenteredTextWithShadow(client.textRenderer, "§l" + text, 0, 0, 0xFF000000 | color("percent", 0));
                ctx.getMatrices().pop();
            }
        }

        if (S.targetHud && target != null) {
            accent = 0xFF000000 | color("targetHud", 0);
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
            accent = 0xFF000000 | color("keys", 0);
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
