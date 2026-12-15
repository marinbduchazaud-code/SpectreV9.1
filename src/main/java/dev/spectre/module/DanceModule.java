package dev.spectre.module;

import net.minecraft.client.Minecraft;

/** Troll: sneak, hop and turn in a loop. */
public class DanceModule extends Module {
    private int t;

    public DanceModule() {
        super("Dance", "Sneaks, hops and turns in a loop (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        t++;
        mc.options.keyShift.setDown((t % 20) < 10);
        mc.options.keyJump.setDown(t % 40 == 0);
        mc.player.setYRot(mc.player.getYRot() + 12f);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        mc.options.keyShift.setDown(false);
        mc.options.keyJump.setDown(false);
    }
}
