package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class AirJumpModule extends Module {
    private boolean prev;

    public AirJumpModule() {
        super("AirJump", "Jump again in mid-air");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
        if (jump && !prev && !p.onGround() && !p.isInWater() && !p.getAbilities().flying) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.42, v.z);
        }
        prev = jump;
    }
}
