package com.deadlywildlife.entity;

import com.deadlywildlife.Config;
import com.deadlywildlife.DeadlyWildlife;
import com.deadlywildlife.Species;
import com.deadlywildlife.entity.goal.AnimalGoals;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** All 50 animals; what makes them different is their {@link Species}. */
public class DeadlyAnimal extends PathfinderMob implements FlyingAnimal {
    public static final int IDLE = 0;
    /** Warns: the cobra opens its hood, the scorpion lifts its tail, the bear stands up. */
    public static final int THREAT = 1;
    /** Lies in wait. */
    public static final int HIDDEN = 2;
    /** Holds a victim. */
    public static final int HOLD = 3;
    public static final int SNEAK = 4;
    public static final int CHARGE = 5;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(DeadlyAnimal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(DeadlyAnimal.class, EntityDataSerializers.BOOLEAN);

    @Nullable private Species species;

    // Server side.
    @Nullable private LivingEntity held;
    private int holdTicks;
    private int holdCooldown;
    private float hurtWhileHolding;
    private int fleeTicks;
    private int retreatTicks;
    private int touchCooldown;
    private int shockCooldown;
    private int inkCooldown;
    private int hungerCooldown;
    private int dyingTicks = -1;
    private int strikes;
    private boolean ambushing;

    // Client side: how far each pose is, 0 to 1.
    private final float[] pose = new float[6];
    private final float[] poseBefore = new float[6];

    public DeadlyAnimal(EntityType<? extends DeadlyAnimal> type, Level level) {
        super(type, level);
        Species kind = species();
        xpReward = 3 + (int) (kind.health / 10);
        hungerCooldown = random.nextInt(1200);
        switch (kind.move) {
            case "swim" -> {
                moveControl = new SmoothSwimmingMoveControl(this, 85, 10, .45F, .1F, !kind.has("benthic"));
                lookControl = new SmoothSwimmingLookControl(this, 10);
                setPathfindingMalus(BlockPathTypes.WATER, 0);
            }
            case "amphibious" -> {
                moveControl = new SmoothSwimmingMoveControl(this, 85, 20, .45F, 1, false);
                setPathfindingMalus(BlockPathTypes.WATER, 0);
                setPathfindingMalus(BlockPathTypes.WATER_BORDER, 0);
            }
            case "fly" -> {
                moveControl = new FlyingMoveControl(this, 20, true);
                setPathfindingMalus(BlockPathTypes.WATER, -1);
                setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1);
            }
            case "amphibious_land" -> setPathfindingMalus(BlockPathTypes.WATER, 0);
            default -> {
            }
        }
        setMaxUpStep(kind.width > .8F ? 1 : .6F);
    }

    /** Asked for by the constructor of Mob already, therefore looked up on demand. */
    public Species species() {
        if (species == null) {
            species = DeadlyWildlife.species(getType());
        }
        return species;
    }

    public static AttributeSupplier.Builder attributes(Species species) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, species.health).add(Attributes.ATTACK_DAMAGE, Math.max(1, species.damage))
                .add(Attributes.ARMOR, species.armor).add(Attributes.MOVEMENT_SPEED, species.speed).add(Attributes.FLYING_SPEED, species.speed)
                .add(Attributes.FOLLOW_RANGE, species.has("endless") ? 48 : Math.max(20, species.radius + 8))
                .add(Attributes.ATTACK_KNOCKBACK, species.has("charges") ? 1.6 : 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, species.has("fearless") ? .7 : species.health >= 60 ? .8 : 0);
    }

    // Spawning

    public static boolean canAppear(EntityType<DeadlyAnimal> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        Species species = DeadlyWildlife.species(type);
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) {
            return true;
        }
        if (Config.DISABLED.get().contains(species.id) || random.nextDouble() >= Config.SPAWN_CHANCE.get()) {
            return false;
        }
        if (species.swims()) {
            return pos.getY() > level.getSeaLevel() - 32 && level.getFluidState(pos).is(FluidTags.WATER);
        }
        // Only under the open sky, not in caves. Animals of the night are rare by day.
        return level.getBrightness(LightLayer.SKY, pos) > 7 && (!species.has("night") || level.getLevel().isNight() || random.nextInt(4) == 0);
    }

    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return species().swims() ? level.isUnobstructed(this) : super.checkSpawnObstruction(level);
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 9;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    // Moving

    @Override
    protected PathNavigation createNavigation(Level level) {
        return switch (species().move) {
            case "swim", "drift" -> new WaterBoundPathNavigation(this, level);
            case "amphibious" -> new AmphibiousPathNavigation(this, level);
            case "climb" -> new ClimbNavigation(this, level);
            case "fly" -> {
                FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
                navigation.setCanOpenDoors(false);
                navigation.setCanFloat(true);
                navigation.setCanPassDoors(true);
                yield navigation;
            }
            default -> super.createNavigation(level);
        };
    }

    @Override
    public void travel(Vec3 input) {
        if (held != null) {
            input = Vec3.ZERO;
        }
        String move = species().move;
        if (move.equals("drift")) {
            drift();
        } else if (isEffectiveAi() && isInWater() && (move.equals("swim") || move.equals("amphibious"))) {
            moveRelative(getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(.9));
            if (species().has("benthic") && getTarget() == null) {
                setDeltaMovement(getDeltaMovement().add(0, -.01, 0));
            }
        } else {
            super.travel(input);
        }
    }

    /** The man o' war has no way to swim: wind and waves carry it along the surface. */
    private void drift() {
        if (isEffectiveAi() && isInWater()) {
            boolean surface = !level().getFluidState(blockPosition().above()).is(FluidTags.WATER);
            double angle = (level().getGameTime() + getId() * 911L) / 1600.0;
            double up = surface ? (getFluidHeight(FluidTags.WATER) > .55 ? .01 : -.01) : .035;
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x * .9 + Math.cos(angle) * .0022, v.y * .8 + up * .4, v.z * .9 + Math.sin(angle) * .0022);
            move(MoverType.SELF, getDeltaMovement());
        } else {
            super.travel(Vec3.ZERO);
        }
    }

    @Override
    protected float getFlyingSpeed() {
        return species().flies() ? (species().has("swoops") ? .05F : .03F) : super.getFlyingSpeed();
    }

    @Override
    public boolean isFlying() {
        return species().flies() && !onGround();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !species().flies() && !species().move.equals("climb") && super.causeFallDamage(distance - (species().move.equals("hop") ? 4 : 0), multiplier, source);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (!species().flies()) {
            super.checkFallDamage(y, onGround, state, pos);
        }
    }

    @Override
    public boolean onClimbable() {
        return entityData.get(CLIMBING) || !species().move.equals("climb") && super.onClimbable();
    }

    @Override
    public boolean isPushedByFluid() {
        return !species().swims() && !species().move.equals("amphibious");
    }

    @Override
    public boolean canBreatheUnderwater() {
        return species().swims() || species().move.equals("amphibious");
    }

    @Override
    public MobType getMobType() {
        String shape = species().shape;
        return shape.equals("arachnid") || shape.equals("insect") || shape.equals("centipede") ? MobType.ARTHROPOD : species().swims() ? MobType.WATER : MobType.UNDEFINED;
    }

    @Override
    public int getMaxHeadXRot() {
        return species().swims() ? 1 : 30;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return size.height * .75F;
    }

    // Behaviour

    @Override
    protected void registerGoals() {
        AnimalGoals.register(this, goalSelector, targetSelector);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, IDLE);
        entityData.define(CLIMBING, false);
    }

    public int state() {
        return entityData.get(STATE);
    }

    public void state(int state) {
        entityData.set(STATE, state);
    }

    public boolean isFleeing() {
        return fleeTicks > 0;
    }

    public void flee(int ticks) {
        fleeTicks = ticks;
    }

    public boolean isRetreating() {
        return retreatTicks > 0;
    }

    public boolean isHolding() {
        return held != null;
    }

    public boolean isHungry() {
        return hungerCooldown <= 0 && Config.HUNTING.get();
    }

    public boolean isAmbushing() {
        return ambushing;
    }

    public void ambushing(boolean waits) {
        ambushing = waits;
        state(waits ? HIDDEN : IDLE);
    }

    /** Animals of the night leave players alone by day unless it is dark. */
    public boolean isActive() {
        return !species().has("night") || level().isNight() || level().getMaxLocalRawBrightness(blockPosition()) < 8;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return target.getType() != getType() && super.canAttack(target);
    }

    public void say(String event) {
        playSound(DeadlyWildlife.voice(species(), event), getSoundVolume(), getVoicePitch());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            int now = state();
            for (int i = 1; i < pose.length; i++) {
                poseBefore[i] = pose[i];
                pose[i] = Mth.approach(pose[i], now == i ? 1 : 0, i == HIDDEN ? .05F : .15F);
            }
            return;
        }
        fleeTicks--;
        retreatTicks--;
        touchCooldown--;
        shockCooldown--;
        inkCooldown--;
        holdCooldown--;
        hungerCooldown--;
        if (species().move.equals("climb")) {
            entityData.set(CLIMBING, horizontalCollision);
        }
        if (species().flies()) {
            if (!onGround() && getDeltaMovement().y < 0) {
                setDeltaMovement(getDeltaMovement().multiply(1, .6, 1));
            }
        } else if (species().move.equals("hop") && onGround() && !isInWater() && getDeltaMovement().horizontalDistanceSqr() > .0004 && random.nextInt(3) == 0) {
            setDeltaMovement(getDeltaMovement().multiply(2.2, 0, 2.2).add(0, .3, 0));
            hasImpulse = true;
        }
        if (species().swims() && !species().has("airbreather") && !isInWaterOrBubble() && onGround() && tickCount % 20 == 0) {
            if (random.nextInt(2) == 0 && !species().has("benthic")) {
                setDeltaMovement((random.nextFloat() - .5) * .3, .35, (random.nextFloat() - .5) * .3);
            }
            if (tickCount % 80 == 0) {
                hurt(damageSources().dryOut(), 2);
            }
        }
        if (dyingTicks > 0 && --dyingTicks == 0) {
            hurt(damageSources().generic(), 1000);
        }
        if (state() == HIDDEN && (getTarget() != null || !ambushing)) {
            state(IDLE);
        }
        if (state() == SNEAK && getTarget() == null) {
            state(IDLE);
        }
        if (species().has("toxic") && touchCooldown <= 0 && tickCount % 5 == 0) {
            touch();
        }
        if (species().has("shock") && shockCooldown <= 0 && isInWater() && getTarget() != null && distanceToSqr(getTarget()) < 25) {
            shock();
        }
        hold();
    }

    /** Poison on the skin or tentacles: everybody who touches it gets it. The tentacles of the man o' war hang down three blocks. */
    private void touch() {
        AABB box = getBoundingBox().inflate(.2);
        if (species().has("surface")) {
            box = box.expandTowards(0, -3, 0);
        }
        for (LivingEntity other : level().getEntitiesOfClass(LivingEntity.class, box, other -> other != this && other.isAlive() && !isSafe(other))) {
            if (species().has("surface")) {
                other.hurt(damageSources().mobAttack(this), damage());
            }
            poison(other, 1);
            touchCooldown = 40;
        }
    }

    /** The eel discharges: everybody in the water around it is hit, water carries the current. */
    private void shock() {
        shockCooldown = 70;
        say("attack");
        playSound(SoundEvents.BEE_STING, 1, .5F);
        for (LivingEntity other : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6),
                other -> other != this && other.isInWater() && other.getType() != getType() && !isSafe(other))) {
            if (other.hurt(DeadlyWildlife.damage(level(), DeadlyWildlife.SHOCK_DAMAGE, this), (float) (9 - distanceTo(other)) * Config.DAMAGE.get().floatValue())) {
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3), this);
                particles(ParticleTypes.ELECTRIC_SPARK, other, 14);
            }
        }
        particles(ParticleTypes.ELECTRIC_SPARK, this, 40);
    }

    private void particles(ParticleOptions kind, Entity at, int count) {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(kind, at.getX(), at.getY(.5), at.getZ(), count, at.getBbWidth() * .6, at.getBbHeight() * .4, at.getBbWidth() * .6, .08);
        }
    }

    private static boolean isSafe(LivingEntity other) {
        return other instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    private float damage() {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * Config.DAMAGE.get().floatValue();
    }

    /** Whether its venom works on the other one: not on its own kind, and hardly anything harms a honey badger. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (DeadlyWildlife.VENOMS.values().stream().anyMatch(venom -> venom.get() == effect.getEffect()) || effect.getEffect() == MobEffects.POISON) {
            return !species().has("immune") && species().venom.stream().noneMatch(venom -> DeadlyWildlife.VENOMS.get(venom.effect).get() == effect.getEffect());
        }
        return super.canBeAffected(effect);
    }

    public void poison(LivingEntity victim, double share) {
        double time = share * Config.VENOM_TIME.get() * switch (level().getDifficulty()) {
            case PEACEFUL -> 0;
            case EASY -> .5;
            case NORMAL -> .8;
            case HARD -> 1;
        };
        for (Species.Venom venom : species().venom) {
            int ticks = (int) (venom.seconds * 20 * time);
            if (ticks > 0) {
                victim.addEffect(new MobEffectInstance(DeadlyWildlife.VENOMS.get(venom.effect).get(), ticks, venom.level), this);
            }
        }
    }

    // Attacking

    @Override
    public boolean doHurtTarget(Entity target) {
        float damage = damage();
        boolean behind = target instanceof LivingEntity living && living.getViewVector(1).dot(position().subtract(target.position()).normalize()) < -.2;
        if (species().has("skull_bite") && behind) {
            damage *= 1.7F;
        } else if (species().has("stalks") && state() == SNEAK) {
            damage *= 1.4F;
        }
        if (state() == CHARGE) {
            damage *= 1.4F;
        }
        swing(getUsedItemHand(), true);
        say("attack");
        if (!target.hurt(damageSources().mobAttack(this), damage)) {
            return false;
        }
        strikes++;
        if (state() == SNEAK) {
            state(IDLE);
        }
        double push = getAttributeValue(Attributes.ATTACK_KNOCKBACK) * (state() == CHARGE ? 1.4 : .5);
        if (!(target instanceof LivingEntity victim)) {
            return true;
        }
        if (push > 0) {
            victim.knockback(push, Mth.sin(getYRot() * Mth.DEG_TO_RAD), -Mth.cos(getYRot() * Mth.DEG_TO_RAD));
            if (state() == CHARGE) {
                victim.push(0, .45, 0);
                victim.hurtMarked = true;
            }
        }
        doEnchantDamageEffects(this, victim);
        poison(victim, 1);
        special(victim);
        if (!victim.isAlive() && !(victim instanceof Player)) {
            // Fed: it leaves other animals alone for a few minutes.
            hungerCooldown = 3600;
            heal(6);
        }
        return true;
    }

    private void special(LivingEntity victim) {
        Species kind = species();
        if (kind.has("bone_crush")) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                    victim.getItemBySlot(slot).hurtAndBreak(6, victim, wearer -> wearer.broadcastBreakEvent(slot));
                }
            }
        }
        if (kind.has("shield_breaker") && victim instanceof Player player) {
            player.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD, 100);
            player.stopUsingItem();
        }
        if (kind.has("web")) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), this);
        }
        if (kind.has("tail_whip") && strikes % 3 == 0) {
            for (LivingEntity other : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.6), other -> other != this && !isSafe(other))) {
                other.knockback(1.2, getX() - other.getX(), getZ() - other.getZ());
                other.hurtMarked = true;
            }
        }
        if (kind.has("drags") && victim.isInWater()) {
            victim.setDeltaMovement(victim.getDeltaMovement().add(0, -.55, 0));
            victim.hurtMarked = true;
        }
        if (kind.has("swoops")) {
            retreatTicks = 50;
        }
        if (kind.has("steals") && Config.STEALING.get() && victim instanceof ServerPlayer player && getMainHandItem().isEmpty()) {
            steal(player);
        }
        if (kind.has("stings_once") && dyingTicks < 0) {
            // A bee leaves its sting in the skin and dies of it.
            dyingTicks = 100;
        }
        boolean grabs = kind.has("constrict") || kind.has("death_roll") || kind.has("latch");
        if (grabs && held == null && holdCooldown <= 0 && victim.isAlive() && victim.getBbWidth() <= 1.5F && random.nextInt(3) > 0) {
            held = victim;
            holdTicks = kind.has("latch") ? 60 : kind.has("death_roll") ? 80 : 120;
            hurtWhileHolding = 0;
            state(HOLD);
        }
    }

    private void steal(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (stack.isEdible()) {
                setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.split(1));
                setDropChance(EquipmentSlot.MAINHAND, 1);
                setTarget(null);
                fleeTicks = 200;
                return;
            }
        }
    }

    /** Python: squeezes. Crocodile: rolls and pulls. Gila monster: does not let go and presses more venom into the wound. */
    private void hold() {
        if (!getMainHandItem().isEmpty() && species().has("steals") && fleeTicks <= 0) {
            playSound(SoundEvents.GENERIC_EAT, .6F, 1);
            setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            heal(4);
        }
        if (held == null) {
            return;
        }
        if (!held.isAlive() || held.level() != level() || holdTicks-- <= 0 || distanceToSqr(held) > 16 || hurtWhileHolding >= 6 || isSafe(held)) {
            release();
            return;
        }
        getNavigation().stop();
        Vec3 pull = position().subtract(held.position());
        double gap = species().has("constrict") ? .15 : getBbWidth() / 2 + held.getBbWidth() / 2;
        Vec3 flat = new Vec3(pull.x, 0, pull.z);
        double length = flat.length();
        Vec3 way = length > gap ? flat.scale(Math.min(.25, length - gap) / length) : Vec3.ZERO;
        if (species().has("constrict")) {
            // The snake comes to its victim and lies around it.
            setDeltaMovement(-way.x, getDeltaMovement().y, -way.z);
            held.setDeltaMovement(0, Math.min(0, held.getDeltaMovement().y), 0);
        } else {
            held.setDeltaMovement(way.x, species().has("death_roll") && isInWater() ? -.08 : Math.min(0, held.getDeltaMovement().y), way.z);
            getLookControl().setLookAt(held);
        }
        held.hurtMarked = true;
        if (holdTicks % 10 == 0) {
            held.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6, false, false), this);
        }
        if (holdTicks % 20 == 0) {
            if (species().has("latch")) {
                held.hurt(damageSources().mobAttack(this), 1);
                poison(held, 1);
            } else {
                held.hurt(damageSources().mobAttack(this), (species().has("death_roll") ? .45F : .5F) * damage());
            }
            say(holdTicks % 40 == 0 ? "warn" : "attack");
        }
    }

    private void release() {
        held = null;
        holdCooldown = 80;
        state(IDLE);
    }

    @Override
    public boolean isPushable() {
        return held == null && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (held == null) {
            super.pushEntities();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (species().has("shock") && source.is(DeadlyWildlife.SHOCK_DAMAGE)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) {
            hurtWhileHolding += amount;
            ambushing = false;
            if (source.getDirectEntity() instanceof LivingEntity attacker && !isSafe(attacker)) {
                if (species().has("toxic") && attacker.getMainHandItem().isEmpty()) {
                    poison(attacker, .7);
                }
                if (species().has("hairs") && distanceToSqr(attacker) < 20) {
                    throwHairs();
                }
            }
            if (species().has("ink") && inkCooldown <= 0 && isInWater()) {
                ink();
            }
            if (species().is("shy") && getHealth() > getMaxHealth() * .5F && species().venom.isEmpty()) {
                fleeTicks = 100;
            }
        }
        return hurt;
    }

    /** The bird-eating spider brushes a cloud of stinging hairs off its back. */
    private void throwHairs() {
        particles(new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.BROWN_WOOL.defaultBlockState()), this, 30);
        for (LivingEntity other : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.5), other -> other != this && !isSafe(other) && other.getType() != getType())) {
            other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80), this);
            poison(other, 1);
        }
    }

    private void ink() {
        inkCooldown = 200;
        particles(ParticleTypes.SQUID_INK, this, 60);
        playSound(SoundEvents.SQUID_SQUIRT, 1, 1);
        for (Player other : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(4), other -> !isSafe(other))) {
            other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60), this);
        }
        if (species().shape.equals("octopus")) {
            fleeTicks = 100;
        }
    }

    /** Fetches its own kind to help. */
    public void callPack(LivingEntity target) {
        double range = species().has("swarm") ? 24 : 16;
        List<DeadlyAnimal> pack = level().getEntitiesOfClass(DeadlyAnimal.class, getBoundingBox().inflate(range, 8, range),
                other -> other != this && other.getType() == getType() && other.getTarget() == null && !other.isFleeing());
        pack.forEach(other -> other.setTarget(target));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = getTarget();
        super.setTarget(target);
        if (target != null && before == null && getTarget() != null && species().has("pack") && !level().isClientSide) {
            callPack(target);
        }
    }

    // Voice

    private boolean isSmall() {
        return species().width < .7F && !species().shape.equals("beast");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        // Who lies in wait is silent.
        return state() == HIDDEN || state() == SNEAK ? null : DeadlyWildlife.voice(species(), "ambient");
    }

    @Override
    public int getAmbientSoundInterval() {
        return species().voice.startsWith("buzz") ? 30 : isSmall() ? 260 : 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DeadlyWildlife.voice(species(), "hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DeadlyWildlife.voice(species(), "death");
    }

    @Override
    protected float getSoundVolume() {
        return isSmall() ? .5F : species().health >= 60 ? 1.4F : .9F;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (species().shape.equals("beast") && !isSmall() && state() != SNEAK) {
            super.playStepSound(pos, state);
        }
    }

    // For the model

    public float pose(int state, float partialTick) {
        return Mth.lerp(partialTick, poseBefore[state], pose[state]);
    }
}
