package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared target selection and aiming helpers for the combat modules. Friends are never targeted. */
final class Targeting {
    private Targeting() {}

    static boolean valid(Minecraft mc, Entity e) {
        return valid(mc, e, true);
    }

    /** mobs = also accept hostile mobs (otherwise players only). */
    static boolean valid(Minecraft mc, Entity e, boolean mobs) {
        if (mc.player == null || e == mc.player || !(e instanceof LivingEntity le) || !le.isAlive()) return false;
        if (e instanceof ArmorStand || e.isSpectator()) return false;
        if (e instanceof Player) {
            if (AntiBotModule.active() && mc.getConnection() != null
                    && mc.getConnection().getPlayerInfo(e.getUUID()) == null) return false;
            return !Config.friends.contains(e.getName().getString().toLowerCase());
        }
        return mobs && e instanceof Enemy;
    }

    /** Distance from your eyes to the target's hitbox (this is what the reach check uses). */
    static double boxDist(Minecraft mc, Entity e) {
        return Math.sqrt(e.getBoundingBox().distanceToSqr(mc.player.getEyePosition()));
    }

    /**
     * Point to aim at. mode: 0 = center, 1 = head, 2 = closest point of the hitbox (most reliable at the edge of
     * your reach). predictTicks moves the target along its current velocity.
     */
    static Vec3 aimPoint(Minecraft mc, Entity e, int mode, double predictTicks) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 vel = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
        AABB box = e.getBoundingBox().move(vel.scale(predictTicks));
        Vec3 c = box.getCenter();
        if (mode == 1) return new Vec3(c.x, box.minY + e.getEyeHeight() * 0.95, c.z);
        if (mode == 2) {
            Vec3 p = new Vec3(Mth.clamp(eye.x, box.minX + 0.05, box.maxX - 0.05),
                    Mth.clamp(eye.y, box.minY + 0.05, box.maxY - 0.05),
                    Mth.clamp(eye.z, box.minZ + 0.05, box.maxZ - 0.05));
            return p.distanceToSqr(eye) < 0.01 ? c : p;
        }
        return c;
    }

    /** {yaw, pitch} needed to look at the center of the entity. */
    static float[] rotationsTo(Minecraft mc, Entity e) {
        return rotationsToPoint(mc, e.getBoundingBox().getCenter());
    }

    /** {yaw, pitch} needed to look at an arbitrary point. */
    static float[] rotationsToPoint(Minecraft mc, Vec3 t) {
        Vec3 eye = mc.player.getEyePosition();
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new float[]{yaw, pitch};
    }

    /** Angle between where you look and the given rotation, in degrees. */
    static double angleTo(Minecraft mc, float[] r) {
        return Math.hypot(Mth.wrapDegrees(r[0] - mc.player.getYRot()), r[1] - mc.player.getXRot());
    }

    /**
     * Turns the player toward {yaw, pitch}. smoothPct 0 = instant, 100 = very slow. Returns the angle still left
     * to turn after this step (0 when locked on).
     */
    static double turn(Minecraft mc, float[] r, double smoothPct) {
        LocalPlayer p = mc.player;
        float dyaw = Mth.wrapDegrees(r[0] - p.getYRot());
        float dpitch = r[1] - p.getXRot();
        if (smoothPct > 0) {
            float k = (float) (1.0 - smoothPct / 100.0 * 0.85);          // fraction of the remaining angle per tick
            float maxStep = (float) Mth.lerp(smoothPct / 100.0, 90.0, 4.0);
            dyaw = Mth.clamp(dyaw * k, -maxStep, maxStep);
            dpitch = Mth.clamp(dpitch * k, -maxStep, maxStep);
        }
        p.setYRot(p.getYRot() + dyaw);
        p.setXRot(Mth.clamp(p.getXRot() + dpitch, -90f, 90f));
        return angleTo(mc, r);
    }

    static LivingEntity find(Minecraft mc, double range, double fov) {
        return find(mc, range, fov, false, false, 0, true);
    }

    static LivingEntity find(Minecraft mc, double range, double fov, boolean throughWalls, boolean preferPlayers) {
        return find(mc, range, fov, throughWalls, preferPlayers, 0, true);
    }

    /**
     * Best target. priority: 0 = nearest, 1 = lowest health, 2 = closest to your crosshair.
     * fov is the half-angle of the cone (180 = everything).
     */
    static LivingEntity find(Minecraft mc, double range, double fov, boolean throughWalls, boolean preferPlayers,
                             int priority, boolean mobs) {
        if (mc.level == null || mc.player == null) return null;
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!valid(mc, e, mobs)) continue;
            double d = boxDist(mc, e);
            if (d > range) continue;

            double angle = 0;
            if (fov < 180 || priority == 2) {
                angle = angleTo(mc, rotationsTo(mc, e));
                if (angle > fov) continue;
            }
            LivingEntity le = (LivingEntity) e;
            double score = switch (priority) {
                case 1 -> le.getHealth() + le.getAbsorptionAmount() + d * 0.01;
                case 2 -> angle;
                default -> d;
            };
            if (preferPlayers && e instanceof Player) score -= 1.0E6;
            if (score >= bestScore) continue;
            if (!throughWalls && !mc.player.hasLineOfSight(e)) continue;
            best = le;
            bestScore = score;
        }
        return best;
    }
}
