package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

public class SwingSpamModule extends Module {
    private int t;

    public SwingSpamModule() {
        super("SwingSpam", "Your arm swings non-stop (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        if (++t % 2 == 0) mc.player.swing(InteractionHand.MAIN_HAND);
    }
}
