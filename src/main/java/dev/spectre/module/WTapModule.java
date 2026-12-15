package dev.spectre.module;

import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;

/** Resets your sprint on every hit so each hit knocks the target back as far as possible. */
public class WTapModule extends Module {
    public WTapModule() {
        super("WTap", "Resets sprint on hit for more knockback");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!mc.options.keyAttack.isDown() || !(mc.hitResult instanceof EntityHitResult)) return;
        if (mc.player.isSprinting() && mc.player.getAttackStrengthScale(0.5f) >= 0.9f) {
            mc.player.setSprinting(false); // vanilla turns it back on next tick while forward is held
        }
    }
}
