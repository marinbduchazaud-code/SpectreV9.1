package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec3;

public class FlyModule extends Module {
    private final Setting.Bool antiKick = bool("Anti-kick (serveurs vanilla)", true);
    private int ticks;

    public FlyModule() {
        super("Fly", "Creative-style flight (servers may kick you)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        Abilities a = mc.player.getAbilities();
        a.mayfly = true;
        a.flying = true;
        a.setFlyingSpeed(Config.flySpeed);

        // Vanilla servers kick players that hover for ~4 s ("Flying is not enabled on this server").
        // A tiny drop every second resets that timer.
        if (antiKick.get() && !mc.player.onGround() && !mc.player.isCreative() && ++ticks >= 20) {
            ticks = 0;
            Vec3 v = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(v.x, -0.06, v.z);
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        ticks = 0;
        if (mc.player == null) return;
        Abilities a = mc.player.getAbilities();
        a.setFlyingSpeed(0.05f);
        if (!mc.player.isCreative() && !mc.player.isSpectator()) {
            a.mayfly = false;
            a.flying = false;
        }
    }
}
