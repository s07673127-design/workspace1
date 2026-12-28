package com.realisticlife.compat;

import net.minecraft.world.entity.player.Player;
import toughasnails.api.thirst.IThirst;
import toughasnails.api.thirst.ThirstHelper;

/** Read-only view on the thirst of Tough As Nails. */
public final class TanCompat {
    private TanCompat() {
    }

    /** @return the thirst level, or -1 while thirst is turned off */
    public static int thirst(Player player) {
        if (!ThirstHelper.isThirstEnabled()) {
            return -1;
        }
        IThirst thirst = ThirstHelper.getThirst(player);
        return thirst == null ? -1 : thirst.getThirst();
    }
}
