package dev.spectre.module;

import net.minecraft.client.Minecraft;

public class AutoWalkModule extends Module {
    public AutoWalkModule() {
        super("AutoWalk", "Holds the forward key for you");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player != null && mc.screen == null) mc.options.keyUp.setDown(true);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        mc.options.keyUp.setDown(false);
    }
}
