package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class JesusModule extends Module {
    public JesusModule() {
        super("Jesus", "Walk on water and lava (hold Shift to sink)");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        if ((p.isInWater() || p.isInLava()) && !p.isShiftKeyDown()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Math.max(v.y, 0.12), v.z);
        }
    }
}
