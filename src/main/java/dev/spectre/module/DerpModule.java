package dev.spectre.module;

import net.minecraft.client.Minecraft;

import java.util.concurrent.ThreadLocalRandom;

/** Troll: your head looks everywhere. Others see it (so do you). */
public class DerpModule extends Module {
    public DerpModule() {
        super("Derp", "Head looks in random directions (others see it)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        mc.player.setYRot(r.nextFloat() * 360f - 180f);
        mc.player.setXRot(r.nextFloat() * 180f - 90f);
    }
}
