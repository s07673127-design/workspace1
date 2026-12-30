package com.livingvillages.work;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.golem.GolemCare;
import com.livingvillages.village.Damage;
import com.livingvillages.village.Finding;
import com.livingvillages.village.Village;
import com.livingvillages.village.VillageData;
import com.livingvillages.work.jobs.BuilderJob;
import com.livingvillages.work.jobs.FishingJob;
import com.livingvillages.work.jobs.GardenJob;
import com.livingvillages.work.jobs.GolemRepairJob;
import com.livingvillages.work.jobs.HealingJob;
import com.livingvillages.work.jobs.PatrolJob;
import com.livingvillages.work.jobs.RoadJob;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;

/** Decides whether there is something useful to do for a villager who asks. */
public final class JobOffice {
    private JobOffice() {
    }

    @Nullable
    static Job find(Villager villager) {
        ServerLevel level = (ServerLevel) villager.level();
        ResourceLocation profession = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
        boolean guard = VillageConfig.employs(Role.GUARD, profession);
        boolean onDuty = guard && VillageConfig.PATROLS.get() && WorkerRules.isPatrolTime(level);
        if (onDuty ? !WorkerRules.mayGoOn(villager, true) : !WorkerRules.mayStart(villager)) {
            return null;
        }
        Village village = VillageData.get(level).at(villager.blockPosition(), 16);
        if (village == null) {
            return null;
        }
        if (onDuty && village.hasRoomFor(true) && PatrolJob.isOnShift(villager, village, level)) {
            return new PatrolJob(village, villager);
        }
        if (level.isRaided(villager.blockPosition())) {
            return null;
        }
        if (village.hasRoomFor(true)) {
            if (VillageConfig.employs(Role.HEALER, profession) && HealingJob.treatmentsLeft(villager, level) > 0) {
                LivingEntity patient = HealingJob.findPatient(villager, village, level);
                if (patient != null) {
                    return new HealingJob(village, villager, patient);
                }
            }
            if (VillageConfig.GOLEM_REPAIR.get() && VillageConfig.employs(Role.SMITH, profession)) {
                IronGolem golem = GolemCare.findDamaged(villager, level);
                if (golem != null && GolemRepairJob.hasIron(village, villager, level)) {
                    return new GolemRepairJob(village, villager, golem);
                }
            }
        }
        if (!WorkerRules.isWorkingTime(level) || !village.hasRoomFor(false)) {
            return null;
        }
        long now = level.getGameTime();
        if (VillageConfig.GARDENING.get() && VillageConfig.employs(Role.GARDENER, profession)
                && (village.hasFinding(Finding.EMPTY_FARMLAND) || village.hasFinding(Finding.WEED))) {
            return new GardenJob(village, villager);
        }
        if (VillageConfig.employs(Role.ROAD_WORKER, profession)
                && (VillageConfig.ROAD_REPAIR.get() && village.hasFinding(Finding.ROAD_GAP) || village.hasDamage(now, RoadJob::isMine))) {
            return new RoadJob(village, villager);
        }
        if (VillageConfig.employs(Role.BUILDER, profession) && village.supplies().blocks() > 0) {
            if (VillageConfig.STRUCTURE_REPAIR.get() && village.hasDamage(now, d -> d.kind() == Damage.Kind.STRUCTURE)) {
                return new BuilderJob(village, villager);
            }
            if (VillageConfig.WALLS.get() && !village.wall().isResting(now) && !isBuildingWall(village)) {
                return new BuilderJob(village, villager);
            }
        }
        if (VillageConfig.FISHING.get() && VillageConfig.employs(Role.FISHERMAN, profession) && FishingJob.fishLeft(villager, level) > 0) {
            FishingJob.Spot spot = FishingJob.findSpot(villager, village, level);
            if (spot != null) {
                return new FishingJob(village, villager, spot);
            }
        }
        return null;
    }

    /** One pair of hands at the wall is enough: they would only stand in each other's way. */
    private static boolean isBuildingWall(Village village) {
        return village.jobs().values().stream().anyMatch(j -> j instanceof BuilderJob b && b.isAtWall());
    }
}
