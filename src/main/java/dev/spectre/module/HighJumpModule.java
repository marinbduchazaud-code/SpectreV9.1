package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class HighJumpModule extends Module {
    private boolean prev;

    public HighJumpModule() {
        super("HighJump", "Jump much higher (jumpBoost in config)");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
        if (jump && !prev && p.onGround()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Config.jumpBoost, v.z);
        }
        prev = jump;
    }
}
