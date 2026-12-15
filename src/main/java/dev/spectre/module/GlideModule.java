package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class GlideModule extends Module {
    private final Setting.Num fall = num("Fall speed", 0.08, 0.01, 0.4, 0.01);

    public GlideModule() {
        super("Glide", "Fall slowly while in the air");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || p.onGround() || p.isInWater() || p.isInLava() || p.getAbilities().flying) return;
        Vec3 v = p.getDeltaMovement();
        if (v.y < -fall.get()) p.setDeltaMovement(v.x, -fall.get(), v.z);
    }
}
