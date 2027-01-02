package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import com.modpackoptimizer.Settings;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL33C;

/**
 * Keeps work from piling up at a weak graphics chip. Windows restarts the graphics driver when the chip has not finished
 * a piece of work after about two seconds, and the picture of the game is gone for good then. So the frame is handed over
 * in several small pieces instead of one large one, and the world is drawn with fewer pixels while the chip is far behind.
 */
public final class GraphicsLoad {
    private static final long LOOK_MILLIS = 250L;
    /** The chip is this far behind the game: too far, and dangerously far. In nanoseconds. */
    static final long SLOW = 150_000_000L;
    static final long DANGER = 700_000_000L;
    private static final long IDLE = 30_000_000L;
    private static final int SLOW_LOOKS = 4;
    private static final int IDLE_LOOKS = 80;
    private static final int STEP = 10;
    private static final int LEAST = 45;

    private static int query;
    private static boolean waiting;
    private static long asked;
    private static long nextLook;
    private static final Judge JUDGE = new Judge(Settings.WORLD_SCALE);

    private GraphicsLoad() {}

    /** Every large part of the world goes to the chip on its own, which can then do something else in between. */
    public static void onStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY || stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS
                || stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES || stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
                || stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || stage == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            GL11.glFlush();
        }
    }

    /** At the end of a frame: how long will the chip still need for what it has been given? */
    public static void afterFrame() {
        Minecraft game = Minecraft.getInstance();
        if (waiting) {
            if (GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT_AVAILABLE) == GL11.GL_FALSE) {
                return;
            }
            waiting = false;
            long behind = GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT) - asked;
            ModpackOptimizer.LOG.debug("The graphics chip is {} ms behind", behind / 1_000_000L);
            int before = JUDGE.percent();
            if (game.level != null && JUDGE.look(behind)) {
                WorldScale.set(game, JUDGE.percent());
                ModpackOptimizer.LOG.info("The graphics chip is {} ms behind: the world is drawn with {} % of the pixels in width and height, before {} %",
                        behind / 1_000_000L, JUDGE.percent(), before);
            }
        }
        long now = Util.getMillis();
        if (now < nextLook || game.level == null || !GL.getCapabilities().OpenGL33) {
            return;
        }
        nextLook = now + LOOK_MILLIS;
        if (query == 0) {
            query = GL15.glGenQueries();
        }
        asked = GL33C.glGetInteger64(GL33.GL_TIMESTAMP);
        GL33.glQueryCounter(query, GL33.GL_TIMESTAMP);
        waiting = true;
    }

    /** Apart from the graphics, so that it can be tested. */
    public static final class Judge {
        private final int most;
        private int percent;
        private int slow;
        private int idle;

        public Judge(int most) {
            this.most = most;
            this.percent = most;
        }

        public int percent() {
            return percent;
        }

        /** @return whether the size of the world has changed */
        public boolean look(long behind) {
            int before = percent;
            slow = behind > SLOW ? slow + 1 : 0;
            idle = behind < IDLE ? idle + 1 : 0;
            if (slow >= SLOW_LOOKS || behind > DANGER) {
                percent = Math.max(Math.min(LEAST, most), percent - (behind > DANGER ? 2 * STEP : STEP));
                slow = 0;
            } else if (idle >= IDLE_LOOKS) {
                percent = Math.min(most, percent + STEP);
                idle = 0;
            }
            return percent != before;
        }
    }
}
