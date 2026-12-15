package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** While you hold left click, your view is pulled toward the best target inside your FOV cone. */
public class AimAssistModule extends Module {
    private final Setting.Num fov = num("FOV", 90, 5, 180, 5).unit("°");
    private final Setting.Num smooth = num("Smoothness", 70, 0, 100, 1).unit("%");
    private final Setting.Num range = num("Portée", 4.5, 2.0, 8.0, 0.1);
    private final Setting.Mode aimMode = mode("AimBot Mode", 0, "Simple", "Fluide", "Tête");
    private final Setting.Bool players = bool("Prioriser les joueurs", true);
    private final Setting.Bool walls = bool("Aim à travers les blocs", false);
    private final Setting.Bool needClick = bool("Seulement en attaquant", true);

    public AimAssistModule() {
        super("AimAssist", "Smoothly pulls your aim toward targets while attacking");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || Freecam.isEnabled()) return;
        if (needClick.get() && !mc.options.keyAttack.isDown()) return;

        LivingEntity target = Targeting.find(mc, range.get(), fov.get(), walls.get(), players.get());
        if (target == null) return;

        float[] r = aimMode.get() == 2
                ? Targeting.rotationsToPoint(mc, target.getEyePosition())
                : Targeting.rotationsTo(mc, target);

        float s = (float) (smooth.get() / 100.0);                 // 0 = snappy, 1 = very smooth
        float maxStep = Mth.lerp(s, 40f, 1.2f);                   // degrees per tick
        float dyaw = Mth.wrapDegrees(r[0] - mc.player.getYRot());
        float dpitch = r[1] - mc.player.getXRot();

        if (aimMode.get() == 1) {                                  // "Fluide": step proportional to the remaining angle
            float k = 1f - 0.9f * s;
            dyaw *= k;
            dpitch *= k;
        }
        dyaw = Mth.clamp(dyaw, -maxStep, maxStep);
        dpitch = Mth.clamp(dpitch, -maxStep, maxStep);

        mc.player.setYRot(mc.player.getYRot() + dyaw);
        mc.player.setXRot(Mth.clamp(mc.player.getXRot() + dpitch, -90f, 90f));
    }
}
