package dev.spectre.mixin;

import dev.spectre.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow private boolean detached;

    @Inject(method = "setup", at = @At("TAIL"))
    private void spectre$freecam(CallbackInfo ci) {
        if (!Freecam.isEnabled()) {
            // freelook: only the view direction changes, the camera stays on your player
            if (dev.spectre.Freelook.active) setRotation(dev.spectre.Freelook.yaw, dev.spectre.Freelook.pitch);
            return;
        }

        float pt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        setPosition(Mth.lerp(pt, Freecam.prevX, Freecam.x),
                    Mth.lerp(pt, Freecam.prevY, Freecam.y),
                    Mth.lerp(pt, Freecam.prevZ, Freecam.z));
        setRotation(Freecam.yaw, Freecam.pitch);
        this.detached = true; // draws your own body, hides the first-person hand
    }
}
