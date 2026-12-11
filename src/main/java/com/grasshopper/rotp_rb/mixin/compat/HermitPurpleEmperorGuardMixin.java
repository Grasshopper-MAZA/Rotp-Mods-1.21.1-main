package com.grasshopper.rotp_rb.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Compatibility guard for the Hermit Purple addon (ripplez_hp).
 * <p>
 * Its {@code GamePlayHandler.onItem} returns a dropped Emperor gun to its owner and, when both
 * of the owner's hands are taken, spawns the main-hand item as a new ItemEntity <b>inside</b>
 * that same EntityJoinLevelEvent handler. If the main-hand item is itself an Emperor gun the
 * new entity re-enters the handler, which spawns another one, and so on until the stack dies -
 * the game crashes on world load as soon as a dropped Emperor gun and a player holding one are
 * in the same chunk.
 * <p>
 * This guard only skips the handler on a re-entrant call, so the outer call still does its job
 * (drop the main-hand item, put the gun in hand) but the inner entity cannot start the loop.
 * The addon is optional: the mixin config is not required, and the injectors tolerate a
 * missing method.
 */
@Mixin(targets = "com.zeml.ripplez_hp.core.util.GamePlayHandler", remap = false)
public class HermitPurpleEmperorGuardMixin {

    @Unique
    private static final ThreadLocal<Boolean> ECHOES$IN_ON_ITEM =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "onItem", at = @At("HEAD"), cancellable = true, require = 0)
    private static void echoes$breakRecursion(EntityJoinLevelEvent event, CallbackInfo ci) {
        if (ECHOES$IN_ON_ITEM.get()) {
            ci.cancel();
        } else {
            ECHOES$IN_ON_ITEM.set(Boolean.TRUE);
        }
    }

    @Inject(method = "onItem", at = @At("RETURN"), require = 0)
    private static void echoes$endRecursion(EntityJoinLevelEvent event, CallbackInfo ci) {
        ECHOES$IN_ON_ITEM.set(Boolean.FALSE);
    }
}
