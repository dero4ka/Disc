package net.throwndiscs.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.network.SunFxPayload;
import net.throwndiscs.sun.ClientSunState;
import net.throwndiscs.sun.SunAbilities;
import org.joml.Matrix4f;

/** Объёмные эффекты Благословения Солнца: светящаяся геометрия с аддитивным смешиванием. */
@EventBusSubscriber(modid = ThrownDiscs.MODID, value = Dist.CLIENT)
public class SunRenderer {
    private static final int GOLD = 0xFFC21E;
    private static final int ORANGE = 0xFF6A00;
    private static final int LIGHT = 0xFFF3B0;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static VertexConsumer vc;
    private static Matrix4f mat;
    private static Vec3 cam;

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        long now = level.getGameTime();
        List<ClientSunState.Fx> list = ClientSunState.active(now);
        if (list.isEmpty()) return;

        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        cam = event.getCamera().getPosition();
        mat = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        vc = buffers.getBuffer(RenderType.lightning());

        for (ClientSunState.Fx fx : list) {
            SunFxPayload d = fx.data();
            float age = now - fx.start() + pt;
            Vec3 a = new Vec3(d.x(), d.y(), d.z());
            switch (d.kind()) {
                case SunAbilities.BEAM -> beam(a, new Vec3(d.x2(), d.y2(), d.z2()), age, d.duration());
                case SunAbilities.FLARE -> flare(a, age / d.duration(), age);
                case SunAbilities.STARFALL -> starfall(a, age);
                case SunAbilities.CROWN -> {
                    Entity e = level.getEntity(d.entityId());
                    if (e instanceof LivingEntity le && le.isAlive()) {
                        boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
                        crown(le, pt, age, d.duration(), self);
                    }
                }
                default -> { }
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    // ------------------------------------------------------------------ сцены

    private static void beam(Vec3 a, Vec3 b, float age, int duration) {
        float fade = Mth.clamp(1.0F - age / duration, 0.0F, 1.0F);
        Vec3 dir = b.subtract(a);
        double len = dir.length();
        if (len < 0.1) return;
        dir = dir.scale(1.0 / len);
        tube(a, b, 0.05F * fade, 0xFFFFFF, fade);
        tube(a, b, 0.13F * fade, LIGHT, fade * 0.7F);
        tube(a, b, 0.28F * fade, ORANGE, fade * 0.3F);
        // кольца бегут по лучу
        Vec3 u = dir.cross(Math.abs(dir.y) < 0.9 ? UP : new Vec3(1, 0, 0)).normalize();
        Vec3 v = dir.cross(u);
        for (double s = (age * 1.7) % 4.0 + 1.0; s < len; s += 4.0) {
            ring(a.add(dir.scale(s)), u, v, 0.3F + age * 0.02F, 0.42F + age * 0.025F, GOLD, fade * 0.8F);
        }
        sphere(b, 0.3F + age * 0.08F, LIGHT, fade * 0.8F);
        rays(b, 10, 0.4F, 1.6F * fade + 0.3F, age * 0.2F, GOLD, fade);
    }

    private static void flare(Vec3 pos, float t, float age) {
        float ease = 1.0F - (1.0F - t) * (1.0F - t);
        float fade = Mth.clamp(1.0F - t, 0.0F, 1.0F);
        float r = (float) SunAbilities.FLARE_RADIUS * ease;
        Vec3 c = pos.add(0, 0.1, 0);
        sphere(c, r, GOLD, fade * 0.22F);
        sphere(c, r * 0.8F, ORANGE, fade * 0.12F);
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 z = new Vec3(0, 0, 1);
        ring(c, x, z, Math.max(0.0F, r - 0.8F), r, LIGHT, fade);
        ring(c.add(0, 0.05, 0), x, z, r * 0.45F, r * 0.55F, GOLD, fade * 0.7F);
        for (int i = 0; i < 16; i++) {                 // столбики пламени на фронте волны
            double ang = Math.PI * 2 * i / 16 + age * 0.06;
            Vec3 p = c.add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
            spike(p, p.add(0, 2.2 * fade, 0), 0.18F, GOLD, fade);
        }
    }

    private static void starfall(Vec3 target, float age) {
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 z = new Vec3(0, 0, 1);
        Vec3 ground = target.add(0, 0.12, 0);
        float fall = SunAbilities.STAR_FALL_TICKS;
        float radius = (float) SunAbilities.STAR_RADIUS;
        if (age < fall) {
            float t = age / fall;
            float grow = Math.min(1.0F, t * 2.0F);
            // метка на земле
            ring(ground, x, z, radius - 0.3F, radius, ORANGE, 0.6F);
            ring(ground, x, z, radius * (1.0F - t), radius * (1.0F - t) + 0.25F, GOLD, 0.8F);
            Vec3 sun = target.add(0, 1.5 + 24.0 * (1.0 - t * t), 0);
            sphere(sun, 1.1F * grow, 0xFFFFFF, 0.9F);
            sphere(sun, 1.8F * grow, GOLD, 0.55F);
            sphere(sun, 2.6F * grow, ORANGE, 0.22F);
            rays(sun, 24, 2.0F * grow, (4.2F + Mth.sin(age * 0.5F)) * grow, age * 0.09F, GOLD, 0.7F);
            ring(sun, x, z, 3.0F * grow, 3.3F * grow, LIGHT, 0.7F);
            tube(sun, sun.add(0, 6.0 * t, 0), 0.9F * grow, ORANGE, 0.3F);
        } else {
            float t = Mth.clamp((age - fall) / 24.0F, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
            float fade = 1.0F - t;
            sphere(target, radius * ease, ORANGE, fade * 0.45F);
            sphere(target, radius * 0.65F * ease, GOLD, fade * 0.55F);
            sphere(target, radius * 0.3F * ease, 0xFFFFFF, fade * 0.8F);
            ring(ground, x, z, radius * 1.4F * ease - 1.0F, radius * 1.4F * ease, LIGHT, fade);
            tube(target, target.add(0, 40, 0), 2.2F * fade, GOLD, fade * 0.45F);
            tube(target, target.add(0, 40, 0), 0.8F * fade, 0xFFFFFF, fade * 0.7F);
            rays(target, 32, radius * ease * 0.6F, radius * ease * 1.5F, age * 0.03F, LIGHT, fade * 0.8F);
        }
    }

    private static void crown(LivingEntity le, float pt, float age, int duration, boolean firstPerson) {
        float alpha = Math.min(1.0F, age / 10.0F) * Mth.clamp((duration - age) / 30.0F, 0.0F, 1.0F);
        Vec3 pos = le.getPosition(pt);
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 z = new Vec3(0, 0, 1);
        // шесть солнечных сфер на орбите
        for (int i = 0; i < 6; i++) {
            double ang = age * 0.12 + Math.PI * 2 * i / 6;
            double h = 0.7 + Math.sin(age * 0.15 + i) * 0.25;
            Vec3 p = pos.add(Math.cos(ang) * 1.7, h, Math.sin(ang) * 1.7);
            sphere(p, 0.09F, 0xFFFFFF, alpha);
            sphere(p, 0.2F, GOLD, alpha * 0.6F);
            Vec3 tail = pos.add(Math.cos(ang - 0.5) * 1.7, h, Math.sin(ang - 0.5) * 1.7);
            spike(p, tail, 0.12F, ORANGE, alpha * 0.8F);
        }
        ring(pos.add(0, 0.08, 0), x, z, 1.55F, 1.72F, ORANGE, alpha * 0.45F);
        if (firstPerson) return;                        // нимб и крылья не должны лезть в камеру
        Vec3 head = pos.add(0, le.getBbHeight() + 0.35, 0);
        ring(head, x, z, 0.34F, 0.44F, LIGHT, alpha);
        ring(head, x, z, 0.44F, 0.58F, GOLD, alpha * 0.4F);
        for (int i = 0; i < 8; i++) {
            double ang = -age * 0.08 + Math.PI * 2 * i / 8;
            Vec3 p = head.add(Math.cos(ang) * 0.4, 0, Math.sin(ang) * 0.4);
            spike(p, p.add(0, 0.28, 0), 0.05F, GOLD, alpha);
        }
        // крылья света за спиной
        float yaw = Mth.lerp(pt, le.yBodyRotO, le.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 back = pos.add(0, le.getBbHeight() * 0.72, 0).subtract(forward.scale(0.3));
        float flap = Mth.sin(age * 0.12F) * 0.12F;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 6; i++) {
                double elev = 0.95 - i * 0.3 + flap;
                double length = 2.2 - i * 0.22;
                Vec3 tip = back.add(right.scale(side * Math.cos(elev) * length))
                        .add(0, Math.sin(elev) * length, 0)
                        .subtract(forward.scale(0.35));
                spike(back, tip, 0.17F, i % 2 == 0 ? GOLD : LIGHT, alpha * 0.75F);
            }
        }
    }

    // ------------------------------------------------------------------ фигуры

    private static void vertex(Vec3 p, int rgb, float alpha) {
        vc.addVertex(mat, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z))
                .setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, Mth.clamp((int) (alpha * 255), 0, 255));
    }

    /** Четырёхугольник, видимый с обеих сторон. */
    private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alpha) {
        vertex(a, rgb, alpha); vertex(b, rgb, alpha); vertex(c, rgb, alpha); vertex(d, rgb, alpha);
        vertex(d, rgb, alpha); vertex(c, rgb, alpha); vertex(b, rgb, alpha); vertex(a, rgb, alpha);
    }

    private static Vec3 onSphere(Vec3 c, float r, double theta, double phi) {
        return c.add(r * Math.sin(theta) * Math.cos(phi), r * Math.cos(theta), r * Math.sin(theta) * Math.sin(phi));
    }

    private static void sphere(Vec3 c, float r, int rgb, float alpha) {
        int lat = 12;
        int lon = 24;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat;
            double t1 = Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double p0 = Math.PI * 2 * j / lon;
                double p1 = Math.PI * 2 * (j + 1) / lon;
                quad(onSphere(c, r, t0, p0), onSphere(c, r, t0, p1), onSphere(c, r, t1, p1), onSphere(c, r, t1, p0),
                        rgb, alpha);
            }
        }
    }

    private static void ring(Vec3 c, Vec3 u, Vec3 v, float inner, float outer, int rgb, float alpha) {
        int n = 48;
        inner = Math.max(0.0F, inner);
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n;
            double a1 = Math.PI * 2 * (k + 1) / n;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            quad(c.add(d0.scale(inner)), c.add(d0.scale(outer)), c.add(d1.scale(outer)), c.add(d1.scale(inner)),
                    rgb, alpha);
        }
    }

    private static void tube(Vec3 a, Vec3 b, float r, int rgb, float alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1.0E-4 || r <= 0.0F) return;
        dir = dir.normalize();
        Vec3 u = dir.cross(Math.abs(dir.y) < 0.9 ? UP : new Vec3(1, 0, 0)).normalize();
        Vec3 v = dir.cross(u);
        int n = 10;
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n;
            double a1 = Math.PI * 2 * (k + 1) / n;
            Vec3 o0 = u.scale(Math.cos(a0) * r).add(v.scale(Math.sin(a0) * r));
            Vec3 o1 = u.scale(Math.cos(a1) * r).add(v.scale(Math.sin(a1) * r));
            quad(a.add(o0), a.add(o1), b.add(o1), b.add(o0), rgb, alpha);
        }
    }

    /** Острый луч: широкий у основания, сходится в точку; две перпендикулярные плоскости. */
    private static void spike(Vec3 base, Vec3 tip, float width, int rgb, float alpha) {
        Vec3 dir = tip.subtract(base);
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = dir.normalize();
        Vec3 u = dir.cross(Math.abs(dir.y) < 0.9 ? UP : new Vec3(1, 0, 0)).normalize().scale(width);
        Vec3 v = dir.cross(u);
        quad(base.add(u), tip, tip, base.subtract(u), rgb, alpha);
        quad(base.add(v), tip, tip, base.subtract(v), rgb, alpha);
    }

    private static void rays(Vec3 c, int count, float from, float to, float spin, int rgb, float alpha) {
        for (int i = 0; i < count; i++) {
            double y = 1.0 - 2.0 * (i + 0.5) / count;            // равномерно по сфере
            double s = Math.sqrt(1.0 - y * y);
            double phi = i * 2.399963 + spin;
            Vec3 d = new Vec3(Math.cos(phi) * s, y, Math.sin(phi) * s);
            spike(c.add(d.scale(from)), c.add(d.scale(to)), Math.max(0.05F, from * 0.12F), rgb, alpha);
        }
    }
}
