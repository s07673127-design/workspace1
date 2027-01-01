package com.bandits;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Dwarf bandits (the skeleton dwarfs of Dwarf's Tyranny) live in dark caves. The king stays where his own mod puts him. */
public final class CaveSpawns {
    private record Gang(int weight, int least, int most) {}

    private static final Map<String, Gang> GANGS = new LinkedHashMap<>();
    private static final String FROM_CAVE = "bandits_from_cave";
    private static final String LAST_SHOUT = "bandits_last_shout";
    /** The dwarfs never vanish on their own and the mob limit of the game does not count them, so this mod does both. */
    static final int MOST_NEARBY = 5;
    private static final int FAR = 80;

    static {
        GANGS.put("villager", new Gang(16, 1, 3));
        GANGS.put("guard", new Gang(14, 1, 2));
        GANGS.put("blacksmith", new Gang(5, 1, 1));
        GANGS.put("jeweler", new Gang(5, 1, 1));
        GANGS.put("innkeeper", new Gang(3, 1, 1));
    }

    public static final Codec<CaveModifier> CODEC = Codec.unit(new CaveModifier());

    private CaveSpawns() {}

    public static final class CaveModifier implements BiomeModifier {
        @Override
        public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
            if (phase != Phase.ADD || !biome.is(BiomeTags.IS_OVERWORLD) || biome.is(Biomes.DEEP_DARK) || biome.is(Biomes.MUSHROOM_FIELDS)) {
                return;
            }
            GANGS.forEach((kind, gang) -> {
                EntityType<?> type = type(kind);
                if (type != null) {
                    builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(type, gang.weight, gang.least, gang.most));
                }
            });
        }

        @Override
        public Codec<? extends BiomeModifier> codec() {
            return CODEC;
        }
    }

    private static EntityType<?> type(String kind) {
        ResourceLocation id = new ResourceLocation("dwarfs_tyranny", "skeleton_dwarf_" + kind);
        return ForgeRegistries.ENTITY_TYPES.containsKey(id) ? ForgeRegistries.ENTITY_TYPES.getValue(id) : null;
    }

    public static boolean isDwarfBandit(Entity entity) {
        ResourceLocation id = EntityType.getKey(entity.getType());
        return id.getNamespace().equals("dwarfs_tyranny") && id.getPath().startsWith("skeleton_dwarf_");
    }

    @SuppressWarnings("unchecked")
    public static void placements(SpawnPlacementRegisterEvent event) {
        for (String kind : GANGS.keySet()) {
            EntityType<?> type = type(kind);
            if (type != null) {
                event.register((EntityType<Mob>) type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CaveSpawns::canSpawn,
                        SpawnPlacementRegisterEvent.Operation.REPLACE);
            }
        }
    }

    static boolean canSpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason != MobSpawnType.NATURAL) {
            return true;
        }
        return inDarkCave(level, pos, random) && Mob.checkMobSpawnRules(type, level, reason, pos, random)
                && level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(48), CaveSpawns::isDwarfBandit).size() < MOST_NEARBY;
    }

    static boolean inDarkCave(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        return pos.getY() < level.getSeaLevel() - 8 && !level.canSeeSky(pos) && Monster.isDarkEnoughToSpawn(level, pos, random);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && isDwarfBandit(event.getEntity())) {
            event.getEntity().getPersistentData().putBoolean(FROM_CAVE, true);
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.tickCount % 60 == 0 && mob.level() instanceof ServerLevel level && isDwarfBandit(mob)
                && mob.getPersistentData().getBoolean(FROM_CAVE) && !mob.hasCustomName() && !mob.isPassenger()
                && level.getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), FAR, false) == null) {
            mob.discard();
        }
    }

    /** The barrel of a bomber hurts everybody near it, but leaves the cave and the houses whole, like the creepers of this modpack. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        Entity source = event.getExplosion().getDirectSourceEntity();
        if (source != null && isDwarfBandit(source)) {
            event.getAffectedBlocks().clear();
        }
    }

    /** They shout when they see somebody to rob, at most every ten seconds. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() != null && event.getEntity() instanceof Mob mob && !mob.level().isClientSide() && mob.getTarget() != event.getNewTarget()
                && isDwarfBandit(mob)) {
            long now = mob.level().getGameTime();
            long last = mob.getPersistentData().getLong(LAST_SHOUT);
            if (last == 0 || now - last > 200) {
                mob.getPersistentData().putLong(LAST_SHOUT, now);
                mob.playSound(Bandits.DWARF_SHOUT.get(), 1.0F, 0.95F + mob.getRandom().nextFloat() * 0.1F);
            }
        }
    }
}
