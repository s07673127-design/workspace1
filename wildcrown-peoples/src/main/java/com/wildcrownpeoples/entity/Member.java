package com.wildcrownpeoples.entity;

import com.wildcrownpeoples.Config;
import com.wildcrownpeoples.People;
import com.wildcrownpeoples.Talk;
import com.wildcrownpeoples.WildcrownPeoples;
import com.wildcrownpeoples.quest.Quests;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One of the desert raiders, samurai or elves. Groups share an id; each has one leader. */
public class Member extends PathfinderMob implements RangedAttackMob {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Member.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LEADER = SynchedEntityData.defineId(Member.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARCHER = SynchedEntityData.defineId(Member.class, EntityDataSerializers.BOOLEAN);
    public static final double GROUP_REACH = 64.0;
    private static final String[][] NAMES = {
            {"Rashid", "Khalid", "Samir", "Faruq", "Idris", "Jamal", "Nasir", "Tariq"},
            {"Kenshin", "Takeda", "Nobuo", "Hideaki", "Masaru", "Shingen", "Tadashi", "Yoritomo"},
            {"Elarion", "Faelar", "Sylwen", "Thalion", "Aerin", "Lúthan", "Ithiel", "Nimriel"}};

    private UUID group = UUID.randomUUID();
    /** Players who paid, and the game time until which that counts. */
    private final Map<UUID, Long> peace = new HashMap<>();
    private final TollGoal toll;
    private int calm;

    public Member(EntityType<? extends Member> type, Level level) {
        super(type, level);
        toll = new TollGoal(this);
        xpReward = 5;
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setCanPickUpLoot(false);
        if (!level.isClientSide) {
            goals();
        }
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3.0).add(Attributes.ARMOR, 4.0).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    public People people() {
        return WildcrownPeoples.people(getType());
    }

    private void goals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 50, 16.0F) {
            @Override
            public boolean canUse() {
                return isArcher() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true) {
            @Override
            public boolean canUse() {
                return !isArcher() && super.canUse();
            }
        });
        goalSelector.addGoal(3, toll);
        goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        goalSelector.addGoal(5, new StayWithLeaderGoal(this));
        goalSelector.addGoal(6, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Member.class, 6.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LOOK, 1);
        entityData.define(LEADER, false);
        entityData.define(ARCHER, false);
    }

    // The group

    public UUID group() {
        return group;
    }

    public void join(UUID id) {
        group = id;
    }

    public boolean isLeader() {
        return entityData.get(LEADER);
    }

    public boolean isArcher() {
        return entityData.get(ARCHER);
    }

    public int look() {
        return entityData.get(LOOK);
    }

    public List<Member> others() {
        return level().getEntitiesOfClass(Member.class, getBoundingBox().inflate(GROUP_REACH),
                other -> other != this && other.isAlive() && other.group.equals(group));
    }

    @Nullable
    public Member leader() {
        if (isLeader()) {
            return this;
        }
        for (Member other : others()) {
            if (other.isLeader()) {
                return other;
            }
        }
        return null;
    }

    public void makeLeader() {
        entityData.set(LEADER, true);
        entityData.set(ARCHER, false);
        entityData.set(LOOK, 0);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(45.0);
        setHealth(45.0F);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4.0);
        String[] names = NAMES[people().ordinal()];
        setCustomName(Component.translatable("entity.wildcrownpeoples." + people().id() + ".leader", names[random.nextInt(names.length)]));
        arm();
    }

    public boolean hasPeaceWith(Player player) {
        Long until = peace.get(player.getUUID());
        return until != null && until > level().getGameTime();
    }

    public void makePeace(Player player, long ticks) {
        long until = level().getGameTime() + ticks;
        keepPeace(player.getUUID(), until);
        others().forEach(other -> other.keepPeace(player.getUUID(), until));
    }

    private void keepPeace(UUID player, long until) {
        peace.put(player, until);
        if (getTarget() != null && getTarget().getUUID().equals(player)) {
            setTarget(null);
        }
        if (getLastHurtByMob() != null && getLastHurtByMob().getUUID().equals(player)) {
            setLastHurtByMob(null);
        }
    }

    /** The whole group attacks. */
    public void attackTogether(LivingEntity enemy) {
        enrage(enemy);
        others().forEach(other -> other.enrage(enemy));
    }

    private void enrage(LivingEntity enemy) {
        peace.remove(enemy.getUUID());
        calm = 600;
        if (getTarget() == null || !getTarget().isAlive()) {
            setTarget(enemy);
        }
    }

    public TollGoal toll() {
        return toll;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof Member other && other.group.equals(group)) {
            return false;
        }
        return !(target instanceof Player && level().getDifficulty() == Difficulty.PEACEFUL) && super.canAttack(target);
    }

    @Override
    public boolean isAlliedTo(net.minecraft.world.entity.Entity other) {
        return other instanceof Member member && member.group.equals(group) || super.isAlliedTo(other);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof LivingEntity enemy && enemy != this
                && !(enemy instanceof Member member && member.group.equals(group))
                && !(enemy instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            attackTogether(enemy);
        }
        return hurt;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !canAttack(target) || distanceToSqr(target) > 48 * 48
                || !getSensing().hasLineOfSight(target) && --calm <= 0)) {
            setTarget(null);
        }
    }

    @Override
    public void die(DamageSource source) {
        // Somebody else leads from now on.
        if (!level().isClientSide && isLeader()) {
            others().stream().findFirst().ifPresent(Member::makeLeader);
        }
        super.die(source);
    }

    // Talking

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || getTarget() != null) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server) {
            getLookControl().setLookAt(player);
            getNavigation().stop();
            if (people() == People.ELF) {
                Quests.talk(server, this);
            } else {
                Member leader = leader();
                if (leader != null && hasPeaceWith(player)) {
                    Talk.say(server, this, "peace");
                } else if (leader != null) {
                    leader.toll.ask(server);
                }
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // Weapons

    private static ItemStack item(String id, Item otherwise) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return new ItemStack(item == null || item == Items.AIR ? otherwise : item);
    }

    public void arm() {
        ItemStack weapon = isArcher() ? new ItemStack(Items.BOW) : switch (people()) {
            case RAIDER -> item(isLeader() ? "hundred_years_war:gold_scimitar" : "hundred_years_war:iron_scimitar", Items.IRON_SWORD);
            case SAMURAI -> item("hundred_years_war:japanese_katana", Items.IRON_SWORD);
            case ELF -> new ItemStack(isLeader() ? Items.STICK : Items.IRON_SWORD);
        };
        setItemSlot(EquipmentSlot.MAINHAND, weapon);
        setDropChance(EquipmentSlot.MAINHAND, 0.05F);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        ItemStack arrows = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, arrows, power);
        double x = target.getX() - getX();
        double y = target.getY(0.3333) - arrow.getY();
        double z = target.getZ() - getZ();
        arrow.shoot(x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6F, 8.0F);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F);
        swing(InteractionHand.MAIN_HAND);
        level().addFreshEntity(arrow);
    }

    // Life

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        entityData.set(LOOK, 1 + random.nextInt(people().looks - 1));
        entityData.set(ARCHER, random.nextInt(people() == People.ELF ? 2 : 3) == 0);
        arm();
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) {
            // Single ones join a group of their people nearby, the first one leads it.
            Member near = level.getEntitiesOfClass(Member.class, getBoundingBox().inflate(16), other -> other != this && other.people() == people())
                    .stream().findFirst().orElse(null);
            if (near == null) {
                makeLeader();
            } else {
                group = near.group;
            }
            setPersistenceRequired();
        }
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return people() != People.ELF && distance > 128 * 128;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putUUID("Group", group);
        tag.putBoolean("Leader", isLeader());
        tag.putBoolean("Archer", isArcher());
        tag.putInt("Look", look());
        ListTag list = new ListTag();
        peace.forEach((player, until) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", player);
            entry.putLong("Until", until);
            list.add(entry);
        });
        tag.put("Peace", list);
        if (hasRestriction()) {
            tag.putLong("Home", getRestrictCenter().asLong());
            tag.putFloat("HomeRadius", getRestrictRadius());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Group")) {
            group = tag.getUUID("Group");
        }
        entityData.set(LEADER, tag.getBoolean("Leader"));
        entityData.set(ARCHER, tag.getBoolean("Archer"));
        entityData.set(LOOK, Mth.clamp(tag.getInt("Look"), 0, people().looks - 1));
        peace.clear();
        for (var entry : tag.getList("Peace", 10)) {
            peace.put(((CompoundTag) entry).getUUID("Player"), ((CompoundTag) entry).getLong("Until"));
        }
        if (tag.contains("Home")) {
            restrictTo(net.minecraft.core.BlockPos.of(tag.getLong("Home")), (int) tag.getFloat("HomeRadius"));
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    /** How long a paid group keeps its word. */
    public static long peaceTicks() {
        return Config.PEACE_DAYS.get() * 24000L;
    }
}
