package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Freecam;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Looks at and hits the best target in range once the attack cooldown is full. */
public class KillAuraModule extends Module {
    private final Setting.Num fov;
    private final Setting.Mode priority = mode("Priorité", 0, "Distance", "Vie la plus basse", "Angle");
    private final Setting.Mode targets = mode("Cibles", 1, "Joueurs", "Joueurs + monstres");
    private final Setting.Mode aim = mode("Visée", 2, "Centre", "Tête", "Point le plus proche");
    private final Setting.Num predict = num("Prédiction (ticks)", 1.0, 0.0, 4.0, 0.5);
    private final Setting.Num smooth = num("Fluidité", 0, 0, 100, 5).unit("%");
    private final Setting.Bool crits = bool("Coups critiques seulement", false);
    private final Setting.Bool walls = bool("À travers les blocs", false);

    public KillAuraModule() {
        super("KillAura", "Auto-attacks the best player/hostile mob in range (friends skipped)");
        settings.add(0, new Setting.Num("Range", 1, 6, 0.1, () -> Config.auraRange, v -> Config.auraRange = v, 3.5));
        fov = num("FOV", 180, 30, 180, 5).unit("°");
        settings.add(1, settings.remove(settings.size() - 1)); // keep FOV right under the range
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (!mc.player.isAlive()) return;

        LivingEntity target = Targeting.find(mc, Config.auraRange, fov.get(), walls.get(), false,
                priority.get(), targets.get() == 1);
        if (target == null) return;

        Vec3 point = Targeting.aimPoint(mc, target, aim.get(), predict.get());
        double left = Targeting.turn(mc, Targeting.rotationsToPoint(mc, point), smooth.get());

        if (smooth.get() > 0 && left > 12) return;                       // wait until the aim is on target
        if (mc.player.getAttackStrengthScale(0.5f) < 1.0f) return;
        if (crits.get() && (mc.player.onGround() || mc.player.fallDistance <= 0.0)) return;
        if (Targeting.boxDist(mc, target) > Config.auraRange) return;

        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }
}
