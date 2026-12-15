package dev.spectre.module;

import net.minecraft.client.Minecraft;

public class ZoomModule extends Module {
    private int old = -1;

    public ZoomModule() {
        super("Zoom", "Narrow field of view (restores your FOV when off)");
        defaultKey = 67; // GLFW C
    }

    @Override
    protected void onEnable(Minecraft mc) {
        old = mc.options.fov().get();
        mc.options.fov().set(30);
    }

    @Override
    protected void onDisable(Minecraft mc) {
        restore(mc);
    }

    @Override
    public void reset() {
        if (enabled) restore(Minecraft.getInstance());
        enabled = false;
    }

    private void restore(Minecraft mc) {
        if (old > 0) mc.options.fov().set(old);
        old = -1;
    }
}
