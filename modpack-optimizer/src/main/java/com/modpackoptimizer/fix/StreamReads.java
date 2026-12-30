package com.modpackoptimizer.fix;

import java.util.stream.Stream;

/** Tells whether the height of the land is being asked for by Streams Reflowing. */
public final class StreamReads {
    private static final StackWalker WALKER = StackWalker.getInstance();

    private StreamReads() {}

    /** The caller stands directly above the game's method; mixins may put a frame or two in between. */
    public static boolean asking() {
        return WALKER.walk((Stream<StackWalker.StackFrame> frames) ->
                frames.skip(2).limit(4).anyMatch(frame -> frame.getClassName().startsWith("dev.streamsreflowing.")));
    }
}
