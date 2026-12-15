package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class SpeedModule extends Module {
    public SpeedModule() {
        super("Speed", "Move faster (speed set in config / /spectre speed)");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || Freecam.isEnabled()) return;

        Options o = mc.options;
        double forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double strafe = (o.keyRight.isDown() ? 1 : 0) - (o.keyLeft.isDown() ? 1 : 0);
        if (forward == 0 && strafe == 0) return;

        double yr = Math.toRadians(p.getYRot());
        double dx = -Math.sin(yr) * forward - Math.cos(yr) * strafe;
        double dz = Math.cos(yr) * forward - Math.sin(yr) * strafe;
        Vec3 d = new Vec3(dx, 0, dz).normalize().scale(Config.speed);

        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(d.x, v.y, d.z);
    }
}
