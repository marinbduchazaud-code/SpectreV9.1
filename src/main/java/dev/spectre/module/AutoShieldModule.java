package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;

/** Holds your shield up while an enemy player is close. */
public class AutoShieldModule extends Module {
    private final Setting.Num range = num("Portée", 4.5, 2.0, 8.0, 0.5);
    private boolean held;

    public AutoShieldModule() {
        super("AutoShield", "Raises the shield when an enemy is near");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        boolean shield = mc.player.getOffhandItem().is(Items.SHIELD) || mc.player.getMainHandItem().is(Items.SHIELD);
        boolean near = shield && Targeting.find(mc, range.get(), 180, true, false, 0, false) != null;
        if (near) {
            mc.options.keyUse.setDown(true);
            held = true;
        } else if (held) {
            mc.options.keyUse.setDown(false);
            held = false;
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        if (held) mc.options.keyUse.setDown(false);
        held = false;
    }
}
