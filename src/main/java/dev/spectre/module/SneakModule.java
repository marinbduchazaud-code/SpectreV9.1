package dev.spectre.module;

import net.minecraft.client.Minecraft;

public class SneakModule extends Module {
    public SneakModule() {
        super("Sneak", "Hold sneak for you");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player != null && mc.screen == null) mc.options.keyShift.setDown(true);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        mc.options.keyShift.setDown(false);
    }
}
