package com.modpackoptimizer.fix;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.modpackoptimizer.ModpackOptimizer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL45;
import org.lwjgl.system.MemoryStack;

/**
 * The picture could stand still for good while the game went on with sound and controls. Minecraft draws every frame on top
 * of the last one, so this is what one forgotten switch of the graphics driver looks like: an area to draw in that lies
 * outside the window, or colours that may not be written. Minecraft remembers such switches itself and leaves out what it
 * takes for done, so it never repairs one that a mod moved behind its back. Here they are set right in every frame, and once
 * a second the guard makes sure that the frame was drawn and did reach the window.
 *
 * <p>The worst case cannot be repaired from inside: Windows restarts a graphics driver that has not answered for some
 * seconds, and everything a game had in it is gone. OpenGL then takes every further command and does nothing, without an
 * error. The guard tells this from the other cases, writes it down and says so in a window of its own.
 */
public final class PictureGuard {
    private static final long LOOK_MILLIS = 1000L;
    /** A colour nobody paints the corners and the middle of the screen with. */
    private static final int[] MARK = {253, 3, 251};
    private static final float[][] SPOTS = {{.5F, .5F}, {.13F, .71F}, {.87F, .29F}};

    private static final int[] PACKING = {GL11.GL_PACK_ROW_LENGTH, GL11.GL_PACK_SKIP_ROWS, GL11.GL_PACK_SKIP_PIXELS, GL11.GL_PACK_SWAP_BYTES, GL11.GL_PACK_LSB_FIRST};

    private static long nextLook;
    private static boolean look;
    private static boolean deaf;
    private static int deafFrames;
    private static int emptyFrames;
    private static int lostFrames;
    private static int repairs;
    private static int told;

    private PictureGuard() {}

    /** The frame is about to be drawn into the picture of the game. */
    public static void beforeFrame() {
        setRight("before the frame");
        long now = Util.getMillis();
        // Dynamic FPS leaves pictures out on purpose while the window is not in front.
        look = now >= nextLook && PictureAfterFreeze.inFront();
        if (look) {
            nextLook = now + LOOK_MILLIS;
            RenderTarget picture = Minecraft.getInstance().getMainRenderTarget();
            mark(picture.frameBufferId, true);
            deaf = !marked(picture.frameBufferId, picture.viewWidth, picture.viewHeight);
        }
    }

    /** The frame is done and about to be copied into the window. */
    public static void beforeWindow() {
        setRight("after the frame");
        Minecraft game = Minecraft.getInstance();
        RenderTarget picture = game.getMainRenderTarget();
        if (look) {
            boolean empty = !deaf && !DynamicFpsSaves.onPurpose() && marked(picture.frameBufferId, picture.viewWidth, picture.viewHeight);
            emptyFrames = empty ? emptyFrames + 1 : 0;
        }
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (GL11.glGetInteger(GL11.GL_DRAW_BUFFER) == GL11.GL_NONE) {
            GL11.glDrawBuffer(GL11.GL_BACK);
            tell("the window had no buffer to draw into");
        }
        if (look) {
            mark(0, false);
            deaf &= !marked(0, game.getWindow().getWidth(), game.getWindow().getHeight());
        }
    }

    public static void afterWindow() {
        if (!look) {
            return;
        }
        look = false;
        Minecraft game = Minecraft.getInstance();
        RenderTarget picture = game.getMainRenderTarget();
        int width = game.getWindow().getWidth();
        int height = game.getWindow().getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        // Not even a plain clear arrives, neither in the picture nor in the window.
        deafFrames = deaf ? deafFrames + 1 : 0;
        if (deaf) {
            if (deafFrames == 3) {
                if (ownPicture()) {
                    // The driver does draw, so it is only the pictures of the game: no reason to close it.
                    deafFrames = 0;
                    repair("the driver draws, but not for the game", true);
                } else {
                    DriverGone.tell(state());
                }
            }
            return;
        }
        boolean lost = marked(0, width, height);
        if (lost) {
            // The simplest way from the one to the other: no shader, no buffer, nothing that could be broken.
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, picture.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
            GL30.glBlitFramebuffer(0, 0, picture.viewWidth, picture.viewHeight, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        }
        lostFrames = lost ? lostFrames + 1 : 0;
        if (emptyFrames >= 2 || lostFrames >= 2) {
            repair(emptyFrames >= 2 ? "nothing was drawn" : "the frame did not reach the window", false);
        } else if (!lost && emptyFrames == 0 && repairs > 0) {
            ModpackOptimizer.LOG.info("The picture is back");
            repairs = 0;
        }
    }

    /** By hand, see PictureKey. */
    public static void byHand() {
        repairs = 0;
        repair("asked for with the key", true);
    }

    private static void repair(String why, boolean hand) {
        emptyFrames = 0;
        lostFrames = 0;
        repairs++;
        if (repairs > 4) {
            return;
        }
        Minecraft game = Minecraft.getInstance();
        ModpackOptimizer.LOG.warn("Picture: {}; repair {}. {}", why, repairs, state());
        BufferUploader.reset();
        if (GameRenderer.getPositionTexShader() != null) {
            GameRenderer.getPositionTexShader().clear();
        }
        GL20.glUseProgram(0);
        // Gives the game, and a shader pack with it, a new set of pictures to draw into.
        game.resizeDisplay();
        if ((repairs > 1 || hand) && game.level != null) {
            game.levelRenderer.allChanged();
        }
    }

    /** What keeps every further frame from being seen, whoever left it behind. */
    private static void setRight(String when) {
        boolean area = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean thrown = GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean colours;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer mask = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
            colours = mask.get(0) != 0 && mask.get(1) != 0 && mask.get(2) != 0;
        }
        if (area) {
            String where = box();
            GlStateManager._disableScissorTest();
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            tell("drawing was limited to " + where + " " + when);
        }
        if (thrown) {
            GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
            tell("everything drawn was thrown away " + when);
        }
        if (stencil) {
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            tell("a stencil was left over the picture " + when);
        }
        if (!colours) {
            tell("colours were switched off " + when);
        }
        if (!colours || area) {
            GlStateManager._colorMask(false, false, false, false);
            GlStateManager._colorMask(true, true, true, true);
        }
    }

    private static String box() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var box = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, box);
            return box.get(0) + "," + box.get(1) + " " + box.get(2) + "x" + box.get(3);
        }
    }

    /** Puts the mark on three spots: of the picture when it is bound, or of the whole window. */
    private static void mark(int target, boolean spots) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer old = stack.mallocFloat(4);
            GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, old);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, target);
            GL11.glClearColor(MARK[0] / 255F, MARK[1] / 255F, MARK[2] / 255F, 1F);
            if (spots) {
                RenderTarget picture = Minecraft.getInstance().getMainRenderTarget();
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                for (float[] spot : SPOTS) {
                    GL11.glScissor((int) (picture.viewWidth * spot[0]), (int) (picture.viewHeight * spot[1]), 1, 1);
                    GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                }
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            } else {
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            }
            GL11.glClearColor(old.get(0), old.get(1), old.get(2), old.get(3));
        }
    }

    /** Whether all three spots still carry the mark, which means that nobody has drawn over them. */
    private static boolean marked(int target, int width, int height) {
        int pack = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target);
        // Left over from a mod, these would put the colours somewhere else, and a good picture would look lost.
        int[] kept = new int[PACKING.length];
        for (int i = 0; i < PACKING.length; i++) {
            kept[i] = GL11.glGetInteger(PACKING[i]);
            GL11.glPixelStorei(PACKING[i], 0);
        }
        boolean all = true;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer colour = stack.calloc(64);
            for (float[] spot : SPOTS) {
                GL11.glReadPixels((int) (width * spot[0]), (int) (height * spot[1]), 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, colour);
                for (int i = 0; i < 3; i++) {
                    all &= Math.abs((colour.get(i) & 255) - MARK[i]) <= 2;
                }
            }
        }
        for (int i = 0; i < PACKING.length; i++) {
            GL11.glPixelStorei(PACKING[i], kept[i]);
        }
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pack);
        return all;
    }

    /** The last word before the game says that the driver is gone: a small picture of our own, painted and read again. */
    private static boolean ownPicture() {
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int picture = GL11.glGenTextures();
        int frame = GL30.glGenFramebuffers();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, picture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 8, 8, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, picture, 0);
        mark(frame, false);
        boolean drawn = marked(frame, 8, 8);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        GL30.glDeleteFramebuffers(frame);
        GL11.glDeleteTextures(picture);
        return drawn;
    }

    private static String state() {
        StringBuilder text = new StringBuilder("Driver errors:");
        int error;
        for (int i = 0; i < 8 && (error = GL11.glGetError()) != GL11.GL_NO_ERROR; i++) {
            text.append(' ').append(error == GL11.GL_OUT_OF_MEMORY ? "out of graphics memory" : Integer.toString(error));
        }
        if (GL.getCapabilities().OpenGL45) {
            text.append(", reset ").append(GL45.glGetGraphicsResetStatus());
        }
        Minecraft game = Minecraft.getInstance();
        RenderTarget picture = game.getMainRenderTarget();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, picture.frameBufferId);
        text.append(", picture ").append(GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE ? "complete " : "BROKEN ")
                .append(picture.viewWidth).append('x').append(picture.viewHeight);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        return text.append(", window ").append(game.getWindow().getWidth()).append('x').append(game.getWindow().getHeight())
                .append(", screen ").append(game.screen == null ? "none" : game.screen.getClass().getName())
                .append(", drawing ").append(game.noRender ? "OFF" : "on").toString();
    }

    private static void tell(String what) {
        // The same slip may happen in every frame; the first few say enough.
        if (told++ < 20) {
            Minecraft game = Minecraft.getInstance();
            ModpackOptimizer.LOG.warn("Picture: {} (screen {}); set right", what, game.screen == null ? "none" : game.screen.getClass().getName());
        }
    }
}
