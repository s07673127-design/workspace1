package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** People notice strangers, the sky, what the player wears and whether it is clean. */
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
        return armor(player);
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
