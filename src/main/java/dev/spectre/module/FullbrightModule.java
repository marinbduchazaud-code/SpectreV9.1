package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public class FullbrightModule extends Module {
    public FullbrightModule() {
        super("Fullbright", "See in the dark (client-side night vision)");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        MobEffectInstance cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
        if (cur == null || cur.getDuration() < 400) {
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1_000_000, 0, false, false));
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        if (mc.player == null) return;
        MobEffectInstance cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
        // keep a real night vision potion; ours lasts a million ticks
        if (cur != null && cur.getDuration() > 900_000) mc.player.removeEffect(MobEffects.NIGHT_VISION);
    }
}
