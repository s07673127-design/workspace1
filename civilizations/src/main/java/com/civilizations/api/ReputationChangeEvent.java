package com.civilizations.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Cancelable;

/** Fired on the Forge event bus before the reputation of a player changes. */
@Cancelable
public class ReputationChangeEvent extends PlayerEvent {
    private final Civilization civilization;
    private final double before;
    private double amount;

    public ReputationChangeEvent(ServerPlayer player, Civilization civilization, double before, double amount) {
        super(player);
        this.civilization = civilization;
        this.before = before;
        this.amount = amount;
    }

    public Civilization getCivilization() {
        return civilization;
    }

    public double getBefore() {
        return before;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }
}
