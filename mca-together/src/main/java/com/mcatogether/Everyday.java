package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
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

    /** On the way to a toilet. */
    private static final class Way {
        final Act act;
        final Vec3 goal;
        final boolean toilet;
        int left = 400;

        Way(Act act, Vec3 goal, boolean toilet) {
            this.act = act;
            this.goal = goal;
            this.toilet = toilet;
        }
    }

    private static final Map<VillagerEntityMCA, Way> WAYS = new WeakHashMap<>();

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
        }
        if (flees(npc)) {
            return;
        }
        Way way = WAYS.get(npc);
        if (way != null) {
            walk(npc, way);
            return;
        }
        if ((npc.tickCount + npc.getId()) % 40 != 0 || Scenes.of(npc) != null || !Mca.isFree(npc) || Family.carries(npc)) {
            return;
        }
        Act due = due(npc);
        if (due != null) {
            begin(npc, due);
        }
    }

    private record Flight(net.minecraft.world.entity.LivingEntity from, long until) {
    }

    private static final Map<VillagerEntityMCA, Flight> FLIGHTS = new WeakHashMap<>();

    /** Away from somebody who stares; they still have to go and try it again elsewhere. */
    static void flee(VillagerEntityMCA npc, Act act, ServerPlayer from) {
        today(npc).putBoolean(act.id(), false);
        npc.getPersistentData().remove("McaTogetherLast_" + act.id());
        flee(npc, from);
    }

    static void flee(VillagerEntityMCA npc, net.minecraft.world.entity.LivingEntity from) {
        FLIGHTS.put(npc, new Flight(from, npc.level().getGameTime() + 160));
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
            Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(npc, 16, 6, flight.from.position());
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

    /** What is to be done now and has not been done today. After two hours it is given up for the day. */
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
                if (now >= at && now < at + 2000 && !today.getBoolean(act.id())) {
                    return act;
                }
            }
        }
        return null;
    }

    public static void begin(VillagerEntityMCA npc, Act act) {
        CompoundTag today = today(npc);
        if (act == Act.EAT) {
            today.putBoolean("eat" + (npc.level().getDayTime() % 24000L > 6000 ? 1 : 0), true);
            Scene scene = new Scene(Act.EAT, null, npc, npc.position(), npc.position(), 0, npc.yBodyRot, 0);
            scene.hold(food(npc));
            Scenes.start(scene);
            return;
        }
        today.putBoolean(act.id(), true);
        npc.getPersistentData().putLong("McaTogetherLast_" + act.id(), npc.level().getDayTime());
        BlockPos toilet = Toilet.nearest(npc);
        Vec3 goal = toilet == null ? Toilet.quietPlace(npc) : Vec3.atBottomCenterOf(toilet);
        WAYS.put(npc, new Way(act, goal == null ? npc.position() : goal, toilet != null));
    }

    /** From their own pockets, otherwise something from home. */
    private static ItemStack food(VillagerEntityMCA npc) {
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

    private static void walk(VillagerEntityMCA npc, Way way) {
        if (Scenes.of(npc) != null || !Mca.isFree(npc)) {
            WAYS.remove(npc);
            return;
        }
        double far = npc.position().distanceTo(way.goal);
        if (far < 1.3 || --way.left <= 0) {
            WAYS.remove(npc);
            start(npc, way, far < 1.3);
            return;
        }
        Mca.hold(npc, false);
        PathNavigation navigation = npc.getNavigation();
        if (way.left % 20 == 0 || navigation.isDone()) {
            navigation.moveTo(way.goal.x, way.goal.y, way.goal.z, 0.6);
        }
    }

    private static void start(VillagerEntityMCA npc, Way way, boolean there) {
        if (npc.isInWater()) {
            return; // never in the water; the next day comes
        }
        boolean toilet = way.toilet && there;
        int pose = toilet ? Toilet.ON_TOILET : way.act == Act.PEE && npc.getGenetics().getGender() != Gender.FEMALE ? Toilet.STANDS : Toilet.SQUATS;
        Vec3 at = npc.position();
        if (toilet) {
            // Seated on the block itself.
            BlockPos block = BlockPos.containing(way.goal);
            var shape = npc.level().getBlockState(block).getCollisionShape(npc.level(), block);
            at = new Vec3(way.goal.x, block.getY() + (shape.isEmpty() ? 0 : shape.max(net.minecraft.core.Direction.Axis.Y)), way.goal.z);
        }
        Scenes.start(new Scene(way.act, null, npc, at, at, 0, npc.yBodyRot, pose));
    }

    static boolean isWalking(VillagerEntityMCA npc) {
        return WAYS.containsKey(npc);
    }
}
