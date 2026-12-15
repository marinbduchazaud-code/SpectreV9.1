package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;

/** Reels in when the bobber dips, then casts again. */
public class AutoFishModule extends Module {
    private int recast, cd;

    public AutoFishModule() {
        super("AutoFish", "Automatic fishing");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null) return;
        InteractionHand hand = p.getMainHandItem().is(Items.FISHING_ROD) ? InteractionHand.MAIN_HAND
                : p.getOffhandItem().is(Items.FISHING_ROD) ? InteractionHand.OFF_HAND : null;
        if (hand == null) return;

        if (recast > 0) {
            if (--recast == 0) {
                mc.gameMode.useItem(p, hand); // cast again
                cd = 30;
            }
            return;
        }
        if (cd > 0) {
            cd--;
            return;
        }
        FishingHook hook = p.fishing;
        if (hook != null && hook.tickCount > 30 && hook.isInWater() && hook.getDeltaMovement().y < -0.04) {
            mc.gameMode.useItem(p, hand);   // reel in
            p.swing(hand);
            recast = 15;
        }
    }
}
