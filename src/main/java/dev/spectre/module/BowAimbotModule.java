package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** While you draw a bow or crossbow: aims with arrow gravity and target movement taken into account. */
public class BowAimbotModule extends Module {
    private final Setting.Num range = num("Portée", 60, 10, 120, 5);
    private final Setting.Bool playersOnly = bool("Joueurs seulement", true);
    private final Setting.Bool predict = bool("Anticiper le déplacement", true);

    public BowAimbotModule() {
        super("BowAimbot", "Aims bows and crossbows with drop and lead");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || Freecam.isEnabled() || !p.isUsingItem()) return;
        ItemStack s = p.getUseItem();
        float v;
        if (s.is(Items.BOW)) {
            float f = p.getTicksUsingItem() / 20f;
            f = Math.min(1f, (f * f + f * 2f) / 3f);
            if (f < 0.1f) return;
            v = f * 3f;
        } else if (s.is(Items.CROSSBOW)) {
            v = 3.15f;
        } else {
            return;
        }

        LivingEntity t = Targeting.find(mc, range.get(), 120, false, false, 2, !playersOnly.get());
        if (t == null) return;

        Vec3 eye = p.getEyePosition();
        Vec3 aim = t.getBoundingBox().getCenter();
        if (predict.get()) {
            Vec3 vel = new Vec3(t.getX() - t.xo, t.getY() - t.yo, t.getZ() - t.zo);
            Vec3 base = aim;
            for (int i = 0; i < 3; i++) aim = base.add(vel.scale(aim.distanceTo(eye) / v));
        }

        float yaw = (float) (Math.toDegrees(Math.atan2(aim.z - eye.z, aim.x - eye.x)) - 90.0);
        double bestErr = Double.MAX_VALUE;
        float bestPitch = p.getXRot();
        for (float pitch = -89f; pitch <= 89f; pitch += 0.5f) {
            double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
            Vec3 vel = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)).scale(v);
            Vec3 pos = eye;
            double err = Double.MAX_VALUE;
            for (int tick = 0; tick < 70; tick++) {
                pos = pos.add(vel);
                err = Math.min(err, pos.distanceToSqr(aim));
                vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.05, vel.z * 0.99);
            }
            if (err < bestErr) {
                bestErr = err;
                bestPitch = pitch;
            }
        }
        p.setYRot(yaw);
        p.setXRot(Mth.clamp(bestPitch, -90f, 90f));
    }
}
