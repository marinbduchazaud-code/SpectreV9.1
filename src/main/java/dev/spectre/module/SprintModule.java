package dev.spectre.module;

import net.minecraft.client.Minecraft;

public class SprintModule extends Module {
    public SprintModule() {
        super("AutoSprint", "Always sprint while moving forward");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        if (mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown()
                && !mc.player.horizontalCollision && !mc.player.isUsingItem()) {
            mc.player.setSprinting(true);
        }
    }
}
