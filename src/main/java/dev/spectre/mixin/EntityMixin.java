package dev.spectre.mixin;

import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /** Mouse movement rotates the free camera instead of the player. */
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void spectre$look(double yRot, double xRot, CallbackInfo ci) {
        if (Freecam.isEnabled() && (Object) this == Minecraft.getInstance().player) {
            Freecam.look(yRot, xRot);
            ci.cancel();
        } else if (dev.spectre.Freelook.active && (Object) this == Minecraft.getInstance().player) {
            dev.spectre.Freelook.look(yRot, xRot);
            ci.cancel();
        }
    }
}
