package pl.zmianki;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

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
    private record Ring(double x, double y, double z, long start) {}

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
        WorldRenderEvents.AFTER_ENTITIES.register(Extras::render);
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
            Bits.burst(Visuals.opt("particles.style", 0, 5), Visuals.color("particles.color", 0),
                    pick("particles.amount", 1, 8, 18, 35), living.getX(), y, living.getZ(), 2.5, bit("particles"));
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
        Bits.burst(Visuals.opt("totem.style", 0, 5), Visuals.color("totem.color", 5),
                pick("totem.amount", 1, 40, 80, 160), entity.getX(), entity.getY() + 1, entity.getZ(), 4, 0.1f);
    }

    private static float bit(String id) {
        return new float[]{0.05f, 0.09f, 0.15f}[Visuals.opt(id + ".size", 1, 3)];
    }

    /** Mnożnik animacji totemu na ekranie; 1 to zwykła wielkość. */
    public static float totemScale() {
        if (!Visuals.on("totem")) return 1f;
        return new float[]{0.3f, 0.5f, 0.75f, 1f, 1.4f}[Visuals.opt("totem.screen", 3, 5)];
    }

    public static boolean noHurtCam() {
        return Visuals.on("hurtcam");
    }

    /** Długość machnięcia ręką w tickach albo 0, gdy zostaje zwykła. */
    public static int swingDuration() {
        if (!Visuals.on("swing")) return 0;
        return pick("swing.speed", 2, 4, 9, 13, 20);
    }

    private static void burst(net.minecraft.particle.ParticleEffect p, double x, double y, double z, double spread) {
        world.addParticle(p, x + (R.nextDouble() - 0.5) * spread, y + (R.nextDouble() - 0.5) * spread,
                z + (R.nextDouble() - 0.5) * spread, (R.nextDouble() - 0.5) * 0.2, R.nextDouble() * 0.15,
                (R.nextDouble() - 0.5) * 0.2);
    }

    private static int ringLife() {
        return pick("jumpcircle.time", 1, 300, 550, 900);
    }

    /** Pełne kształty w świecie (czapka, kręgi po skoku, znacznik celu). */
    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        var me = client.player;
        if (me == null || context.consumers() == null || context.matrixStack() == null) return;
        float delta = context.tickCounter().getTickDelta(false);
        Vec3d cam = context.camera().getPos();
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer out = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        long now = System.currentTimeMillis();

        Bits.render(out, m, context.camera());

        if (Visuals.on("hat")) {
            float scale = scale("hat");
            for (PlayerEntity p : context.world().getPlayers()) {
                boolean self = p == me;
                if (self && client.options.getPerspective().isFirstPerson()) continue;
                if (!Effects.visible(p) || !Effects.allowed("hat", self)) continue;
                int rgb = Visuals.color("hat.color", 4);
                Vec3d at = p.getLerpedPos(delta).subtract(cam);
                float y = (float) at.y + p.getHeight() - 0.06f;
                float r = 0.62f * scale;
                // stożek i jaśniejszy brzeg
                band(out, m, at, r, y, 0, y + 0.34f * scale, 0xB0000000 | rgb, 0xE0000000 | rgb);
                band(out, m, at, r + 0.025f, y - 0.005f, r - 0.015f, y + 0.012f, 0xFF000000 | rgb, 0xFF000000 | rgb);
            }
        }

        if (Visuals.on("jumpcircle")) {
            int rgb = Visuals.color("jumpcircle.color", 1);
            float max = new float[]{0.9f, 1.5f, 2.3f}[Visuals.opt("jumpcircle.size", 1, 3)];
            for (Ring ring : RINGS) {
                float t = Math.min(1f, (now - ring.start()) / (float) ringLife());
                float r = 0.25f + max * (1 - (1 - t) * (1 - t));
                int alpha = (int) (230 * (1 - t)) << 24;
                Vec3d at = new Vec3d(ring.x(), ring.y(), ring.z()).subtract(cam);
                float y = (float) at.y;
                band(out, m, at, r, y, r - 0.1f, y, alpha | rgb, alpha | rgb);
                band(out, m, at, r - 0.1f, y, r - 0.35f, y, alpha | rgb, rgb);
            }
        }

        if (Visuals.on("esp") && target != null && !target.isRemoved() && me.canSee(target)
                && (!(target instanceof PlayerEntity p) || Effects.visible(p))) {
            int rgb = Visuals.color("esp.color", 4);
            float r = new float[]{0.55f, 0.75f, 1f}[Visuals.opt("esp.size", 1, 3)];
            Vec3d at = target.getLerpedPos(delta).subtract(cam);
            float base = (float) at.y, height = target.getHeight();
            double time = now % 100000 / 1000.0;
            switch (Visuals.opt("esp.style", 0, 3)) {
                case 1 -> { // dwa kręgi
                    flatRing(out, m, at, r, base + 0.05f, rgb);
                    flatRing(out, m, at, r, base + height, rgb);
                }
                case 2 -> { // spirala
                    for (int i = 0; i < 60; i++) {
                        double a = time * 3 + i * 0.22;
                        double b = a + 0.22;
                        float y1 = base + height * i / 60, y2 = base + height * (i + 1) / 60;
                        quad(out, m, at, r, a, y1, r, b, y2, r, b, y2 + 0.07f, r, a, y1 + 0.07f,
                                0xD0000000 | rgb, 0xD0000000 | rgb);
                    }
                }
                default -> { // falujący krąg z poświatą
                    float y = base + (float) (Math.sin(time * 4) + 1) / 2 * height;
                    float tail = (float) -Math.cos(time * 4) * 0.35f;
                    flatRing(out, m, at, r, y, rgb);
                    band(out, m, at, r, y, r, y + tail, 0x90000000 | rgb, rgb);
                }
            }
        }
    }

    private static void flatRing(VertexConsumer out, Matrix4f m, Vec3d at, float r, float y, int rgb) {
        band(out, m, at, r, y, r - 0.06f, y, 0xFF000000 | rgb, 0xFF000000 | rgb);
        band(out, m, at, r, y, r, y + 0.04f, 0xFF000000 | rgb, 0xFF000000 | rgb);
    }

    /** Pełny pierścień między dwoma okręgami; przy promieniu 0 powstaje stożek. */
    private static void band(VertexConsumer out, Matrix4f m, Vec3d at, float r1, float y1, float r2, float y2,
                             int c1, int c2) {
        int parts = 48;
        for (int i = 0; i < parts; i++) {
            double a = i * Math.PI * 2 / parts, b = (i + 1) * Math.PI * 2 / parts;
            quad(out, m, at, r1, a, y1, r1, b, y1, r2, b, y2, r2, a, y2, c1, c2);
        }
    }

    /** Czworokąt z punktów (promień, kąt, wysokość): dwa pierwsze w kolorze c1, dwa kolejne w c2. */
    private static void quad(VertexConsumer out, Matrix4f m, Vec3d at,
                             float r1, double a1, float y1, float r2, double a2, float y2,
                             float r3, double a3, float y3, float r4, double a4, float y4, int c1, int c2) {
        vertex(out, m, at, r1, a1, y1, c1);
        vertex(out, m, at, r2, a2, y2, c1);
        vertex(out, m, at, r3, a3, y3, c2);
        vertex(out, m, at, r4, a4, y4, c2);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3d at, float r, double a, float y, int color) {
        out.vertex(m, (float) (at.x + Math.cos(a) * r), y, (float) (at.z + Math.sin(a) * r)).color(color);
    }

    private static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            target = null;
            gaveVision = false;
            NUMBERS.clear();
            RINGS.clear();
            Bits.clear();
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
            if (Visuals.on("jumpcircle")) RINGS.add(new Ring(me.getX(), me.getY() + 0.02, me.getZ(), now));
            if (Visuals.on("jumpfx")) {
                Bits.burst(Visuals.opt("jumpfx.style", 0, 5), Visuals.color("jumpfx.color", 1),
                        pick("jumpfx.amount", 1, 8, 20, 45), me.getX(), me.getY() + 0.15, me.getZ(), 2, bit("jumpfx"));
            }
        }
        wasOnGround = ground;
        RINGS.removeIf(r -> now - r.start() > ringLife());

        // cząsteczki w powietrzu
        if (Visuals.on("ambient")) {
            for (int i = 0; i < pick("ambient.amount", 1, 1, 2, 4); i++) {
                Bits.drift(Visuals.opt("ambient.style", 0, 5), Visuals.color("ambient.color", 0),
                        me.getX() + (R.nextDouble() - 0.5) * 20, me.getY() + R.nextDouble() * 6,
                        me.getZ() + (R.nextDouble() - 0.5) * 20, -0.15, 0.08f);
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

    private static void targetHud(DrawContext ctx, MinecraftClient client, LivingEntity entity, int w, int h) {
        var text = client.textRenderer;
        boolean player = entity instanceof AbstractClientPlayerEntity;
        int height = player ? 62 : 36;
        float s = scale("targethud");
        int pos = Visuals.opt("targethud.pos", 0, 3); // przy celowniku, na dole, lewa strona
        int x = pos == 0 ? w / 2 + 30 : pos == 1 ? w / 2 - (int) (64 * s) : 6;
        int y = pos == 0 ? h / 2 + 20 : pos == 1 ? h - 60 - (int) (height * s) : 90;
        float part = Math.max(0, Math.min(1, entity.getHealth() / entity.getMaxHealth()));
        int left = player ? 36 : 8;

        push(ctx, x, y, s);
        SpaceUi.box(ctx, 0, 0, 128, height, 8, 0x804A4770, 0x900E0D18);
        ctx.drawTextWithShadow(text, entity.getName().getString(), left, 7, 0xFFFFFFFF);
        ctx.drawTextWithShadow(text, String.format("%.1f HP", entity.getHealth()), left, 17, 0xFFB9B7D6);
        SpaceUi.round(ctx, left, 28, 122 - left, 5, 2, 0xA026243F);
        SpaceUi.round(ctx, left, 28, Math.max(4, (int) ((122 - left) * part)), 5, 2,
                0xFF000000 | Visuals.color("targethud.color", 0));
        if (entity instanceof AbstractClientPlayerEntity p) {
            face(ctx, p.getSkinTextures().texture(), 6, 7);
            ItemStack[] items = {p.getEquippedStack(EquipmentSlot.HEAD), p.getEquippedStack(EquipmentSlot.CHEST),
                    p.getEquippedStack(EquipmentSlot.LEGS), p.getEquippedStack(EquipmentSlot.FEET),
                    p.getMainHandStack(), p.getOffHandStack()};
            for (int i = 0; i < items.length; i++) {
                int ix = 6 + i * 20;
                SpaceUi.round(ctx, ix, 39, 18, 18, 5, 0x80292741);
                if (items[i].isEmpty()) continue;
                ctx.drawItem(items[i], ix + 1, 40);
                ctx.drawStackOverlay(text, items[i], ix + 1, 40);
            }
        }
        ctx.getMatrices().pop();
    }

    /** Twarz 24x24 z zaokrąglonymi rogami: rysowana wiersz po wierszu, z nakładką (czapką). */
    private static void face(DrawContext ctx, Identifier skin, int x, int y) {
        int size = 24, radius = 7;
        for (int row = 0; row < size; row++) {
            int edge = Math.min(row, size - 1 - row);
            double d = radius - edge - 0.5;
            int in = edge < radius ? radius - (int) Math.round(Math.sqrt(radius * radius - d * d)) : 0;
            // skóra 64x64 powiększona 3 razy: twarz zaczyna się w (24, 24), nakładka w (120, 24)
            for (int u : new int[]{24, 120}) {
                ctx.drawTexture(RenderLayer::getGuiTextured, skin, x + in, y + row, u + in, 24 + row,
                        size - 2 * in, 1, 192, 192);
            }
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
            targetHud(ctx, client, target, w, h);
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
