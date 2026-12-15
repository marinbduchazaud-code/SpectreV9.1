package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public class LongJumpModule extends Module {
    private final Setting.Num boost = num("Boost", 0.9, 0.2, 3.0, 0.05);
    private boolean prev;

    public LongJumpModule() {
        super("LongJump", "Jump much farther forward");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
        if (jump && !prev && p.onGround() && mc.options.keyUp.isDown()) {
            double yr = Math.toRadians(p.getYRot());
            p.setDeltaMovement(-Math.sin(yr) * boost.get(), 0.42, Math.cos(yr) * boost.get());
        }
        prev = jump;
    }
}
