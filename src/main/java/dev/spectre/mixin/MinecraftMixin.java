package dev.spectre.mixin;

import dev.spectre.Freecam;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    // Optional safety: no hitting/placing/breaking from the real player while in freecam.
    // require = 0 so a renamed method only disables this feature instead of crashing the game.
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void spectre$attack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.blocksInteraction()) cir.setReturnValue(false);
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void spectre$use(CallbackInfo ci) {
        if (Freecam.blocksInteraction()) ci.cancel();
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void spectre$breaking(boolean leftClick, CallbackInfo ci) {
        if (Freecam.blocksInteraction()) ci.cancel();
    }
}
