package com.mcatogether;

import com.mojang.brigadier.CommandDispatcher;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.MoveState;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Now and then the partner wants to go to the cloth shop together. */
public final class Trips {
    private static final String TRIP = "McaTogetherTrip";
    private static final String NEXT = "McaTogetherNextTrip";
    private static final int FAR = 192;

    private Trips() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mcatogether").then(Commands.literal("shop")
                .then(Commands.literal("yes").executes(context -> answer(context.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("no").executes(context -> answer(context.getSource().getPlayerOrException(), false))))
                // For a village that is already there.
                .then(Commands.literal("tavern").requires(source -> source.hasPermission(2)).executes(context -> Shop.placeTavern(context.getSource().getPlayerOrException()))));
    }

    static void tick(VillagerEntityMCA npc) {
        if ((npc.tickCount + npc.getId()) % 20 != 0) {
            return;
        }
        CompoundTag data = npc.getPersistentData();
        if (data.contains(TRIP)) {
            go(npc, data.getCompound(TRIP));
            return;
        }
        long now = npc.level().getDayTime();
        if (!Config.INVITES.get() || !npc.getRelationships().isMarried() || Scenes.of(npc) != null || !Mca.isFree(npc) || Family.carries(npc)) {
            return;
        }
        if (!data.contains(NEXT)) {
            later(npc, 1);
        }
        long hour = now % 24000;
        if (now < data.getLong(NEXT) || hour < 1000 || hour > 8500) {
            return;
        }
        for (ServerPlayer player : Mca.level(npc).players()) {
            if (player.distanceTo(npc) < 8 && Mca.isPartner(npc, player)) {
                later(npc, ask(npc, player) ? 3 : 1);
                return;
            }
        }
    }

    private static void later(VillagerEntityMCA npc, int days) {
        npc.getPersistentData().putLong(NEXT, npc.level().getDayTime() + days * 24000L - 6000 + npc.getRandom().nextInt(12000));
    }

    /** @return false if there is no shop near enough */
    public static boolean ask(VillagerEntityMCA npc, ServerPlayer player) {
        BlockPos shop = Shop.nearest(Mca.level(npc), npc.blockPosition(), FAR);
        if (shop == null || shop.distSqr(npc.blockPosition()) < 400) {
            return false;
        }
        CompoundTag trip = new CompoundTag();
        trip.putLong("Shop", shop.asLong());
        trip.putUUID("With", player.getUUID());
        trip.putLong("Until", npc.level().getGameTime() + 1200);
        npc.getPersistentData().put(TRIP, trip);
        Mca.say(npc, player, "shop.ask");
        player.sendSystemMessage(button("yes", ChatFormatting.GREEN).append("   ").append(button("no", ChatFormatting.GRAY)));
        return true;
    }

    private static MutableComponent button(String answer, ChatFormatting color) {
        return Component.literal("[").append(Component.translatable("chat.mcatogether.shop." + answer)).append("]")
                .withStyle(style -> style.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/mcatogether shop " + answer)));
    }

    public static int answer(ServerPlayer player, boolean yes) {
        for (VillagerEntityMCA npc : player.serverLevel().getEntitiesOfClass(VillagerEntityMCA.class, player.getBoundingBox().inflate(32),
                each -> Mca.isPartner(each, player) && each.getPersistentData().contains(TRIP))) {
            CompoundTag trip = npc.getPersistentData().getCompound(TRIP);
            if (trip.getBoolean("Goes")) {
                continue;
            }
            if (yes) {
                trip.putBoolean("Goes", true);
                trip.putLong("Until", npc.level().getGameTime() + 24000);
                npc.getVillagerBrain().setMoveState(MoveState.FOLLOW, player);
                Mca.reward(npc, player, 2);
                Vec3 way = Vec3.atCenterOf(BlockPos.of(trip.getLong("Shop"))).subtract(npc.position());
                Mca.say(npc, player, "shop.go", (int) way.horizontalDistance(),
                        Component.translatable("chat.mcatogether.way." + Direction.getNearest(way.x, 0, way.z).getName()));
            } else {
                npc.getPersistentData().remove(TRIP);
                Mca.say(npc, player, "shop.pity");
            }
            return 1;
        }
        player.sendSystemMessage(Component.translatable("chat.mcatogether.shop.nobody"));
        return 0;
    }

    private static void go(VillagerEntityMCA npc, CompoundTag trip) {
        ServerPlayer player = npc.level().getPlayerByUUID(trip.getUUID("With")) instanceof ServerPlayer with ? with : null;
        boolean goes = trip.getBoolean("Goes");
        if (npc.level().getGameTime() > trip.getLong("Until") || player == null) {
            npc.getPersistentData().remove(TRIP);
            if (goes && player != null) {
                npc.getVillagerBrain().setMoveState(MoveState.MOVE, player);
            }
            return;
        }
        BlockPos shop = BlockPos.of(trip.getLong("Shop"));
        if (!goes || npc.distanceToSqr(Vec3.atCenterOf(shop)) > 100 || player.distanceToSqr(Vec3.atCenterOf(shop)) > 144) {
            return;
        }
        npc.getPersistentData().remove(TRIP);
        Mca.reward(npc, player, 4);
        String wish = wish(npc, shop);
        if (wish == null) {
            Mca.say(npc, player, "shop.closed");
            return;
        }
        npc.getPersistentData().putString(Outfits.WISH, wish);
        Mca.say(npc, player, "shop.wish", OutfitItem.of(wish).getHoverName());
    }

    /** Something that is really for sale there. */
    private static String wish(VillagerEntityMCA npc, BlockPos shop) {
        boolean woman = npc.getGenetics().getGender() == Gender.FEMALE;
        ServerLevel level = Mca.level(npc);
        for (AbstractVillager seller : level.getEntitiesOfClass(AbstractVillager.class, new net.minecraft.world.phys.AABB(shop).inflate(32), Shop::isSeller)) {
            List<String> all = seller.getOffers().stream().map(offer -> OutfitItem.clothes(offer.getResult()))
                    .filter(each -> !each.isEmpty() && Outfits.isFor(each, woman) && !each.equals(npc.getClothes())).toList();
            if (!all.isEmpty()) {
                return all.get(npc.getRandom().nextInt(all.size()));
            }
        }
        return null;
    }
}
