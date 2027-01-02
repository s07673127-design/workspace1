package com.modpackoptimizer.fix;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.modpackoptimizer.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Draws the world with fewer pixels and spreads it over the window; hotbar, text and menus keep every pixel. A weak
 * graphics chip spends most of a frame on filling pixels, and at 75 % it fills only 56 % of them. While the world is
 * drawn, the game and the other mods see the small picture and its size wherever they ask for the picture of the window.
 */
public final class WorldScale {
    private static RenderTarget small;
    private static int depth;
    private static boolean on;
    private static int percent = Settings.WORLD_SCALE;

    private WorldScale() {
    }

    public static boolean active() {
        return on;
    }

    public static RenderTarget picture() {
        return small;
    }

    public static int of(int size) {
        return Math.max(1, Mth.ceil(size * percent / 100.0F));
    }

    /** While the graphics chip is behind, see {@link GraphicsLoad}. */
    static void set(Minecraft minecraft, int now) {
        percent = now;
        RenderTarget full = minecraft.getMainRenderTarget();
        // The pictures of glowing outlines follow.
        minecraft.levelRenderer.resize(full.width, full.height);
    }

    public static void begin(Minecraft minecraft) {
        if (depth++ > 0 || percent >= 100 || minecraft.gameRenderer.isPanoramicMode() || minecraft.noRender) {
            return;
        }
        RenderTarget full = minecraft.getMainRenderTarget();
        int width = of(full.width);
        int height = of(full.height);
        if (small == null) {
            small = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            small.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        } else if (small.width != width || small.height != height) {
            small.resize(width, height, Minecraft.ON_OSX);
        }
        if (full.isStencilEnabled() && !small.isStencilEnabled()) {
            small.enableStencil();
        }
        small.clear(Minecraft.ON_OSX);
        on = true;
        small.bindWrite(true);
    }

    public static void end(Minecraft minecraft) {
        if (--depth > 0 || !on) {
            return;
        }
        on = false;
        RenderTarget full = minecraft.getMainRenderTarget();
        // A mod may have left the picture limited to a part of it; a copy obeys that as well.
        boolean limited = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (limited) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, small.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, full.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, small.width, small.height, 0, 0, full.width, full.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        if (limited) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        full.bindWrite(true);
    }
}
