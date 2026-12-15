package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public class SpiderModule extends Module {
    public SpiderModule() {
        super("Spider", "Climb walls while pushing into them");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        if (mc.player.horizontalCollision && mc.options.keyUp.isDown()) {
            Vec3 v = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(v.x, 0.2, v.z);
        }
    }
}
