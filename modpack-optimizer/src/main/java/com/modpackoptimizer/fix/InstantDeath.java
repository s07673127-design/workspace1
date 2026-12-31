package com.modpackoptimizer.fix;

import com.simpfey.kih.network.KihModVariables;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * KeepItHealthy stops every death, and the player lies blind and helpless for a minute and a half until somebody helps.
 * It keeps the switch for this in every dimension of every world; here it is turned off in all of them. Only loaded
 * together with KeepItHealthy.
 */
public final class InstantDeath {
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var settings = KihModVariables.WorldVariables.get(level);
            if (settings.reviveS) {
                settings.reviveS = false;
                settings.setDirty();
            }
        }
    }
}
