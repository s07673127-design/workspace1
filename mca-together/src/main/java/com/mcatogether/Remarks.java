package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** People notice strangers, the sky, what the player wears, carries and does, and what happens to them. */
public final class Remarks {
    private static final TagKey<EntityType<?>> BANDITS = TagKey.create(Registries.ENTITY_TYPE, new net.minecraft.resources.ResourceLocation("wildcrowntweaks", "bandits"));
    private static final TagKey<EntityType<?>> PILLAGERS = TagKey.create(Registries.ENTITY_TYPE, new net.minecraft.resources.ResourceLocation("wildcrowntweaks", "pillagers"));
    /** Mods with soldiers and citizens of other peoples. */
    private static final Set<String> PEOPLES = Set.of("hundred_years_war", "valarian_conquest", "dwarfs_tyranny", "wildcrownpeoples", "civilizations",
            "guardribbits", "ribbits", "recruits", "samurai_dynasty");
    private static final Set<String> TERRIBLE = Set.of("BLOOD_SKY", "GIANT_SOLAR_FLARE", "PLANETARY_FRAGMENTATION", "COSMIC_SUPERSTORM", "CLOSE_MOON", "SUPERNOVA",
            "GALAXY_COLLISION", "MOON_IMPACT", "STAR_COLLISION", "ROGUE_GIANT", "ASTEROID_STORM", "FINALE");
    /** Not everybody at once, and nobody again and again. */
    private static final Map<LivingEntity, Long> QUIET = new WeakHashMap<>();

    private Remarks() {
    }

    static void tick(VillagerEntityMCA npc) {
        if ((npc.tickCount + npc.getId()) % 60 != 0 || !Config.REMARKS.get() || npc.isSleeping() || Scenes.of(npc) != null || !Mca.isFree(npc) || !isOpen(npc)) {
            return;
        }
        for (ServerPlayer player : Mca.level(npc).players()) {
            if (!player.isSpectator() && !player.isInvisible() && player.distanceTo(npc) < 7 && isOpen(player) && npc.hasLineOfSight(player)) {
                String what = about(npc, player);
                if (what != null) {
                    long now = npc.level().getGameTime();
                    QUIET.put(npc, now + 20L * 240);
                    QUIET.put(player, now + 20L * Config.REMARK_SECONDS.get());
                    react(npc, player, what);
                }
                return;
            }
        }
    }

    private static boolean isOpen(LivingEntity who) {
        return QUIET.getOrDefault(who, 0L) <= who.level().getGameTime();
    }

    private static void react(VillagerEntityMCA npc, ServerPlayer player, String what) {
        Mca.say(npc, player, "remark." + what + "." + (1 + npc.getRandom().nextInt(2)));
        npc.getLookControl().setLookAt(player);
        switch (what) {
            case "dirty", "filthy" -> {
                Vec3 away = DefaultRandomPos.getPosAway(npc, 8, 4, player.position());
                if (away != null && !Mca.isPartner(npc, player)) {
                    npc.getNavigation().moveTo(away.x, away.y, away.z, 0.7);
                }
            }
            case "enemy" -> Everyday.flee(npc, enemy(npc));
            case "sky", "terror" -> npc.getLookControl().setLookAt(npc.getX() + 2, npc.getEyeY() + 12, npc.getZ());
            default -> {
            }
        }
    }

    /** The most urgent thing first. */
    @Nullable
    public static String about(VillagerEntityMCA npc, ServerPlayer player) {
        if (enemy(npc) != null) {
            return "enemy";
        }
        if (player.getHealth() <= player.getMaxHealth() * 0.4F) {
            return "hurt";
        }
        String sky = sky(player.server);
        if (sky != null && npc.level().canSeeSky(npc.blockPosition().above())) {
            return TERRIBLE.contains(sky) ? "terror" : "sky";
        }
        int dirt = dirt(player);
        if (dirt > 1) {
            return dirt > 3 ? "filthy" : "dirty";
        }
        if (!npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(14), Remarks::isStranger).isEmpty()) {
            return "stranger";
        }
        String armor = armor(player);
        if (armor != null) {
            return armor;
        }
        List<String> small = small(npc, player);
        return small.isEmpty() ? null : small.get(npc.getRandom().nextInt(small.size()));
    }

    /** Everyday things; one of them is enough. */
    public static List<String> small(VillagerEntityMCA npc, ServerPlayer player) {
        List<String> all = new java.util.ArrayList<>();
        ItemStack hand = player.getMainHandItem();
        if (hand.getItem() instanceof SwordItem || hand.getItem() instanceof AxeItem || hand.getItem() instanceof ProjectileWeaponItem || hand.getItem() instanceof TridentItem) {
            all.add("weapon");
        } else if (hand.is(ItemTags.FLOWERS)) {
            all.add("flower");
        } else if (hand.is(Items.DIAMOND) || hand.is(Items.EMERALD) || hand.is(Items.GOLD_INGOT) || hand.is(Items.NETHERITE_INGOT)) {
            all.add("treasure");
        } else if (hand.isEdible()) {
            all.add("food");
        } else if (hand.getItem() instanceof PickaxeItem) {
            all.add("miner");
        } else if (hand.getItem() instanceof FishingRodItem) {
            all.add("fishing");
        }
        if (player.isCrouching()) {
            all.add("sneak");
        }
        if (player.getFoodData().getFoodLevel() <= 6) {
            all.add("hungry");
        }
        if (player.isPassenger() && player.getVehicle() instanceof LivingEntity) {
            all.add("rider");
        }
        if (player.isInWater()) {
            all.add("wet");
        }
        if (npc.level().isRainingAt(player.blockPosition().above())) {
            all.add(npc.level().isThundering() ? "thunder" : "rain");
        }
        if (npc.level().isNight()) {
            all.add("night");
        }
        if (!npc.level().getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(6), pet -> pet.isOwnedBy(player)).isEmpty()) {
            all.add("pet");
        }
        return all;
    }

    // ---- at once, when something happens ----------------------------------------------------------------------------

    private static final Map<LivingEntity, Long> BUSY = new WeakHashMap<>();

    private static boolean mayAnswer(LivingEntity who) {
        return BUSY.getOrDefault(who, 0L) <= who.level().getGameTime();
    }

    /** The nearest villager who sees it says something. */
    public static boolean happened(ServerPlayer player, String what) {
        if (!Config.REMARKS.get() || player.isSpectator() || player.isInvisible() || !mayAnswer(player)) {
            return false;
        }
        VillagerEntityMCA nearest = null;
        for (VillagerEntityMCA npc : player.level().getEntitiesOfClass(VillagerEntityMCA.class, player.getBoundingBox().inflate(10), npc -> Scenes.of(npc) == null && Mca.isFree(npc)
                && npc.hasLineOfSight(player))) {
            if (nearest == null || npc.distanceTo(player) < nearest.distanceTo(player)) {
                nearest = npc;
            }
        }
        if (nearest == null) {
            return false;
        }
        VillagerEntityMCA npc = nearest;
        BUSY.put(player, player.level().getGameTime() + 200);
        npc.getLookControl().setLookAt(player);
        Gas.later(npc, 12, () -> {
            npc.getLookControl().setLookAt(player);
            Mca.say(npc, player, "react." + what + "." + (1 + npc.getRandom().nextInt(3)));
            if (what.equals("brave") || what.equals("level")) {
                npc.getJumpControl().jump();
            }
        });
        return true;
    }

    /** Everybody near runs, and one of them screams. */
    static void explosion(ServerLevel level, Vec3 at) {
        if (!Config.REMARKS.get()) {
            return;
        }
        boolean said = false;
        for (VillagerEntityMCA npc : level.getEntitiesOfClass(VillagerEntityMCA.class, net.minecraft.world.phys.AABB.ofSize(at, 32, 16, 32), npc -> Scenes.of(npc) == null && Mca.isFree(npc))) {
            Everyday.flee(npc, at);
            if (!said && mayAnswer(npc)) {
                said = true;
                BUSY.put(npc, level.getGameTime() + 200);
                near(npc, 16, "react.boom.");
            }
        }
    }

    private static boolean near(VillagerEntityMCA npc, double far, String what) {
        boolean heard = false;
        String line = what + (1 + npc.getRandom().nextInt(3));
        for (ServerPlayer player : Mca.level(npc).players()) {
            if (!player.isSpectator() && player.distanceTo(npc) < far) {
                Mca.say(npc, player, line);
                heard = true;
            }
        }
        return heard;
    }

    /** Neither a toilet nor water anywhere near. */
    static void holds(VillagerEntityMCA npc) {
        if (Config.REMARKS.get() && mayAnswer(npc) && near(npc, 8, "toilet.hold.")) {
            BUSY.put(npc, npc.level().getGameTime() + 1200);
        }
    }

    static void relieved(VillagerEntityMCA npc) {
        if (Config.REMARKS.get()) {
            near(npc, 8, "toilet.done.");
        }
    }

    /** Somebody comes too close while they are on the toilet. */
    static boolean disturbed(VillagerEntityMCA npc) {
        return Config.REMARKS.get() && near(npc, 4, "toilet.privacy.");
    }

    @Nullable
    private static LivingEntity enemy(VillagerEntityMCA npc) {
        List<LivingEntity> near = npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(18), other -> other.isAlive()
                && (other instanceof AbstractIllager || other.getType().is(BANDITS) || other.getType().is(PILLAGERS)) && npc.hasLineOfSight(other));
        return near.isEmpty() ? null : near.get(0);
    }

    private static boolean isStranger(LivingEntity other) {
        if (other instanceof Player || other instanceof VillagerEntityMCA) {
            return false;
        }
        var id = ForgeRegistries.ENTITY_TYPES.getKey(other.getType());
        return other instanceof AbstractPiglin || id != null && PEOPLES.contains(id.getNamespace());
    }

    @Nullable
    private static String armor(ServerPlayer player) {
        int fine = 0;
        int gold = 0;
        int pieces = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (player.getItemBySlot(slot).getItem() instanceof ArmorItem armor) {
                pieces++;
                fine += armor.getMaterial() == ArmorMaterials.DIAMOND || armor.getMaterial() == ArmorMaterials.NETHERITE || armor.getDefense() >= (slot == EquipmentSlot.CHEST ? 8 : slot == EquipmentSlot.LEGS ? 6 : 3) ? 1 : 0;
                gold += armor.getMaterial() == ArmorMaterials.GOLD ? 1 : 0;
            }
        }
        return fine >= 3 ? "hero" : gold >= 3 ? "gold" : pieces == 4 ? "armor" : null;
    }

    // ---- other mods of the pack; without them there is nothing to say ------------------------------------------------

    /** The worst stage of everything they wear: 1 is clean, 2 to 5 are dirty. */
    private static int dirt(ServerPlayer player) {
        if (!ModList.get().isLoaded("realisticlife")) {
            return 0;
        }
        try {
            Object life = Class.forName("com.realisticlife.life.PlayerLife").getMethod("get", Player.class).invoke(null, player);
            if (life == null || !(life.getClass().getMethod("clothing").invoke(life) instanceof IItemHandler clothes)) {
                return 0;
            }
            Class<?> dirt = Class.forName("com.realisticlife.clothing.Contamination");
            int worst = 0;
            for (int i = 0; i < 2; i++) { // shirt and trousers: what is below cannot be seen
                ItemStack stack = clothes.getStackInSlot(i);
                if (!stack.isEmpty() && (boolean) dirt.getMethod("isDirty", ItemStack.class).invoke(null, stack)) {
                    worst = Math.max(worst, (int) dirt.getMethod("stage", ItemStack.class).invoke(null, stack));
                }
            }
            return worst;
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    @Nullable
    private static String sky(MinecraftServer server) {
        if (!ModList.get().isLoaded("collidingplanets")) {
            return null;
        }
        try {
            Object data = Class.forName("com.collidingplanets.server.SkyData").getMethod("get", MinecraftServer.class).invoke(null, server);
            if ((boolean) data.getClass().getMethod("isFinaleRunning").invoke(data)) {
                return "FINALE";
            }
            for (Object each : (List<?>) data.getClass().getMethod("active").invoke(data)) {
                return each.getClass().getMethod("event").invoke(each).toString();
            }
        } catch (ReflectiveOperationException e) {
            return null;
        }
        return null;
    }
}
