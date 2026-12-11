package com.grasshopper.rotp_rb.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.LivingEntity;

/**
 * Tusk (Steel Ball Run addon) only lets an entity change Acts while it has the Spin power,
 * which a mob never has - so the Act data resets it to Act 0 every tick and a Tusk mob is stuck
 * on one form. Treat any non-player entity as allowed; the AI drives the actual Act choice.
 * <p>
 * The addon is optional, hence the string target, {@code require = 0} and the non-required
 * compat config.
 */
@Mixin(targets = "com.bocrc.ripples_balls.powersystem.standpower.type.TuskPowerType", remap = false)
public class TuskMobActMixin {

    @Inject(method = "canChangeAct", at = @At("HEAD"), cancellable = true, require = 0)
    private void echoes$allowMobActChange(LivingEntity user, CallbackInfoReturnable<Boolean> cir) {
        if (user != null && !(user instanceof net.minecraft.world.entity.player.Player)) {
            cir.setReturnValue(true);
        }
    }
}
