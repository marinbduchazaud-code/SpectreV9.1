package dev.spectre;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Look around freely while your body keeps facing (and walking) the same way. */
public final class Freelook {
    public static boolean active;
    public static float yaw, pitch;

    private Freelook() {}

    public static void set(Minecraft mc, boolean on) {
        if (on) {
            if (mc.player == null) return;
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
        }
        active = on;
    }

    /** Called from EntityMixin instead of the vanilla mouse look. */
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15F;
        pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90f, 90f);
    }
}
