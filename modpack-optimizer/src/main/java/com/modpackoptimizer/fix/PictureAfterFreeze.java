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
import org.lwjgl.system.Platform;
import org.lwjgl.system.windows.User32;

/**
 * After a long freeze the game could go on, with sound and controls, behind a picture that stood still. Two things can do
 * that. Dynamic FPS draws nothing, or one picture a second, while it takes the window for hidden; it only learns about the
 * window from events and never asks again when one was lost. And Windows puts a snapshot in place of a window that has not
 * answered for five seconds.
 */
public final class PictureAfterFreeze {
    private static final long FREEZE_MILLIS = 4000L;
    private static final int LOOK_TICKS = 10;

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
        }
        lastTick = now;
        if (dynamicFps && ++ticks % LOOK_TICKS == 0) {
            DynamicFps.look(Minecraft.getInstance().getWindow().getWindow());
        }
        if (redrawIn > 0 && --redrawIn == 0) {
            redraw(Minecraft.getInstance().getWindow().getWindow());
        }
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

    /** Windows: has the frame and the picture of the window put together anew. Moves and resizes nothing. */
    private static void redraw(long window) {
        if (Platform.get() == Platform.WINDOWS && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_FALSE) {
            try {
                User32.SetWindowPos(GLFWNativeWin32.glfwGetWin32Window(window), 0L, 0, 0, 0, 0, User32.SWP_NOMOVE | User32.SWP_NOSIZE
                        | User32.SWP_NOZORDER | User32.SWP_NOACTIVATE | User32.SWP_FRAMECHANGED);
                ModpackOptimizer.LOG.info("The game was frozen for a while; window refreshed");
            } catch (RuntimeException | LinkageError e) {
                ModpackOptimizer.LOG.warn("Cannot refresh the window after a freeze", e);
            }
        }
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
