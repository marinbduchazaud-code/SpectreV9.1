package dev.spectre.module;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class FastPlaceModule extends Module {
    public FastPlaceModule() {
        super("FastPlace", "Place blocks every tick while holding right click");
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || mc.player.isUsingItem()) return;
        if (mc.options.keyUse.isDown()) {
            KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_RIGHT));
        }
    }
}
