package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.VillagerLike;
import forge.net.conczin.mca.entity.ai.BreedableRelationship;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.item.BabyItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;

/** From the wish for a child to the baby in the arms of both parents. */
public final class Family {
    private static final String DATA = "McaTogetherFamily";
    private static final String HELD = "McaTogetherBaby";

    private Family() {
    }

    // ---- the beginning ---------------------------------------------------------------------------------------------

    /** Nothing but a hug: then the screen gets dark. */
    public static void hug(BreedableRelationship relationship) {
        if (relationship.getWorld().getEntity(relationship.getUUID()) instanceof VillagerEntityMCA npc) {
            for (ServerPlayer player : relationship.getWorld().players()) {
                if (Mca.isPartner(npc, player) && player.distanceTo(npc) < 10) {
                    Scenes.hug(player, npc);
                }
            }
        }
    }

    /** @return false if MCA shall go on in its own way: two men adopt their child at once */
    public static boolean expect(VillagerEntityMCA npc, Entity spouse) {
        if (!(spouse instanceof ServerPlayer player) || !Config.PREGNANCY.get()) {
            return false;
        }
        boolean herself = npc.getGenetics().getGender() == Gender.FEMALE;
        if (!herself && !isWoman(player)) {
            return false;
        }
        LivingEntity mother = herself ? npc : player;
        if (isPregnant(mother)) {
            return true;
        }
        CompoundTag data = new CompoundTag();
        ListTag babies = new ListTag();
        long seed = npc.getRandom().nextLong();
        do {
            babies.add(BabyItem.createItem(mother, herself ? player : npc, seed++).save(new CompoundTag()));
        } while (babies.size() < 3 && npc.getRandom().nextFloat() < forge.net.conczin.mca.Config.getInstance().twinBabyChance);
        data.put("Babies", babies);
        data.putLong("Since", npc.level().getDayTime());
        data.putLong("Until", npc.level().getDayTime() + Config.PREGNANCY_DAYS.get() * 24000L);
        data.putUUID("Partner", herself ? player.getUUID() : npc.getUUID());
        store(mother).put(DATA, data);
        tell(mother);
        if (Scenes.of(npc) == null) {
            news(npc, player);
        }
        return true;
    }

    /** @return true if it is not the time for it; they say why */
    public static boolean refuses(VillagerEntityMCA npc, ServerPlayer player) {
        String why = !Mca.isPartner(npc, player) || !isAdult(player) ? "adult" : isPregnant(npc) || isPregnant(player) ? "already" : carries(npc) ? "baby" : null;
        if (why != null) {
            Mca.say(npc, player, "no." + why);
        }
        return why != null;
    }

    /** With Realistic Life a player can be a child. */
    private static boolean isAdult(ServerPlayer player) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("realisticlife")) {
            return true;
        }
        try {
            Object life = Class.forName("com.realisticlife.life.PlayerLife").getMethod("get", Player.class).invoke(null, player);
            return life != null && (boolean) life.getClass().getMethod("isAdult").invoke(life);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** When it is light again. */
    static void news(VillagerEntityMCA npc, ServerPlayer player) {
        if (isPregnant(npc) || isPregnant(player)) {
            Mca.say(npc, player, isPregnant(npc) ? "expecting" : "expecting.you");
        }
    }

    public static boolean isWoman(ServerPlayer player) {
        return VillagerLike.toVillager(player).getGenetics().getGender() == Gender.FEMALE;
    }

    /** What a player has in there stays after death. */
    private static CompoundTag store(LivingEntity who) {
        CompoundTag data = who.getPersistentData();
        if (who instanceof Player) {
            if (!data.contains(Player.PERSISTED_NBT_TAG)) {
                data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
            }
            return data.getCompound(Player.PERSISTED_NBT_TAG);
        }
        return data;
    }

    public static boolean isPregnant(LivingEntity who) {
        return store(who).contains(DATA);
    }

    /** 0 to 100, or -1 if there is nothing to see. */
    public static int progress(LivingEntity who) {
        if (!isPregnant(who)) {
            return -1;
        }
        CompoundTag data = store(who).getCompound(DATA);
        long since = data.getLong("Since");
        return (int) Math.max(0, Math.min(100, (who.level().getDayTime() - since) * 100 / Math.max(1, data.getLong("Until") - since)));
    }

    static void tell(LivingEntity who) {
        Net.Belly belly = new Net.Belly(who.getId(), progress(who));
        Net.around(who, belly);
        if (who instanceof ServerPlayer player) {
            Net.to(player, belly);
        }
    }

    // ---- day by day ------------------------------------------------------------------------------------------------

    static void tick(VillagerEntityMCA npc) {
        if (npc.getPersistentData().contains(HELD)) {
            carry(npc);
        }
        if (!isPregnant(npc)) {
            return;
        }
        // No work; everything else stays as it is.
        if (npc.getBrain().isActive(Activity.WORK)) {
            npc.getBrain().setActiveActivityIfPossible(Activity.IDLE);
        }
        if (npc.tickCount % 100 == 0) {
            tell(npc);
            CompoundTag data = npc.getPersistentData().getCompound(DATA);
            if (npc.level().getDayTime() >= data.getLong("Until") && !npc.isSleeping() && Scenes.of(npc) == null && !npc.getPersistentData().contains(HELD)) {
                birth(npc, data);
            }
        }
    }

    static void tick(ServerPlayer player) {
        if (player.tickCount % 100 != 0 || !isPregnant(player)) {
            return;
        }
        tell(player);
        int progress = progress(player);
        effect(player, MobEffects.MOVEMENT_SLOWDOWN, progress >= 30);
        effect(player, MobEffects.DIG_SLOWDOWN, progress >= 15);
        effect(player, MobEffects.WEAKNESS, progress >= 60);
        player.causeFoodExhaustion(0.4F);
        CompoundTag data = store(player).getCompound(DATA);
        if (player.level().getDayTime() >= data.getLong("Until") && !player.isSleeping() && player.isAlive()) {
            for (var baby : data.getList("Babies", 10)) {
                Mca.give(player, ItemStack.of((CompoundTag) baby));
            }
            store(player).remove(DATA);
            born(player.serverLevel(), player);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("chat.mcatogether.born.you"));
        }
    }

    private static void effect(ServerPlayer player, MobEffect effect, boolean now) {
        if (now) {
            player.addEffect(new MobEffectInstance(effect, 140, 0, true, false, true));
        }
    }

    private static void born(ServerLevel level, LivingEntity mother) {
        tell(mother);
        level.sendParticles(ParticleTypes.HEART, mother.getX(), mother.getY() + 1.6, mother.getZ(), 12, 0.6, 0.4, 0.6, 0);
        level.playSound(null, mother.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.5F, 1.5F);
    }

    /** The mother has the baby in her arms first. */
    private static void birth(VillagerEntityMCA npc, CompoundTag data) {
        CompoundTag held = new CompoundTag();
        held.put("Babies", data.getList("Babies", 10));
        held.putUUID("Partner", data.getUUID("Partner"));
        take(npc, held);
        npc.getPersistentData().remove(DATA);
        born(Mca.level(npc), npc);
        if (npc.level().getPlayerByUUID(data.getUUID("Partner")) instanceof ServerPlayer father) {
            Mca.say(npc, father, "born");
        }
    }

    // ---- in the arms -----------------------------------------------------------------------------------------------

    private static void take(VillagerEntityMCA npc, CompoundTag held) {
        held.putLong("Give", npc.level().getGameTime() + Config.BABY_SECONDS.get() * 20L);
        held.put("Before", npc.getMainHandItem().save(new CompoundTag()));
        npc.getPersistentData().put(HELD, held);
        npc.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.of(held.getList("Babies", 10).getCompound(0)));
    }

    /** The player gives the baby to the other parent, who gives it back later. */
    static boolean handOver(ServerPlayer player, VillagerEntityMCA npc, ItemStack baby) {
        if (!(baby.getItem() instanceof BabyItem) || !Mca.isPartner(npc, player) || npc.getPersistentData().contains(HELD) || Scenes.of(npc) != null || !Mca.isFree(npc)) {
            return false;
        }
        CompoundTag held = new CompoundTag();
        ListTag babies = new ListTag();
        babies.add(baby.copyWithCount(1).save(new CompoundTag()));
        held.put("Babies", babies);
        held.putUUID("Partner", player.getUUID());
        baby.shrink(1);
        take(npc, held);
        Mca.say(npc, player, "baby.take");
        return true;
    }

    private static void carry(VillagerEntityMCA npc) {
        CompoundTag held = npc.getPersistentData().getCompound(HELD);
        ItemStack baby = ItemStack.of(held.getList("Babies", 10).getCompound(0));
        if (Scenes.of(npc) == null && !ItemStack.isSameItem(npc.getMainHandItem(), baby)) {
            npc.setItemInHand(InteractionHand.MAIN_HAND, baby);
        }
        if (npc.level().getGameTime() < held.getLong("Give") || npc.isSleeping() || Scenes.of(npc) != null
                || !(npc.level().getPlayerByUUID(held.getUUID("Partner")) instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        double far = npc.distanceTo(player);
        if (far < 2.5) {
            put(npc, held);
            for (var each : held.getList("Babies", 10)) {
                Mca.give(player, ItemStack.of((CompoundTag) each));
            }
            npc.swing(InteractionHand.MAIN_HAND);
            Mca.level(npc).sendParticles(ParticleTypes.HEART, npc.getX(), npc.getY() + 1.8, npc.getZ(), 4, 0.4, 0.2, 0.4, 0);
            Mca.say(npc, player, "baby.give");
        } else if (far < 24 && npc.tickCount % 10 == 0) {
            Mca.hold(npc, false);
            npc.getNavigation().moveTo(player, 0.6);
        }
    }

    private static void put(VillagerEntityMCA npc, CompoundTag held) {
        npc.getPersistentData().remove(HELD);
        npc.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.of(held.getCompound("Before")));
    }

    public static boolean keepsHands(VillagerEntityMCA npc, ItemStack stack) {
        return carries(npc) && !(stack.getItem() instanceof BabyItem);
    }

    static boolean carries(VillagerEntityMCA npc) {
        return npc.getPersistentData().contains(HELD);
    }

    /** A child is never lost: it lies where the parent died. */
    static void onDeath(VillagerEntityMCA npc) {
        if (carries(npc)) {
            CompoundTag held = npc.getPersistentData().getCompound(HELD);
            put(npc, held);
            for (var each : held.getList("Babies", 10)) {
                npc.spawnAtLocation(ItemStack.of((CompoundTag) each));
            }
        }
    }
}
