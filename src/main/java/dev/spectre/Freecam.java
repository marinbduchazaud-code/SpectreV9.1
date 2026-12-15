package dev.spectre;

import dev.spectre.module.FreecamModule;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.Optional;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Freecam {
    private static boolean enabled;

    public static double x, y, z, prevX, prevY, prevZ;
    public static float yaw, pitch;
    private static double vx, vy, vz;
    /** Block under the free camera's crosshair (drawn as an outline), or null. */
    public static BlockPos target;
    private static boolean destroying, prevUse;
    private static int useCd;

    private Freecam() {}

    public static boolean isEnabled() {
        return enabled;
    }

    /** Vanilla clicks always act from the (frozen) player view, so they are cancelled; interact() replaces them. */
    public static boolean blocksInteraction() {
        return enabled;
    }

    public static void toggle(Minecraft mc) {
        if (enabled) disable(mc);
        else enable(mc);
    }

    public static void enable(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (!SpectreClient.allowed(mc)) return;

        Vec3 p = mc.player.getEyePosition();
        x = prevX = p.x;
        y = prevY = p.y;
        z = prevZ = p.z;
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();

        vx = vy = vz = 0;
        target = null;
        enabled = true;
        mc.smartCull = false; // lets you see through walls when the camera is inside terrain
        mc.levelRenderer.needsUpdate();
        SpectreClient.status(mc, "Freecam: ON");
    }

    public static void disable(Minecraft mc) {
        if (!enabled) return;
        stopDestroy(mc);
        target = null;
        enabled = false;
        mc.smartCull = true;
        mc.levelRenderer.needsUpdate();
        SpectreClient.status(mc, "Freecam: OFF");
    }

    /** Silent reset, used when leaving a world. */
    public static void reset(Minecraft mc) {
        target = null;
        destroying = false;
        enabled = false;
        mc.smartCull = true;
    }

    /** Called from EntityMixin instead of the vanilla look handling. */
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15F;
        pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90f, 90f);
    }

    public static void tick(Minecraft mc) {
        if (!enabled) return;
        if (mc.player == null || mc.level == null) {
            reset(mc);
            return;
        }

        prevX = x;
        prevY = y;
        prevZ = z;

        Options o = mc.options;
        double forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double strafe = (o.keyRight.isDown() ? 1 : 0) - (o.keyLeft.isDown() ? 1 : 0);
        double vertical = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        if (mc.screen != null) forward = strafe = vertical = 0;

        double yr = Math.toRadians(yaw);
        double dx = -Math.sin(yr) * forward - Math.cos(yr) * strafe;
        double dz = Math.cos(yr) * forward - Math.sin(yr) * strafe;

        Vec3 move = new Vec3(dx, vertical, dz);
        if (move.lengthSqr() > 0) {
            double sprintMul = FreecamModule.I == null ? 2.0 : FreecamModule.I.sprint.get();
            double speed = Config.freecamSpeed * (o.keySprint.isDown() ? sprintMul : 1.0);
            move = move.normalize().scale(speed);
        }
        // optional inertia: 0 = instant stop, 0.9 = long glide
        double k = FreecamModule.I == null ? 0.0 : FreecamModule.I.inertia.get();
        vx = vx * k + move.x * (1 - k);
        vy = vy * k + move.y * (1 - k);
        vz = vz * k + move.z * (1 - k);
        x += vx;
        y += vy;
        z += vz;

        interact(mc);
    }

    private static void stopDestroy(Minecraft mc) {
        if (destroying && mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        destroying = false;
    }

    /**
     * Break / place / hit from the camera. The ray starts at the camera, so what you aim at is what you act on.
     * NOTE: servers check the distance to your real body (about 4.5-6 blocks on vanilla), so targets farther than
     * that from your player are refused by the server even though they look reachable.
     */
    private static void interact(Minecraft mc) {
        FreecamModule m = FreecamModule.I;
        if (m == null || !m.interact.get() || mc.screen != null || mc.gameMode == null || mc.player == null || mc.level == null) {
            stopDestroy(mc);
            target = null;
            prevUse = false;
            return;
        }

        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        Vec3 dir = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
        Vec3 eye = new Vec3(x, y, z);
        double reach = m.reach.get();
        Vec3 end = eye.add(dir.scale(reach));

        BlockHitResult bh = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        double blockDist = bh.getType() == HitResult.Type.BLOCK ? eye.distanceTo(bh.getLocation()) : Double.MAX_VALUE;

        Entity hitEntity = null;
        double entDist = Math.min(blockDist, reach);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !e.isPickable()) continue;
            AABB box = e.getBoundingBox().inflate(e.getPickRadius());
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceTo(hit.get());
                if (d < entDist) {
                    entDist = d;
                    hitEntity = e;
                }
            }
        }

        boolean onBlock = hitEntity == null && bh.getType() == HitResult.Type.BLOCK;
        target = onBlock ? bh.getBlockPos() : null;

        // ---- left click: hit the entity or break the block
        if (mc.options.keyAttack.isDown()) {
            if (hitEntity != null) {
                stopDestroy(mc);
                if (mc.player.getAttackStrengthScale(0.5f) >= 1.0f) {
                    mc.gameMode.attack(mc.player, hitEntity);
                    mc.player.swing(InteractionHand.MAIN_HAND);
                }
            } else if (onBlock) {
                if (m.autoTool.get()) pickTool(mc, bh.getBlockPos());
                Direction face = bh.getDirection();
                mc.gameMode.continueDestroyBlock(bh.getBlockPos(), face);
                mc.player.swing(InteractionHand.MAIN_HAND);
                destroying = true;
            } else {
                stopDestroy(mc);
            }
        } else {
            stopDestroy(mc);
        }

        // ---- right click: use / place on the block (repeats while held, like vanilla)
        boolean use = mc.options.keyUse.isDown();
        if (use && onBlock && (!prevUse || ++useCd >= 5)) {
            useCd = 0;
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, bh);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
        if (!use) useCd = 0;
        prevUse = use;
    }

    private static void pickTool(Minecraft mc, BlockPos pos) {
        var state = mc.level.getBlockState(pos);
        Inventory inv = mc.player.getInventory();
        int best = inv.getSelectedSlot();
        float bestSpeed = inv.getItem(best).getDestroySpeed(state);
        for (int i = 0; i < 9; i++) {
            float sp = inv.getItem(i).getDestroySpeed(state);
            if (sp > bestSpeed) {
                bestSpeed = sp;
                best = i;
            }
        }
        Inv.select(mc, best);
    }
}
