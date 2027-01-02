package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** All interactions that run at the moment. */
public final class Scenes {
    private static final String LAST = "McaTogetherLast";
    private static final double REACH = 6;

    private static final List<Scene> RUNNING = new ArrayList<>();

    private Scenes() {
    }

    @Nullable
    public static Scene of(Entity entity) {
        for (Scene scene : RUNNING) {
            if (scene.npc == entity || scene.player == entity) {
                return scene;
            }
        }
        return null;
    }

    /** Who sits in the tub with this middle. */
    @Nullable
    static Scene inBath(ServerLevel level, Vec3 middle) {
        for (Scene scene : RUNNING) {
            if (scene.act.bath() && scene.npc.level() == level && scene.npcAt.distanceToSqr(middle) < 1) {
                return scene;
            }
        }
        return null;
    }

    /** Whether somebody is on this toilet or stands before it. */
    static boolean isToilet(net.minecraft.world.level.Level level, BlockPos pos) {
        for (Scene scene : RUNNING) {
            if (scene.act.toilet() && scene.npc.level() == level && pos.closerToCenterThan(scene.npcAt.add(0, 0.5, 0), 1.3)) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody sits on this chair. */
    static boolean isSeat(net.minecraft.world.level.Level level, BlockPos chair) {
        for (Scene scene : RUNNING) {
            if (scene.act.atTable() && scene.npc.level() == level && (chair.equals(BlockPos.containing(scene.npcAt)) || chair.equals(BlockPos.containing(scene.playerAt)))) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody has to stay exactly where they are; known on both sides. */
    public static boolean stays(Entity entity) {
        if (entity.level().isClientSide) {
            return DistExecutor.unsafeRunForDist(() -> () -> com.mcatogether.client.Stage.stays(entity), () -> () -> false);
        }
        Scene scene = of(entity);
        return scene != null && (!scene.act.moves() || scene.act.walks());
    }

    static void clear() {
        List.copyOf(RUNNING).forEach(scene -> end(scene, false));
        Dinner.clear();
    }

    private static void no(ServerPlayer player, String why, Object... with) {
        player.displayClientMessage(Component.translatable("chat.mcatogether.no." + why, with), true);
    }

    /** What speaks against it, or null. */
    @Nullable
    static String refusal(ServerPlayer player, VillagerEntityMCA npc, Act act) {
        if (act.who == Act.Who.ALONE && !act.toilet() || player.isSpectator() || player.distanceTo(npc) > REACH) {
            return "far";
        }
        boolean shares = act.invites() && of(npc) != null && of(npc).act == Act.COOK && of(npc).dinner == null;
        if (of(npc) != null && !shares || !Mca.isFree(npc) || player.isPassenger() || player.isSleeping()) {
            return "busy";
        }
        if (act.toilet()) {
            return !Mca.isAdult(npc) ? "child" : Everyday.isWalking(npc) ? "busy" : null;
        }
        if (Family.carries(npc)) {
            return "baby";
        }
        if (Family.isPregnant(npc) && act.wild()) {
            return "pregnant";
        }
        if (act == Act.HAGGLE && npc.getOffers().isEmpty()) {
            return "trader";
        }
        if (act == Act.NEIGHBOUR && !isNeighbour(player, npc)) {
            return "neighbour";
        }
        if (act.who == Act.Who.PARTNER) {
            return Mca.isPartner(npc, player) ? null : "partner";
        }
        return Mca.hearts(npc, player) >= act.hearts || Mca.isPartner(npc, player) || Mca.isFamily(npc, player) ? null : "hearts";
    }

    @Nullable
    static BlockPos fire(ServerPlayer player) {
        return BlockPos.findClosestMatch(player.blockPosition(), 3, 1, pos -> CampfireBlock.isLitCampfire(player.level().getBlockState(pos))).orElse(null);
    }

    /** Somebody who is met within 64 blocks of the bed of the player. */
    private static boolean isNeighbour(ServerPlayer player, VillagerEntityMCA npc) {
        BlockPos bed = player.getRespawnPosition();
        return bed != null && player.getRespawnDimension() == npc.level().dimension() && bed.closerToCenterThan(npc.position(), 64);
    }

    public static void ask(ServerPlayer player, int id, Act act, int choice) {
        if (player == null || !(player.level().getEntity(id) instanceof VillagerEntityMCA npc)) {
            return;
        }
        Scene old = of(player);
        if (old != null) {
            end(old, false);
            if (old.npc == npc && old.act == act) {
                return;
            }
        }
        String refusal = refusal(player, npc, act);
        if (refusal != null) {
            no(player, refusal, act.hearts);
            return;
        }
        if (act.toilet()) {
            Mca.say(npc, player, "goes." + act.id());
            Everyday.begin(npc, act);
            return;
        }
        if (act.invites()) {
            refusal = Dinner.invite(player, npc, act);
            if (refusal != null) {
                no(player, refusal);
            }
            return;
        }
        if (act == Act.MUSIC && !Music.there()) {
            no(player, "melodies");
            return;
        }
        if (act == Act.MUSIC && !Music.isInstrument(player.getMainHandItem())) {
            no(player, "instrument");
            return;
        }
        if ((act == Act.UMBRELLA || act == Act.RAIN_DANCE) && !player.level().isRainingAt(player.blockPosition().above())) {
            no(player, "rain");
            return;
        }
        if (act == Act.CAMPFIRE && fire(player) == null) {
            no(player, "campfire");
            return;
        }
        if (act == Act.MEAL && !player.getMainHandItem().isEdible()) {
            no(player, "food");
            return;
        }
        if (act.bath()) {
            Scene bath = Bath.place(player, npc, act);
            if (bath == null) {
                no(player, "bath");
            } else {
                start(bath);
            }
            return;
        }
        Scene scene = act.inBed() ? inBed(player, npc, act) : place(player, npc, act, choice);
        if (scene != null) {
            start(scene);
        }
    }

    public static void start(Scene scene) {
        RUNNING.add(scene);
        scene.begin();
        Net.around(scene.npc, scene.show());
    }

    /** The NPC stands where they belong as seen from the player. */
    @Nullable
    static Scene place(ServerPlayer player, VillagerEntityMCA npc, Act act, int choice) {
        float yaw = player.getYRot();
        if (act == Act.CAMPFIRE) {
            Vec3 way = Vec3.atBottomCenterOf(fire(player)).subtract(player.position());
            yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        }
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        Vec3 offset = switch (act) {
            case LIFT -> ahead.scale(0.6);
            case SLOW_DANCE -> ahead.scale(0.62);
            case MASSAGE -> ahead.scale(0.62);
            case STARGAZE -> right.scale(0.72);
            case BACK_TO_BACK -> ahead.scale(-0.36);
            case ROCK_PAPER_SCISSORS -> ahead.scale(1.35);
            case TOAST -> ahead.scale(1.25);
            case MEAL, PICNIC -> ahead.scale(1.5);
            case DINNER -> ahead.scale(1.9);
            case FEED_CAKE -> ahead.scale(0.9);
            case LOVE_LETTER -> ahead.scale(1.05);
            case RAIN_DANCE -> ahead.scale(0.8);
            case PINKY_PROMISE, FLOWERS -> ahead.scale(1.05);
            case HUG, FAMILY -> ahead.scale(0.42);
            case HAND_KISS, HIGH_FIVE -> ahead.scale(0.95);
            case FIST_BUMP, HANDSHAKE -> ahead.scale(1.15);
            case HAGGLE -> ahead.scale(1.1);
            case SERENADE, JOKE, NEIGHBOUR -> ahead.scale(1.35);
            case RATE_OUTFIT -> ahead.scale(1.5);
            case TRY_ON -> ahead.scale(1.9);
            case TWIRL -> ahead.scale(0.75);
            case FIX_HAIR -> ahead.scale(0.72);
            case SWEET_WORDS -> ahead.scale(0.7);
            case CAMPFIRE -> right.scale(0.6);
            case SHOULDER_REST, ARM_IN_ARM -> right.scale(0.55);
            case HEART_HANDS -> right.scale(0.62);
            default -> null;
        };
        float npcYaw = act == Act.MASSAGE || act == Act.STARGAZE || act == Act.CAMPFIRE || act == Act.SHOULDER_REST || act == Act.ARM_IN_ARM || act == Act.HEART_HANDS ? yaw : yaw + 180;
        if (offset == null) {
            return new Scene(act, player, npc, player.position(), npc.position(), yaw, npc.getYRot(), 0);
        }
        Vec3 at = free(npc, player.position().add(offset), player);
        if (at == null || !player.onGround()) {
            no(player, "space");
            return null;
        }
        int detail = act == Act.ROCK_PAPER_SCISSORS ? Math.floorMod(choice, 3) + 3 * npc.getRandom().nextInt(3) : act == Act.RATE_OUTFIT ? Mth.clamp(choice, 0, 2) : act == Act.TRY_ON ? choice : 0;
        return new Scene(act, player, npc, player.position(), at, yaw, npcYaw, detail);
    }

    /** A place at about this height where the NPC fits and has ground below. */
    @Nullable
    private static Vec3 free(VillagerEntityMCA npc, Vec3 at, ServerPlayer player) {
        for (double up : new double[]{0, 0.5, -0.5, 1, -1}) {
            Vec3 next = at.add(0, up, 0);
            AABB box = npc.getBoundingBox().move(next.subtract(npc.position())).deflate(0.06, 0.02, 0.06);
            if (npc.level().noCollision(npc, box) && !npc.level().noCollision(npc, box.move(0, -0.2, 0).contract(0, box.getYsize() - 0.1, 0))) {
                return next;
            }
        }
        return null;
    }

    /** Both lie in the nearest bed; two beds side by side are used as one. */
    @Nullable
    private static Scene inBed(ServerPlayer player, VillagerEntityMCA npc, Act act) {
        ServerLevel level = player.serverLevel();
        BlockPos bed = BlockPos.findClosestMatch(player.blockPosition(), 4, 2, pos -> {
            BlockState state = level.getBlockState(pos);
            return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD && !state.getValue(BedBlock.OCCUPIED);
        }).orElse(null);
        if (bed == null) {
            no(player, "bed");
            return null;
        }
        Direction head = level.getBlockState(bed).getValue(BedBlock.FACING);
        Vec3 middle = Vec3.atBottomCenterOf(bed).add(0, 0.5625, 0).subtract(Vec3.atLowerCornerOf(head.getNormal()).scale(0.5));
        float yaw = head.getOpposite().toYRot();
        // The right hand of somebody who lies on their back with the head at the head of the bed.
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        double apart = act == Act.BED_TALK ? 0.34 : act == Act.BED_HANDS || act == Act.BED_BACK_HUG || act == Act.BED_READ ? 0.28 : 0.2;
        if (act == Act.SLEEP_HUG) {
            player.startSleepInBed(bed);
            if (!player.isSleeping()) {
                return null; // the game has told the player why
            }
            // The player sleeps in the middle of their bed, the partner close at their side.
            return new Scene(act, player, npc, player.position(), middle.add(right.scale(0.42)), yaw, yaw, 0);
        }
        for (int side = -1; side <= 1; side += 2) {
            BlockPos beside = bed.offset((int) Math.round(right.x) * side, 0, (int) Math.round(right.z) * side);
            BlockState state = level.getBlockState(beside);
            if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.FACING) == head && state.getValue(BedBlock.PART) == BedPart.HEAD) {
                middle = middle.add(right.scale(0.5 * side));
                break;
            }
        }
        Vec3 mine = middle.add(right.scale(-apart));
        player.teleportTo(level, mine.x, mine.y, mine.z, yaw, 0);
        return new Scene(act, player, npc, mine, middle.add(right.scale(apart)), yaw, yaw, 0);
    }

    /** Before the screen gets dark; if there is no room for it, nothing is lost. */
    static void hug(ServerPlayer player, VillagerEntityMCA npc) {
        npc.stopRiding();
        if (of(player) == null && of(npc) == null && Mca.isFree(npc) && !player.isPassenger() && !player.isSleeping()) {
            Scene scene = place(player, npc, Act.FAMILY, 0);
            // Without room for a hug at least the screen gets dark.
            start(scene != null ? scene : new Scene(Act.FAMILY, player, npc, player.position(), npc.position(), player.getYRot(), npc.getYRot(), 0));
        }
    }

    public static void stop(ServerPlayer player) {
        Scene scene = player == null ? null : of(player);
        if (scene != null) {
            end(scene, false);
        }
    }

    public static void end(Scene scene, boolean finished) {
        if (RUNNING.remove(scene)) {
            scene.end(finished);
            Net.around(scene.npc, new Net.Over(scene.player == null ? -1 : scene.player.getId(), scene.npc.getId()));
        }
    }

    static void tick() {
        for (Scene scene : List.copyOf(RUNNING)) {
            if (RUNNING.contains(scene) && !scene.tick()) {
                end(scene, scene.length() > 0 && scene.age >= scene.length());
            }
        }
    }

    /** One present a day from everybody. */
    static boolean daily(VillagerEntityMCA npc, ServerPlayer player) {
        String key = "McaTogetherGift" + player.getUUID();
        long day = npc.level().getDayTime() / 24000L + 1;
        if (npc.getPersistentData().getLong(key) == day) {
            return false;
        }
        npc.getPersistentData().putLong(key, day);
        return true;
    }

    /** Not again and again for the same thing. */
    static boolean givesHearts(VillagerEntityMCA npc, Act act) {
        CompoundTag data = npc.getPersistentData();
        if (!data.contains(LAST)) {
            data.put(LAST, new CompoundTag());
        }
        CompoundTag last = data.getCompound(LAST);
        long now = npc.level().getGameTime();
        if (last.contains(act.id()) && now - last.getLong(act.id()) < Config.PAUSE.get() * 1200L) {
            return false;
        }
        last.putLong(act.id(), now);
        return true;
    }
}
