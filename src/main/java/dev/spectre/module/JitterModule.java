package dev.spectre.module;

import net.minecraft.client.Minecraft;

public class JitterModule extends Module {
    private int t;

    public JitterModule() {
        super("Jitter", "Your character shakes left and right (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        mc.player.setYRot(mc.player.getYRot() + ((t++ % 2 == 0) ? 30f : -30f));
    }
}
