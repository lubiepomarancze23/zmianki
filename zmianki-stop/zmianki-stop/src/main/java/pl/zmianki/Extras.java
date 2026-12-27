package pl.zmianki;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Dodatkowe visualsy. Tylko po stronie klienta, tylko na widocznych celach. */
public final class Extras {
    private static final Random R = new Random();

    private static LivingEntity target;
    private static float lastHealth;
    private static long hitAt, comboAt;
    private static int combo, lastHurt;
    private static boolean wasOnGround = true, gaveVision;
    private static ClientWorld world;
    private static int ticks;

    private record Number(String text, long at, int dx) {}
    private record Ring(double x, double y, double z, int start) {}

    private static final List<Number> NUMBERS = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();

    /** Wartość wybrana w opcjach (prawy przycisk). */
    private static int pick(String key, int def, int... values) {
        return values[Visuals.opt(key, def, values.length)];
    }

    private static float scale(String id) {
        return new float[]{0.75f, 1f, 1.4f}[Visuals.opt(id + ".size", 1, 3)];
    }

    /** Skaluje rysowanie wokół punktu; po narysowaniu trzeba wywołać pop(). */
    private static void push(DrawContext ctx, int x, int y, float s) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(s, s, 1);
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(Extras::tick);
    }

    static void attack(Entity entity) {
        if (!(entity instanceof LivingEntity living) || living.isInvisible()) return;
        if (target != living) {
            target = living;
            lastHealth = living.getHealth();
            combo = 0;
        }
        hitAt = System.currentTimeMillis();
        comboAt = hitAt;
        combo++;
        if (world == null) return;
        double y = living.getY() + living.getHeight() * 0.6;
        if (Visuals.on("particles")) {
            int style = Visuals.opt("particles.style", 0, 5);
            ParticleEffect p = switch (style) {
                case 1 -> ParticleTypes.CRIT;
                case 2 -> ParticleTypes.ENCHANTED_HIT;
                case 3 -> ParticleTypes.HEART;
                case 4 -> ParticleTypes.FLAME;
                default -> dust("particles.color", 0, 1f);
            };
            int count = pick("particles.amount", 1, 8, 18, 35);
            for (int i = 0; i < count; i++) burst(p, living.getX(), y, living.getZ(), 0.6);
        }
        if (Visuals.on("bubbles")) {
            double spread = new double[]{0.5, 0.9, 1.6}[Visuals.opt("bubbles.spread", 1, 3)];
            int count = pick("bubbles.amount", 1, 7, 14, 30);
            for (int i = 0; i < count; i++) burst(ParticleTypes.BUBBLE_POP, living.getX(), y, living.getZ(), spread);
        }
    }

    /** Wywoływane przez mixin, gdy komuś pęknie totem. */
    public static void totem(Entity entity) {
        if (!Visuals.on("totem") || world == null) return;
        if (entity instanceof PlayerEntity p && !Effects.visible(p)) return;
        ParticleEffect d = dust("totem.color", 5, 1.5f);
        for (int i = 0; i < pick("totem.amount", 1, 40, 80, 160); i++) burst(d, entity.getX(), entity.getY() + 1, entity.getZ(), 1.8);
    }

    public static boolean noHurtCam() {
        return Visuals.on("hurtcam");
    }

    /** Długość machnięcia ręką w tickach albo 0, gdy zostaje zwykła. */
    public static int swingDuration() {
        if (!Visuals.on("swing")) return 0;
        return pick("swing.speed", 2, 4, 9, 13, 20);
    }

    private static ParticleEffect dust(String key, int def, float size) {
        return new DustParticleEffect(Visuals.color(key, def), size);
    }

    private static void burst(ParticleEffect p, double x, double y, double z, double spread) {
        world.addParticle(p, x + (R.nextDouble() - 0.5) * spread, y + (R.nextDouble() - 0.5) * spread,
                z + (R.nextDouble() - 0.5) * spread, (R.nextDouble() - 0.5) * 0.2, R.nextDouble() * 0.15,
                (R.nextDouble() - 0.5) * 0.2);
    }

    private static void circle(ParticleEffect p, double x, double y, double z, double r, int points, double turn) {
        for (int i = 0; i < points; i++) {
            double a = turn + i * Math.PI * 2 / points;
            world.addParticle(p, x + Math.cos(a) * r, y, z + Math.sin(a) * r, 0, 0, 0);
        }
    }

    private static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            target = null;
            gaveVision = false;
            NUMBERS.clear();
            RINGS.clear();
        }
        if (world == null || client.player == null || client.isPaused()) return;
        ticks++;
        var me = client.player;
        long now = System.currentTimeMillis();

        // obrażenia celu
        if (target != null) {
            float health = target.getHealth();
            if (health < lastHealth - 0.05f && now - hitAt < 800) {
                NUMBERS.add(new Number(String.format("-%.1f", lastHealth - health), now, R.nextInt(40) - 20));
            }
            lastHealth = health;
            if (target.isRemoved() || now - hitAt > 6000) target = null;
        }
        int life = pick("damage.time", 1, 500, 900, 1800);
        NUMBERS.removeIf(n -> now - n.at() > life);
        // combo kończy się po chwili przerwy albo gdy sam dostanę
        if (now - comboAt > pick("combo.time", 1, 2000, 3000, 5000) || me.hurtTime > lastHurt) combo = 0;
        lastHurt = me.hurtTime;

        // skoki
        boolean ground = me.isOnGround();
        if (wasOnGround && !ground && me.getVelocity().y > 0) {
            if (Visuals.on("jumpcircle")) RINGS.add(new Ring(me.getX(), me.getY() + 0.05, me.getZ(), ticks));
            if (Visuals.on("jumpfx")) {
                ParticleEffect p = dust("jumpfx.color", 1, 1f);
                for (int i = 0; i < pick("jumpfx.amount", 1, 8, 20, 45); i++) burst(p, me.getX(), me.getY() + 0.1, me.getZ(), 0.8);
            }
        }
        wasOnGround = ground;
        RINGS.removeIf(r -> ticks - r.start() > pick("jumpcircle.time", 1, 6, 10, 18));
        for (Ring r : RINGS) {
            double size = 0.3 + (ticks - r.start()) * new double[]{0.08, 0.14, 0.22}[Visuals.opt("jumpcircle.size", 1, 3)];
            circle(dust("jumpcircle.color", 1, 0.7f), r.x(), r.y(), r.z(), size, 28, 0);
        }

        // znacznik celu
        if (Visuals.on("esp") && target != null && ticks % 2 == 0
                && (!(target instanceof PlayerEntity p) || Effects.visible(p)) && me.canSee(target)) {
            double wave = (Math.sin(ticks * 0.2) + 1) / 2 * target.getHeight();
            double r = new double[]{0.5, 0.7, 1.0}[Visuals.opt("esp.size", 1, 3)];
            ParticleEffect d = dust("esp.color", 4, 0.6f);
            double x = target.getX(), y = target.getY(), z = target.getZ();
            switch (Visuals.opt("esp.style", 0, 3)) {
                case 1 -> { // dwa kręgi
                    circle(d, x, y + 0.1, z, r, 14, ticks * 0.15);
                    circle(d, x, y + target.getHeight(), z, r, 14, -ticks * 0.15);
                }
                case 2 -> { // spirala
                    for (int i = 0; i < 12; i++) {
                        circle(d, x, y + target.getHeight() * i / 12, z, r, 1, ticks * 0.2 + i * 0.6);
                    }
                }
                default -> circle(d, x, y + wave, z, r, 12, ticks * 0.15);
            }
        }

        // kapelusz
        if (Visuals.on("hat") && ticks % 3 == 0) {
            for (PlayerEntity p : world.getPlayers()) {
                boolean self = p == me;
                if (self && client.options.getPerspective().isFirstPerson()) continue;
                if (!Effects.visible(p) || !Effects.allowed("hat", self)) continue;
                ParticleEffect d = dust("hat.color", 4, 0.4f);
                float s = scale("hat");
                for (int layer = 0; layer < 4; layer++) {
                    circle(d, p.getX(), p.getY() + p.getHeight() + 0.05 + layer * 0.09, p.getZ(),
                            (0.55 - layer * 0.16) * s, 16 - layer * 4, 0);
                }
            }
        }

        // cząsteczki w powietrzu
        if (Visuals.on("ambient")) {
            ParticleEffect p = switch (Visuals.opt("ambient.style", 0, 4)) {
                case 1 -> ParticleTypes.END_ROD;
                case 2 -> ParticleTypes.CHERRY_LEAVES;
                case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
                default -> dust("ambient.color", 0, 0.8f);
            };
            for (int i = 0; i < pick("ambient.amount", 1, 1, 2, 6); i++) {
                world.addParticle(p, me.getX() + (R.nextDouble() - 0.5) * 20, me.getY() + R.nextDouble() * 6,
                        me.getZ() + (R.nextDouble() - 0.5) * 20, 0, 0, 0);
            }
        }

        // fullbright: lokalny efekt widzenia w ciemności
        boolean dark = Visuals.opt("bright.when", 0, 2) == 0 || !world.isSkyVisible(me.getBlockPos().up());
        if (Visuals.on("bright") && dark) {
            if (!me.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                me.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
                gaveVision = true;
            }
        } else if (gaveVision) {
            me.removeStatusEffect(StatusEffects.NIGHT_VISION);
            gaveVision = false;
        }
    }

    static void hud(DrawContext ctx, MinecraftClient client, int w, int h) {
        var text = client.textRenderer;
        var me = client.player;
        long now = System.currentTimeMillis();
        int cx = w / 2, cy = h / 2;

        // czerwone ramki po otrzymaniu ciosu (opcja No Hurt Cam)
        int flash = pick("hurtcam.flash", 0, 0, 2, 5);
        if (Visuals.on("hurtcam") && flash > 0 && me.hurtTime > 0) {
            int c = 0x90000000 | Visuals.color("hurtcam.color", 4);
            ctx.fill(0, 0, w, flash, c);
            ctx.fill(0, h - flash, w, h, c);
            ctx.fill(0, flash, flash, h - flash, c);
            ctx.fill(w - flash, flash, w, h - flash, c);
        }
        if (Visuals.on("marker") && now - hitAt < pick("marker.time", 1, 120, 250, 500)) {
            int c = 0xFF000000 | Visuals.color("marker.color", 6);
            boolean plus = Visuals.opt("marker.style", 0, 2) == 1;
            push(ctx, cx, cy, scale("marker"));
            for (int i = 4; i < 9; i++) {
                if (plus) {
                    ctx.fill(i, 0, i + 1, 1, c);
                    ctx.fill(-i, 0, -i + 1, 1, c);
                    ctx.fill(0, i, 1, i + 1, c);
                    ctx.fill(0, -i, 1, -i + 1, c);
                } else {
                    ctx.fill(i, i, i + 1, i + 1, c);
                    ctx.fill(-i, i, -i + 1, i + 1, c);
                    ctx.fill(i, -i, i + 1, -i + 1, c);
                    ctx.fill(-i, -i, -i + 1, -i + 1, c);
                }
            }
            ctx.getMatrices().pop();
        }
        if (Visuals.on("damage")) {
            int c = 0xFF000000 | Visuals.color("damage.color", 4);
            for (Number n : NUMBERS) {
                int up = (int) ((now - n.at()) / 30);
                push(ctx, cx + 16 + n.dx(), cy - 10 - up, scale("damage"));
                ctx.drawTextWithShadow(text, n.text(), 0, 0, c);
                ctx.getMatrices().pop();
            }
        }
        if (Visuals.on("ring") && me.getAttackCooldownProgress(0) < 1) {
            int c = 0xFF000000 | Visuals.color("ring.color", 1);
            int radius = pick("ring.size", 1, 9, 14, 22);
            int thick = pick("ring.thick", 1, 1, 2, 3);
            int end = (int) (360 * me.getAttackCooldownProgress(0));
            for (int a = 0; a < end; a += 4) {
                int x = cx + (int) Math.round(Math.sin(Math.toRadians(a)) * radius);
                int y = cy - (int) Math.round(Math.cos(Math.toRadians(a)) * radius);
                ctx.fill(x, y, x + thick, y + thick, c);
            }
        }
        if (Visuals.on("combo") && combo > 1) {
            push(ctx, cx, h - 70, scale("combo"));
            ctx.drawCenteredTextWithShadow(text, "§l" + combo + "x COMBO", 0, 0,
                    0xFF000000 | Visuals.color("combo.color", 5));
            ctx.getMatrices().pop();
        }
        if (Visuals.on("targethud") && target != null
                && (!(target instanceof PlayerEntity p) || Effects.visible(p))) {
            float s = scale("targethud");
            int pos = Visuals.opt("targethud.pos", 0, 3); // przy celowniku, na dole, lewa góra
            int x = pos == 0 ? cx + 30 : pos == 1 ? cx - (int) (60 * s) : 6;
            int y = pos == 0 ? cy + 30 : pos == 1 ? h - 90 - (int) (30 * s) : 90;
            float part = Math.max(0, Math.min(1, target.getHealth() / target.getMaxHealth()));
            push(ctx, x, y, s);
            ctx.fill(0, 0, 120, 30, 0xC015141F);
            ctx.drawTextWithShadow(text, target.getName().getString(), 6, 6, 0xFFFFFFFF);
            ctx.drawTextWithShadow(text, String.format("%.1f", target.getHealth()), 94, 6, 0xFFB9B7D6);
            ctx.fill(6, 20, 114, 24, 0xFF26243F);
            ctx.fill(6, 20, 6 + (int) (108 * part), 24, 0xFF000000 | Visuals.color("targethud.color", 0));
            ctx.getMatrices().pop();
        }
        if (Visuals.on("watermark")) {
            int mode = Visuals.opt("watermark.mode", 0, 3);
            String fps = client.getCurrentFps() + " FPS";
            String s = mode == 1 ? "SharkClient" : mode == 2 ? fps : "SharkClient | " + fps;
            int pos = Visuals.opt("watermark.pos", 0, 3); // środek, lewa, prawa
            int x = pos == 0 ? cx - text.getWidth(s) / 2 : pos == 1 ? 9 : w - text.getWidth(s) - 9;
            ctx.fill(x - 5, 3, x + text.getWidth(s) + 5, 16, 0xC015141F);
            ctx.drawTextWithShadow(text, s, x, 6, 0xFF000000 | Visuals.color("watermark.color", 0));
        }
        if (Visuals.on("potions")) {
            boolean right = Visuals.opt("potions.pos", 0, 2) == 1;
            float s = scale("potions");
            int row = 0;
            for (StatusEffectInstance e : me.getStatusEffects()) {
                if (e.isInfinite() && !e.shouldShowIcon()) continue;
                int sec = e.getDuration() / 20;
                String time = e.isInfinite() ? "--" : String.format("%d:%02d", sec / 60, sec % 60);
                String line = e.getEffectType().value().getName().getString()
                        + " " + (e.getAmplifier() + 1) + "  " + time;
                int x = right ? w - 6 - (int) (text.getWidth(line) * s) : 6;
                push(ctx, x, cy - 30 + (int) (row++ * 11 * s), s);
                ctx.drawTextWithShadow(text, line, 0, 0, 0xFF000000 | Visuals.color("potions.color", 6));
                ctx.getMatrices().pop();
            }
        }
    }
}
