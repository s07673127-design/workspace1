package com.livingvillages.compat;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/**
 * The only place that knows MCA Reborn and MCA Expressions. Both are optional, so they are read by name:
 * nothing here is needed when they are missing, and nothing of theirs is ever changed.
 *
 * <p>If a future MCA version cannot be read, its villagers are left completely alone instead of being guessed at.
 */
public final class McaBridge {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String MCA = "mca";

    private static Api api;
    private static boolean broken;
    private static Expressions expressions;
    private static boolean expressionsRead;

    private McaBridge() {
    }

    public static boolean isMca(Entity entity) {
        return MCA.equals(EntityType.getKey(entity.getType()).getNamespace());
    }

    /** True while MCA or MCA Expressions needs this villager: talking, following, staying, chores, gestures. */
    public static boolean isBusy(Villager villager) {
        if (expressionsBusy(villager)) {
            return true;
        }
        if (!isMca(villager)) {
            return false;
        }
        Api a = api(villager);
        if (a == null) {
            return true;
        }
        try {
            Object brain = a.brain.invoke(villager);
            return !name(a.moveState.invoke(brain)).equals("MOVE")
                    || !name(a.chore.invoke(brain)).equals("NONE")
                    || ((Optional<?>) a.interactingPlayer.invoke(a.interactions.invoke(villager))).isPresent();
        } catch (ReflectiveOperationException | ClassCastException e) {
            fail(e);
            return true;
        }
    }

    /** True when a player ordered this villager to follow or stay, so a boat ride is intended. */
    public static boolean isUnderOrders(Villager villager) {
        if (!isMca(villager)) {
            return false;
        }
        Api a = api(villager);
        if (a == null) {
            return true;
        }
        try {
            return !name(a.moveState.invoke(a.brain.invoke(villager))).equals("MOVE");
        } catch (ReflectiveOperationException e) {
            fail(e);
            return true;
        }
    }

    /** MCA villagers can be left-handed. */
    public static InteractionHand toolHand(Villager villager) {
        Api a = isMca(villager) ? api(villager) : null;
        if (a != null) {
            try {
                return (InteractionHand) a.dominantHand.invoke(villager);
            } catch (ReflectiveOperationException | ClassCastException e) {
                fail(e);
            }
        }
        return InteractionHand.MAIN_HAND;
    }

    private static String name(Object value) {
        return value instanceof Enum<?> e ? e.name() : String.valueOf(value);
    }

    private static Api api(Villager villager) {
        if (api == null && !broken) {
            try {
                api = new Api(villager.getClass());
            } catch (ReflectiveOperationException e) {
                fail(e);
            }
        }
        return broken ? null : api;
    }

    private static void fail(Exception e) {
        if (!broken) {
            broken = true;
            LOG.error("This version of MCA Reborn cannot be read. Its villagers keep their normal behaviour and get no village jobs.", e);
        }
    }

    private static boolean expressionsBusy(Entity entity) {
        if (!expressionsRead) {
            expressionsRead = true;
            if (ModList.get().isLoaded("mcaexpressions")) {
                try {
                    expressions = new Expressions();
                } catch (ReflectiveOperationException | ClassCastException e) {
                    LOG.warn("MCA Expressions cannot be read. Its gestures still interrupt village jobs, as they have a higher priority.", e);
                }
            }
        }
        if (expressions == null) {
            return false;
        }
        try {
            Object manager = expressions.managers.get(entity.getUUID());
            return manager != null && (boolean) expressions.active.invoke(manager)
                    || (boolean) expressions.spontaneous.invoke(null, entity);
        } catch (ReflectiveOperationException e) {
            LOG.warn("MCA Expressions could not be asked about a gesture.", e);
            expressions = null;
            return false;
        }
    }

    private static final class Api {
        private final Method brain;
        private final Method moveState;
        private final Method chore;
        private final Method interactions;
        private final Method interactingPlayer;
        private final Method dominantHand;

        private Api(Class<?> villager) throws ReflectiveOperationException {
            brain = villager.getMethod("getVillagerBrain");
            moveState = brain.getReturnType().getMethod("getMoveState");
            chore = brain.getReturnType().getMethod("getCurrentJob");
            interactions = villager.getMethod("getInteractions");
            interactingPlayer = interactions.getReturnType().getMethod("getInteractingPlayer");
            dominantHand = villager.getMethod("getDominantHand");
        }
    }

    private static final class Expressions {
        private final Map<?, ?> managers;
        private final Method active;
        private final Method spontaneous;

        private Expressions() throws ReflectiveOperationException {
            String root = "com.xaviercodes.mcaexpressions.";
            managers = (Map<?, ?>) Class.forName(root + "event.ModEvents").getField("MANAGERS").get(null);
            active = Class.forName(root + "expression.core.ExpressionManager").getMethod("isActive");
            spontaneous = Class.forName(root + "expression.behavior.SpontaneousActors").getMethod("isBusy", Entity.class);
        }
    }
}
