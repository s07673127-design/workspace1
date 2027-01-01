package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import dynamic_fps.impl.DynamicFPSMod;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.Platform;
import org.lwjgl.system.windows.RECT;
import org.lwjgl.system.windows.User32;

/**
 * After a long freeze the game could go on, with sound and controls, behind a picture that stood still. Two things can do
 * that. Dynamic FPS draws nothing, or one picture a second, while it takes the window for hidden; it only learns about the
 * window from events and never asks again when one was lost. And Windows puts a snapshot in place of a window that has not
 * answered for five seconds, and may leave it there.
 */
public final class PictureAfterFreeze {
    private static final long FREEZE_MILLIS = 1500L;
    /** From here on Windows may have put its snapshot over the window. */
    private static final long SNAPSHOT_MILLIS = 4000L;
    private static final int LOOK_TICKS = 10;
    private static final long RESIZE_PAUSE = 60000L;

    /** The memory of Dynamic FPS about the window, see WindowObserverMixin. */
    public interface Remembered {
        /** @return whether it was wrong about the window being out of use */
        boolean modpackoptimizer$look(boolean focused, boolean iconified, boolean hovered);
    }

    private final boolean dynamicFps = ModList.get().isLoaded("dynamic_fps");
    private boolean started;
    private long lastTick;
    private int ticks;
    private int redrawIn;
    private int restoreIn;
    private boolean snapshot;
    private long nextResize;
    private int[] size;

    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!started) {
            started = true;
            keepWindowDuringFreeze();
        }
        long now = Util.getMillis();
        if (lastTick != 0L && now - lastTick > FREEZE_MILLIS) {
            // First let the window answer what has piled up.
            redrawIn = LOOK_TICKS;
            // A new size costs time as well, so not after every stutter of a slow computer.
            if (now - lastTick > SNAPSHOT_MILLIS && now >= nextResize) {
                snapshot = true;
                nextResize = now + RESIZE_PAUSE;
            }
        }
        lastTick = now;
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (dynamicFps && (++ticks % LOOK_TICKS == 0 || redrawIn == LOOK_TICKS)) {
            DynamicFps.look(window);
        }
        if (restoreIn > 0 && --restoreIn == 0) {
            resize(window, size[0], size[1]);
        }
        if (redrawIn > 0 && --redrawIn == 0) {
            redraw(window);
        }
    }

    /** The window lets go of its old picture in a moment. */
    public void newWindowPicture() {
        snapshot = true;
        redrawIn = 2;
    }

    /**
     * Whether the window is in front right now. GLFW asks the system itself for this, it does not remember it. Dynamic FPS
     * must never leave out a picture then.
     */
    public static boolean inFront() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE
                && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_FALSE;
    }

    /** Windows: no snapshot in place of the game while it does not answer. */
    private static void keepWindowDuringFreeze() {
        if (Platform.get() == Platform.WINDOWS) {
            try {
                long function = User32.getLibrary().getFunctionAddress("DisableProcessWindowsGhosting");
                if (function != 0L) {
                    JNI.callV(function);
                    ModpackOptimizer.LOG.info("Windows keeps the game window during a freeze");
                }
            } catch (RuntimeException | LinkageError e) {
                ModpackOptimizer.LOG.warn("Cannot tell Windows to keep the game window during a freeze", e);
            }
        }
    }

    /**
     * Windows: has the frame and the picture of the window put together anew. After a long freeze the window also becomes one
     * pixel lower for a moment: only a new size makes Windows and the graphics driver throw the old picture away for certain.
     */
    private void redraw(long window) {
        boolean longFreeze = snapshot;
        snapshot = false;
        if (Platform.get() != Platform.WINDOWS || GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) {
            return;
        }
        try {
            long handle = GLFWNativeWin32.glfwGetWin32Window(window);
            User32.SetWindowPos(handle, 0L, 0, 0, 0, 0, User32.SWP_NOMOVE | User32.SWP_NOSIZE
                    | User32.SWP_NOZORDER | User32.SWP_NOACTIVATE | User32.SWP_FRAMECHANGED);
            // Exclusive full screen belongs to the game alone; its size must stay.
            if (longFreeze && restoreIn == 0 && GLFW.glfwGetWindowMonitor(window) == 0L) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    RECT rect = RECT.malloc(stack);
                    if (User32.GetWindowRect(handle, rect)) {
                        size = new int[] {rect.right() - rect.left(), rect.bottom() - rect.top()};
                        resize(window, size[0], size[1] - 1);
                        restoreIn = 2;
                    }
                }
            }
            ModpackOptimizer.LOG.info("The game was frozen for a while; window refreshed");
        } catch (RuntimeException | LinkageError e) {
            ModpackOptimizer.LOG.warn("Cannot refresh the window after a freeze", e);
        }
    }

    private static void resize(long window, int width, int height) {
        User32.SetWindowPos(GLFWNativeWin32.glfwGetWin32Window(window), 0L, 0, 0, width, height,
                User32.SWP_NOMOVE | User32.SWP_NOZORDER | User32.SWP_NOACTIVATE);
    }

    /** Apart, because Dynamic FPS may be missing. */
    private static final class DynamicFps {
        private static void look(long window) {
            if (DynamicFPSMod.getWindow() instanceof Remembered remembered && remembered.modpackoptimizer$look(
                    GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE,
                    GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE,
                    GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_HOVERED) == GLFW.GLFW_TRUE)) {
                ModpackOptimizer.LOG.info("Dynamic FPS took the window for hidden although it is in use; drawing again");
                DynamicFPSMod.onStatusChanged(true);
            }
        }
    }
}
