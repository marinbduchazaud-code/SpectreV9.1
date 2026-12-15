package dev.spectre.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;

import java.util.Random;

/** While you hold a mouse button, clicks repeat at the configured CPS. You still aim and hold the button yourself. */
public class AutoClickerModule extends Module {
    private final Setting.Num variation = num("Variation (CPS)", 2, 0, 6, 1);
    private final Setting.Bool right = bool("Clic droit aussi", false);
    private final Random rnd = new Random();
    private int counter, rightCounter;
    private int nextInterval = 2;

    public AutoClickerModule() {
        super("AutoClicker", "Repeats clicks while held");
        settings.add(0, new Setting.Num("CPS", 1, 20, 1, () -> Config.cps, v -> Config.cps = (int) v, 8));
    }

    private int pickInterval() {
        double cps = Config.cps + (variation.get() > 0 ? (rnd.nextDouble() * 2 - 1) * variation.get() : 0);
        return Math.max(1, (int) Math.round(20.0 / Math.max(1.0, cps)));
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;

        if (right.get() && mc.options.keyUse.isDown()) {
            if (++rightCounter >= nextInterval) {
                rightCounter = 0;
                KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_RIGHT));
            }
        } else {
            rightCounter = 0;
        }

        if (!mc.options.keyAttack.isDown()) {
            counter = 0;
            return;
        }
        if (++counter < nextInterval) return;
        counter = 0;
        nextInterval = pickInterval();

        if (mc.hitResult instanceof EntityHitResult hit && mc.gameMode != null) {
            // Direct attack: vanilla blocks repeated clicks for 10 ticks after swinging at air
            mc.gameMode.attack(mc.player, hit.getEntity());
            mc.player.swing(InteractionHand.MAIN_HAND);
        } else {
            KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_LEFT));
        }
    }
}
