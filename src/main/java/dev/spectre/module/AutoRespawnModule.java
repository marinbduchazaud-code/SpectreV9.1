package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;

public class AutoRespawnModule extends Module {
    public AutoRespawnModule() {
        super("AutoRespawn", "Respawns instantly when you die");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player != null && mc.screen instanceof DeathScreen) {
            mc.player.respawn();
        }
    }
}
