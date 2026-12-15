package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

public class AntiAfkModule extends Module {
    private int t;

    public AntiAfkModule() {
        super("AntiAFK", "Jumps, swings and turns now and then so you are not kicked for idling");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        t++;
        if (t % 400 == 0) mc.player.swing(InteractionHand.MAIN_HAND);
        if (t % 600 == 0) mc.options.keyJump.setDown(true);
        else if (t % 600 == 3) mc.options.keyJump.setDown(false);
        if (t % 250 == 0) mc.player.setYRot(mc.player.getYRot() + ((t / 250) % 2 == 0 ? 15f : -15f));
    }

    @Override
    protected void onDisable(Minecraft mc) {
        mc.options.keyJump.setDown(false);
    }
}
