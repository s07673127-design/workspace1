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


    private enum Frame { NONE, STARTED, ASKED }

    private static final Pace PACE = new Pace(Settings.WORLD_SCALE, Settings.LEAST_SCALE);
    private static Frame frame = Frame.NONE;
    private static int frameStart;
    private static int frameEnd;
    private static long frameGiven;
    private static long nextFrame;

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

    private static int percent() {
        return Math.min(JUDGE.percent(), PACE.percent());
    }

    /** How long does the chip take for a whole frame? Asked four times a second, and answered some frames later. */
    public static void beforeFrame() {
        if (Settings.TARGET_FPS == 0 || !GL.getCapabilities().OpenGL33) {
            return;
        }
        Minecraft game = Minecraft.getInstance();
        if (frame == Frame.ASKED && GL15.glGetQueryObjecti(frameEnd, GL15.GL_QUERY_RESULT_AVAILABLE) != GL11.GL_FALSE) {
            frame = Frame.NONE;
            long took = GL33.glGetQueryObjecti64(frameEnd, GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(frameStart, GL15.GL_QUERY_RESULT);
            long behind = GL33.glGetQueryObjecti64(frameEnd, GL15.GL_QUERY_RESULT) - frameGiven;
            int before = percent();
            // No faster than the player wants it.
            int wanted = Math.min(Settings.TARGET_FPS, Math.max(30, game.options.framerateLimit().get()));
            if (game.level != null && game.screen == null && PACE.look(took, behind, 1_000_000_000L / wanted) && percent() != before) {
                ModpackOptimizer.LOG.info("The graphics chip takes {} ms for a picture: the world is drawn with {} % of the pixels in width and height, before {} %",
                        took / 1_000_000L, percent(), before);
                WorldScale.set(game, percent());
            }
        }
        if (frame == Frame.NONE && game.level != null && Util.getMillis() >= nextFrame) {
            nextFrame = Util.getMillis() + LOOK_MILLIS;
            if (frameStart == 0) {
                frameStart = GL15.glGenQueries();
                frameEnd = GL15.glGenQueries();
            }
            GL33.glQueryCounter(frameStart, GL33.GL_TIMESTAMP);
            frame = Frame.STARTED;
        }
    }

    /** At the end of a frame: how long will the chip still need for what it has been given? */
    public static void afterFrame() {
        Minecraft game = Minecraft.getInstance();
        if (frame == Frame.STARTED) {
            frameGiven = GL33C.glGetInteger64(GL33.GL_TIMESTAMP);
            GL33.glQueryCounter(frameEnd, GL33.GL_TIMESTAMP);
            frame = Frame.ASKED;
        }
        if (waiting) {
            if (GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT_AVAILABLE) == GL11.GL_FALSE) {
                return;
            }
            waiting = false;
            long behind = GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT) - asked;
            ModpackOptimizer.LOG.debug("The graphics chip is {} ms behind", behind / 1_000_000L);
            int before = percent();
            if (game.level != null && JUDGE.look(behind)) {
                ModpackOptimizer.LOG.info("The graphics chip is {} ms behind: the world is drawn with {} % of the pixels in width and height, before {} %",
                        behind / 1_000_000L, percent(), before);
                WorldScale.set(game, percent());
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

    /**
     * As many pixels as the chip can draw in the time for one picture. The time for the world grows with their number, so
     * it is known beforehand whether more of them would fit. One slow picture changes nothing, and neither does a slow
     * processor: then the chip is done as soon as it has been given the last piece, and fewer pixels would only blur.
     */
    public static final class Pace {
        private static final int LOOKS = 8;
        private static final int STEP = 5;
        private static final double FULL = 0.97;
        private static final double ROOM = 0.85;
        /** The chip needs at least this part of the time after the processor is done, or it is not the slow one. */
        private static final double WAITED_FOR = 0.25;
        private static final int PATIENCE = 5;
        private static final int MOST_PATIENCE = 160;
        private final int most;
        private final int least;
        private final long[] times = new long[LOOKS];
        private final long[] waits = new long[LOOKS];
        private int patience = PATIENCE;
        private int calm;
        private boolean raised;
        private int count;
        private int percent;

        public Pace(int most, int least) {
            this.most = most;
            this.least = Math.min(most, least);
            this.percent = most;
        }

        public int percent() {
            return percent;
        }

        /** @return whether the size of the world has changed */
        public boolean look(long took, long behind, long time) {
            waits[count] = behind;
            times[count++] = took;
            if (count < LOOKS) {
                return false;
            }
            count = 0;
            long usual = middle(times);
            boolean waitedFor = middle(waits) > time * WAITED_FOR;
            int before = percent;
            if (usual > time * FULL && waitedFor) {
                calm = 0;
                if (raised) { // tried in vain: wait longer before the next time
                    patience = Math.min(MOST_PATIENCE, patience * 2);
                    raised = false;
                }
                // Straight to what should fit, but not more than three steps at once.
                int fits = (int) (percent * Math.sqrt(time * ROOM / usual)) / STEP * STEP;
                percent = Math.max(least, Math.min(percent - STEP, Math.max(percent - 3 * STEP, fits)));
            } else if (percent < most) {
                double more = (double) (percent + STEP) / percent;
                calm = !waitedFor || usual * more * more < time * ROOM ? calm + 1 : 0;
                if (calm >= patience) {
                    calm = 0;
                    raised = true;
                    percent = Math.min(most, percent + STEP);
                }
            }
            return percent != before;
        }

        private static long middle(long[] values) {
            long[] sorted = values.clone();
            java.util.Arrays.sort(sorted);
            return sorted[values.length / 2];
        }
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
