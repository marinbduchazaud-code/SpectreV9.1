package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Tiny movement helpers for the bot: face something, hold forward, jump over obstacles. */
final class BotNav {
    private BotNav() {}

    static void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keySprint.setDown(false);
    }

    static void lookAtPoint(Minecraft mc, Vec3 target) {
        float[] r = Targeting.rotationsToPoint(mc, target);
        mc.player.setYRot(r[0]);
        mc.player.setXRot(r[1]);
    }

    /** Face (x, z) and walk toward it, jumping when something blocks the way. */
    static void walk(Minecraft mc, double x, double z) {
        LocalPlayer p = mc.player;
        double dx = x - p.getX(), dz = z - p.getZ();
        p.setYRot((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        p.setXRot(10f);
        mc.options.keyUp.setDown(true);
        mc.options.keyJump.setDown(p.horizontalCollision && p.onGround());
    }
}
