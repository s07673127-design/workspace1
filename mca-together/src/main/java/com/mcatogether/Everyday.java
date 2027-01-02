package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Breakfast, supper and the toilet. Each villager has their own times, which stay the same every day. */
public final class Everyday {
    private static final String DATA = "McaTogetherDay";

    private static final Map<VillagerEntityMCA, Errand> WAYS = new WeakHashMap<>();
    /** Until when somebody waits who has found no place at all. */
    private static final Map<VillagerEntityMCA, Long> WAITS = new WeakHashMap<>();

    private Everyday() {
    }

    /** Time of the day in ticks; two different times at least an hour and a half apart for the toilet. */
    public static int when(VillagerEntityMCA npc, Act act, boolean evening) {
        RandomSource random = RandomSource.create(npc.getUUID().getLeastSignificantBits());
        int first = random.nextInt(4000);
        int second = random.nextInt(3000);
        int meal = random.nextInt(900);
        return switch (act) {
            case EAT -> (evening ? 10200 : 300) + meal;
            case PEE -> 1600 + first;
            default -> 7100 + second;
        };
    }

    /** 0 to 100: how urgent it is. Full at the usual time of the villager, empty right afterwards. */
    public static int need(VillagerEntityMCA npc, Act act) {
        long now = npc.level().getDayTime();
        long waited = Math.floorMod(now - when(npc, act, false), 24000L);
        String last = "McaTogetherLast_" + act.id();
        boolean done = today(npc).getBoolean(act.id());
        if (!done && now % 24000L >= when(npc, act, false)) {
            waited = 24000;
        }
        if (npc.getPersistentData().contains(last)) {
            waited = Math.min(waited, Math.max(0, now - npc.getPersistentData().getLong(last)));
        }
        return (int) Mth.clamp(waited * 100 / 24000, 0, 100);
    }

    private static final Map<VillagerEntityMCA, Integer> TOLD = new WeakHashMap<>();

    /** Tells everybody near when a need has changed by a visible bit. */
    private static void tell(VillagerEntityMCA npc) {
        Net.Needs needs = needs(npc);
        int known = needs.pee() / 5 * 1000 + needs.poop() / 5 + (needs.walks() ? 1000000 : 0);
        if (Mca.isAdult(npc) && !Integer.valueOf(known).equals(TOLD.put(npc, known))) {
            Net.around(npc, needs);
        }
    }

    static Net.Needs needs(VillagerEntityMCA npc) {
        return new Net.Needs(npc.getId(), need(npc, Act.PEE), need(npc, Act.POOP), isWalking(npc));
    }

    static void tick(VillagerEntityMCA npc) {
        if ((npc.tickCount + npc.getId()) % 20 == 0 && Config.TOILET.get()) {
            tell(npc);
            if (Mca.isAdult(npc)) {
                Gas.tick(npc);
            }
        }
        if (flees(npc)) {
            return;
        }
        Errand way = WAYS.get(npc);
        if (way != null) {
            walk(npc, way);
            return;
        }
        if ((npc.tickCount + npc.getId()) % 40 != 0 || Scenes.of(npc) != null || !Mca.isFree(npc) || Family.carries(npc) || Dinner.of(npc) != null) {
            return;
        }
        Act due = due(npc);
        if (due != null && !(due.toilet() && WAITS.getOrDefault(npc, 0L) > npc.level().getGameTime())) {
            begin(npc, due);
        }
    }

    private record Flight(java.util.function.Supplier<Vec3> from, long until) {
    }

    private static final Map<VillagerEntityMCA, Flight> FLIGHTS = new WeakHashMap<>();

    static void flee(VillagerEntityMCA npc, net.minecraft.world.entity.LivingEntity from) {
        FLIGHTS.put(npc, new Flight(from::position, npc.level().getGameTime() + 160));
    }

    static void flee(VillagerEntityMCA npc, Vec3 from) {
        FLIGHTS.put(npc, new Flight(() -> from, npc.level().getGameTime() + 100));
    }

    private static boolean flees(VillagerEntityMCA npc) {
        Flight flight = FLIGHTS.get(npc);
        if (flight == null) {
            return false;
        }
        if (npc.level().getGameTime() > flight.until || Scenes.of(npc) != null || !Mca.isFree(npc)) {
            FLIGHTS.remove(npc);
            return false;
        }
        Mca.hold(npc, false);
        if (npc.getNavigation().isDone() || npc.tickCount % 30 == 0) {
            Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(npc, 16, 6, flight.from.get());
            if (away != null) {
                npc.getNavigation().moveTo(away.x, away.y, away.z, 0.95);
            }
        }
        return true;
    }

    private static CompoundTag today(VillagerEntityMCA npc) {
        long day = npc.level().getDayTime() / 24000L;
        CompoundTag data = npc.getPersistentData().getCompound(DATA);
        if (!npc.getPersistentData().contains(DATA) || data.getLong("Day") != day) {
            data = new CompoundTag();
            data.putLong("Day", day);
            npc.getPersistentData().put(DATA, data);
        }
        return data;
    }

    /** What is to be done now and has not been done today. A meal is given up after two hours, the toilet only in the evening. */
    @Nullable
    public static Act due(VillagerEntityMCA npc) {
        int now = (int) (npc.level().getDayTime() % 24000L);
        CompoundTag today = today(npc);
        if (Config.MEALS.get() && !npc.isBaby()) {
            for (int i = 0; i < 2; i++) {
                int at = when(npc, Act.EAT, i == 1);
                if (now >= at && now < at + 2000 && !today.getBoolean("eat" + i)) {
                    return Act.EAT;
                }
            }
        }
        if (Config.TOILET.get() && Mca.isAdult(npc)) {
            for (Act act : new Act[]{Act.PEE, Act.POOP}) {
                int at = when(npc, act, false);
                if (now >= at && now < 12800 && !today.getBoolean(act.id())) {
                    return act;
                }
            }
        }
        return null;
    }

    public static void begin(VillagerEntityMCA npc, Act act) {
        CompoundTag today = today(npc);
        if (act == Act.EAT) {
            if (!Kitchen.there()) {
                ate(npc);
                eatStanding(npc, food(npc));
                return;
            }
            Scene cooks = npc.onGround() ? Kitchen.place(npc, null) : null;
            int now = (int) (npc.level().getDayTime() % 24000L);
            if (cooks == null && now < when(npc, act, now > 6000) + 800) {
                return; // no room for a stove here: maybe a little later somewhere else
            }
            ate(npc);
            ItemStack food = food(npc);
            if (cooks != null) {
                Scenes.start(cooks);
            } else {
                toTable(npc, food);
            }
            return;
        }
        today.putBoolean(act.id(), true);
        npc.getPersistentData().putLong("McaTogetherLast_" + act.id(), npc.level().getDayTime());
        WAYS.put(npc, new Errand(act));
    }

    /** This meal is done for today. */
    static void ate(VillagerEntityMCA npc) {
        today(npc).putBoolean("eat" + (npc.level().getDayTime() % 24000L > 6000 ? 1 : 0), true);
    }

    static void eatStanding(VillagerEntityMCA npc, ItemStack food) {
        Scene scene = new Scene(Act.EAT, null, npc, npc.position(), npc.position(), 0, npc.yBodyRot, 0);
        scene.hold(food);
        Scenes.start(scene);
    }

    /** To the nearest free chair at a table, with that in the hand. */
    static void toTable(VillagerEntityMCA npc, ItemStack food) {
        walk(npc, new TableErrand(food, null));
    }

    static void walk(VillagerEntityMCA npc, TableErrand way) {
        WAYS.put(npc, way);
    }

    static void stop(VillagerEntityMCA npc) {
        Errand way = WAYS.remove(npc);
        if (way != null) {
            way.close(npc, true);
        }
    }

    /** What somebody carries to a table for themselves, or null. */
    @Nullable
    static ItemStack meal(VillagerEntityMCA npc) {
        return WAYS.get(npc) instanceof TableErrand way && way.isAlone() ? way.dish : null;
    }

    /** Whether somebody else is on the way to this chair. */
    static boolean isSeatTaken(VillagerEntityMCA npc, BlockPos chair) {
        for (var way : WAYS.entrySet()) {
            if (way.getKey() != npc && way.getKey().level() == npc.level() && way.getValue() instanceof TableErrand other && other.seat != null && chair.equals(other.seat.chair())) {
                return true;
            }
        }
        return false;
    }

    /** From their own pockets, otherwise something from home. */
    static ItemStack food(VillagerEntityMCA npc) {
        SimpleContainer pockets = npc.getInventory();
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            ItemStack stack = pockets.getItem(i);
            if (stack.isEdible() && !stack.is(Items.ROTTEN_FLESH) && !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
                return pockets.removeItem(i, 1);
            }
        }
        RandomSource random = npc.getRandom();
        return new ItemStack(new net.minecraft.world.item.Item[]{Items.BREAD, Items.APPLE, Items.BAKED_POTATO, Items.COOKED_CHICKEN, Items.PUMPKIN_PIE}[random.nextInt(5)]);
    }

    /** Nothing found: they still have to go, hold it, and try it again soon. */
    static void later(VillagerEntityMCA npc, Act act) {
        forget(npc, act);
        Remarks.holds(npc);
        WAITS.put(npc, npc.level().getGameTime() + 600);
    }

    /** Whether that is done for today. */
    public static boolean today(VillagerEntityMCA npc, Act act) {
        return today(npc).getBoolean(act.id());
    }

    private static void forget(VillagerEntityMCA npc, Act act) {
        today(npc).putBoolean(act.id(), false);
        npc.getPersistentData().remove("McaTogetherLast_" + act.id());
    }

    private static void walk(VillagerEntityMCA npc, Errand way) {
        if (Scenes.of(npc) != null || !Mca.isFree(npc)) {
            // Frightened or called away: later.
            WAYS.remove(npc);
            way.close(npc, true);
            way.lost(npc);
            return;
        }
        switch (way.tick(npc)) {
            case THERE -> {
                WAYS.remove(npc);
                way.close(npc, true);
                way.there(npc);
            }
            case LOST -> {
                WAYS.remove(npc);
                way.close(npc, true);
                way.lost(npc);
            }
            default -> {
            }
        }
    }

    /** Whether somebody else is there or on the way there. */
    static boolean isTaken(VillagerEntityMCA npc, BlockPos pos) {
        for (var way : WAYS.entrySet()) {
            if (way.getKey() != npc && way.getKey().level() == npc.level() && (pos.equals(way.getValue().toilet) || way.getValue().goal != null && pos.closerThan(way.getValue().goal, 2))) {
                return true;
            }
        }
        return Scenes.isToilet(npc.level(), pos);
    }

    static boolean isWalking(VillagerEntityMCA npc) {
        return WAYS.containsKey(npc);
    }
}
