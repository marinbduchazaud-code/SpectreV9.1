package dev.spectre.module;

import net.minecraft.client.Minecraft;

/** Troll module: rapid sneak toggling that other players can see. */
public class TwerkModule extends Module {
    private int tick;

    public TwerkModule() {
        super("Twerk", "Spam sneak (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        tick++;
        mc.options.keyShift.setDown((tick / 2) % 2 == 0);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        mc.options.keyShift.setDown(false);
    }
}
