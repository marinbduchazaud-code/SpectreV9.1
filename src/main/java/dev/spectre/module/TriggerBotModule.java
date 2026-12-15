package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.EntityHitResult;

/** Hits automatically when your crosshair is on a valid target and the attack cooldown is full. */
public class TriggerBotModule extends Module {
    private final Setting.Bool playersOnly = bool("Joueurs seulement", false);
    private final Setting.Bool weaponOnly = bool("Seulement avec une arme", true);
    private final Setting.Bool crits = bool("Coups critiques seulement", false);

    public TriggerBotModule() {
        super("TriggerBot", "Attacks what your crosshair is on, at full cooldown");
    }

    private static boolean isWeapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(Items.MACE) || s.is(Items.TRIDENT);
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !Targeting.valid(mc, hit.getEntity(), !playersOnly.get())) return;
        if (weaponOnly.get() && !isWeapon(dev.spectre.Inv.held(mc))) return;
        if (mc.player.getAttackStrengthScale(0.5f) < 1.0f) return;
        if (crits.get() && (mc.player.onGround() || mc.player.fallDistance <= 0.0)) return;
        mc.gameMode.attack(mc.player, hit.getEntity());
        mc.player.swing(InteractionHand.MAIN_HAND);
    }
}
