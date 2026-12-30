package com.livingvillages.village;

/** Small things the scanner notices while it walks over the village. */
public enum Finding {
    /** Tall grass at a house or path. */
    WEED,
    /** Farmland without a crop. */
    EMPTY_FARMLAND,
    /** A missing piece of path. */
    ROAD_GAP,
    /** A dark place that needs a torch. */
    DARK
}
