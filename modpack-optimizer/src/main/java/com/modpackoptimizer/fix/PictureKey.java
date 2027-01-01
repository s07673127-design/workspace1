package com.modpackoptimizer.fix;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;

/** A key that has the picture of the game made anew. Works with every screen open, because nobody sees which one it is. */
public final class PictureKey {
    public static final KeyMapping KEY = new KeyMapping("key.modpackoptimizer.picture", GLFW.GLFW_KEY_F8, "key.categories.misc");

    private final PictureAfterFreeze window;

    public PictureKey(PictureAfterFreeze window) {
        this.window = window;
    }

    public void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && KEY.isActiveAndMatches(InputConstants.getKey(event.getKey(), event.getScanCode()))) {
            PictureGuard.byHand();
            window.newWindowPicture();
            Minecraft.getInstance().gui.setOverlayMessage(Component.translatable("modpackoptimizer.picture"), false);
        }
    }
}
