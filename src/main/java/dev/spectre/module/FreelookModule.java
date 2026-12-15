package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Freelook;
import dev.spectre.KeyBinds;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;

/** Freelook: turn the camera without turning your player (movement and attacks keep the old direction). */
public class FreelookModule extends Module {
    private final Setting.Mode activation = mode("Activation", 0, "Maintenir la touche", "Basculer");

    public FreelookModule() {
        super("Freelook", "Look around without turning your player");
        defaultKey = 342; // GLFW left alt
    }

    @Override public boolean isEnabled() { return Freelook.active; }

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        if (on && Freecam.isEnabled()) return;
        Freelook.set(mc, on);
    }

    @Override
    public void onTick(Minecraft mc) {
        // hold mode: stop as soon as the key is released
        if (activation.get() == 0 && !KeyBinds.isDown(KeyBinds.window(), key())) Freelook.set(mc, false);
    }

    @Override public void reset() { Freelook.active = false; }
}
