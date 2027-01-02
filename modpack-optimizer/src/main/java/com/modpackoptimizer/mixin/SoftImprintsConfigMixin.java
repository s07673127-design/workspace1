package com.modpackoptimizer.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Settings that are words are turned into constants each time they are read. The mod looks for a method first that most of them do not have,
 * which makes a Java error with its whole list of calls, many times a tick. The last answer is kept until the word changes.
 */
@Mixin(targets = "com.nine.softimprints.config.ConfigValue", remap = false)
abstract class SoftImprintsConfigMixin {
    /** The word and its constant in one piece, because several threads may read. */
    @Unique private volatile Object[] modpackoptimizer$last;

    @Inject(method = "cast(Ljava/lang/Object;)Ljava/lang/Object;", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$known(Object raw, CallbackInfoReturnable<Object> result) {
        Object[] last = modpackoptimizer$last;
        if (last != null && raw instanceof String && last[0].equals(raw)) {
            result.setReturnValue(last[1]);
        }
    }

    @Inject(method = "cast(Ljava/lang/Object;)Ljava/lang/Object;", at = @At("RETURN"), remap = false)
    private void modpackoptimizer$keep(Object raw, CallbackInfoReturnable<Object> result) {
        if (raw instanceof String && result.getReturnValue() instanceof Enum<?> constant) {
            modpackoptimizer$last = new Object[] {raw, constant};
        }
    }
}
