package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Reduces the knockback you take: right after a hit, your push is scaled down. */
public class VelocityModule extends Module {
    private final Setting.Num horizontal = num("Recul horizontal", 40, 0, 100, 5).unit("%");
    private final Setting.Num vertical = num("Recul vertical", 100, 0, 100, 5).unit("%");
    private int lastHurt;

    public VelocityModule() {
        super("Velocity", "Reduces the knockback you receive");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        // hurtTime jumps to its maximum on the tick the hit lands
        if (p.hurtTime > 0 && p.hurtTime > lastHurt) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * horizontal.get() / 100.0, v.y * vertical.get() / 100.0, v.z * horizontal.get() / 100.0);
        }
        lastHurt = p.hurtTime;
    }
}
