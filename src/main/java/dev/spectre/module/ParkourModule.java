package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Jumps for you right before you would walk off a ledge. */
public class ParkourModule extends Module {
    public ParkourModule() {
        super("Parkour", "Auto-jump at the edge of a block");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.screen != null) return;
        if (!p.onGround() || p.isShiftKeyDown() || !mc.options.keyUp.isDown()) return;

        double yr = Math.toRadians(p.getYRot());
        double ax = p.getX() - Math.sin(yr) * 0.7;
        double az = p.getZ() + Math.cos(yr) * 0.7;
        BlockPos below = BlockPos.containing(ax, p.getY() - 0.5, az);
        if (mc.level.getBlockState(below).isAir() && mc.level.getBlockState(below.below()).isAir()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.42, v.z);
        }
    }
}
