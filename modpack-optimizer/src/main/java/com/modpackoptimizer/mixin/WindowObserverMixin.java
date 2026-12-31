package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PictureAfterFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** See {@link PictureAfterFreeze}. Only ever wakes the picture up; putting it to sleep stays with the events. */
@Mixin(targets = "dynamic_fps.impl.feature.state.WindowObserver", remap = false)
abstract class WindowObserverMixin implements PictureAfterFreeze.Remembered {
    @Shadow(remap = false) private boolean isFocused;
    @Shadow(remap = false) private boolean isIconified;
    @Shadow(remap = false) private boolean isHovered;

    @Override
    public boolean modpackoptimizer$look(boolean focused, boolean iconified, boolean hovered) {
        boolean wrong = focused && !isFocused || !iconified && isIconified || hovered && !isHovered;
        isFocused |= focused;
        isIconified &= iconified;
        isHovered |= hovered;
        return wrong;
    }
}
