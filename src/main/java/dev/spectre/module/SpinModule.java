package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;

/** Troll module: your character spins; other players see it. */
public class SpinModule extends Module {
    public SpinModule() {
        super("Spin", "Spin your character around (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        mc.player.setYRot(mc.player.getYRot() + Config.spinSpeed);
    }
}
