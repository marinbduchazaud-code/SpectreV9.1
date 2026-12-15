package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Inv;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Mace smash: while you fall onto a target, switches to the mace, looks at the target and hits it at full cooldown.
 * Optional wind charge: launches you into the air next to a target so you can drop on it.
 */
public class AutoMaceModule extends Module {
    private final Setting.Num minFall = num("Chute minimale", 1.5, 0.5, 20, 0.5);
    private final Setting.Num range = num("Portée", 4.0, 2.0, 6.0, 0.1);
    private final Setting.Bool swap = bool("Prendre la masse", true);
    private final Setting.Bool swapBack = bool("Revenir au slot précédent", true);
    private final Setting.Bool aim = bool("Viser la cible", true);
    private final Setting.Mode aimPoint = mode("Point visé", 2, "Centre", "Tête", "Point le plus proche");
    private final Setting.Num predict = num("Prédiction (ticks)", 2.0, 0.0, 5.0, 0.5);
    private final Setting.Num smooth = num("Fluidité de la visée", 0, 0, 100, 5).unit("%");
    private final Setting.Mode priority = mode("Priorité", 0, "Distance", "Vie la plus basse", "Angle");
    private final Setting.Bool playersOnly = bool("Joueurs seulement", false);
    private final Setting.Bool wind = bool("Wind charge (propulsion)", false);
    private final Setting.Num windRange = num("Portée du wind charge", 7.0, 3.0, 12.0, 0.5);

    private int prevSlot = -1;
    private int windCd;
    private boolean attacked;

    public AutoMaceModule() {
        super("AutoMace", "Smashes targets with the mace while you fall");
        windRange.when(wind::get);
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (windCd > 0) windCd--;

        if (attacked) {
            attacked = false;
            if (swapBack.get()) restore(mc);
        }

        if (p.onGround() || p.isInWater() || p.getAbilities().flying) {
            restore(mc);
            if (wind.get() && windCd == 0 && p.onGround()) tryWind(mc);
            return;
        }

        if (p.fallDistance < minFall.get()) return;
        LivingEntity target = Targeting.find(mc, range.get(), 180, false, false, priority.get(), !playersOnly.get());
        if (target == null) return;

        int mace = Inv.find(mc, s -> s.is(Items.MACE));
        if (mace < 0) return;
        if (p.getInventory().getSelectedSlot() != mace) {
            if (!swap.get()) return;
            if (prevSlot < 0) prevSlot = p.getInventory().getSelectedSlot();
            Inv.select(mc, mace);
        }

        // aim at where the target WILL be (we fall fast, it keeps moving), on the closest part of its hitbox
        double left = 0;
        if (aim.get()) {
            Vec3 point = Targeting.aimPoint(mc, target, aimPoint.get(), predict.get());
            left = Targeting.turn(mc, Targeting.rotationsToPoint(mc, point), smooth.get());
        }
        if (smooth.get() > 0 && left > 15) return;
        if (Targeting.boxDist(mc, target) > range.get()) return;
        if (p.getAttackStrengthScale(0.5f) >= 1.0f) {
            mc.gameMode.attack(p, target);
            p.swing(InteractionHand.MAIN_HAND);
            attacked = true;
        }
    }

    private void tryWind(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (Targeting.find(mc, windRange.get(), 180, false, false, priority.get(), !playersOnly.get()) == null) return;
        int slot = Inv.find(mc, s -> s.is(Items.WIND_CHARGE));
        if (slot < 0) return;
        if (prevSlot < 0) prevSlot = p.getInventory().getSelectedSlot();
        Inv.select(mc, slot);
        p.setXRot(90f); // throw it at your feet
        mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        windCd = 25;
    }

    private void restore(Minecraft mc) {
        if (prevSlot >= 0) {
            Inv.select(mc, prevSlot);
            prevSlot = -1;
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        restore(mc);
    }
}
