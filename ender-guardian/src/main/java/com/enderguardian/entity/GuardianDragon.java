package com.enderguardian.entity;

import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.brain.DragonBrain;
import com.enderguardian.entity.brain.Feelings;
import com.enderguardian.voice.Emotion;
import com.enderguardian.world.PeaceEvents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

/** The Ender Dragon as a character. There is at most one; her memory is stored in the world, not in this entity. */
public final class GuardianDragon extends Mob {
    public static final float SCALE = 1.6F;
    /** Where the feet of a carried player are, seen from her own feet. */
    public static final double HOLD_FORWARD = 3.5;
    public static final double HOLD_UP = 0.5;
    private static final double NO_GROUND = Double.NEGATIVE_INFINITY;

    private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(GuardianDragon.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> EMOTION = SynchedEntityData.defineId(GuardianDragon.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(GuardianDragon.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> GROUNDED = SynchedEntityData.defineId(GuardianDragon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LOOK_TARGET = SynchedEntityData.defineId(GuardianDragon.class, EntityDataSerializers.INT);

    /** Movement of the body parts, only used by clients. */
    public final DragonMotion motion = new DragonMotion();
    private final DragonBrain brain = new DragonBrain(this);
    private final Feelings feelings = new Feelings(this);
    private Vec3 velocity = Vec3.ZERO;
    private int actionTicks;
    private int emotionTicks;
    private int lookTicks;
    @Nullable
    private Vec3 dismountAt;
    /** Right, up and forward of a carried player, seen from her feet; glides from one hold to the next. */
    private Vec3 seat = seatFor(DragonAction.NONE, 0);
    /** What she did in the last tick, and for how long; counted on both sides. */
    private DragonAction doing = DragonAction.NONE;
    private int doingTicks;

    public GuardianDragon(EntityType<? extends GuardianDragon> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        noCulling = true;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0).add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, (byte) 0);
        entityData.define(EMOTION, (byte) 0);
        entityData.define(MOOD, (byte) 0);
        entityData.define(GROUNDED, false);
        entityData.define(LOOK_TARGET, -1);
    }

    public DragonBrain brain() {
        return brain;
    }

    // ---- body language ---------------------------------------------------------------------------------------------

    public DragonAction action() {
        return DragonAction.values()[entityData.get(ACTION)];
    }

    public void act(DragonAction action, int ticks) {
        entityData.set(ACTION, (byte) action.ordinal());
        actionTicks = ticks;
    }

    public Emotion emotion() {
        return Emotion.values()[entityData.get(EMOTION)];
    }

    public void feel(Emotion emotion, int ticks) {
        entityData.set(EMOTION, (byte) emotion.ordinal());
        emotionTicks = ticks;
    }

    /** What she feels as long as nothing special happens. */
    public Emotion mood() {
        return Emotion.values()[entityData.get(MOOD)];
    }

    public void setMood(Emotion mood) {
        entityData.set(MOOD, (byte) mood.ordinal());
        if (emotionTicks <= 0) {
            entityData.set(EMOTION, (byte) mood.ordinal());
        }
    }

    public Feelings feelings() {
        return feelings;
    }

    public boolean isGrounded() {
        return entityData.get(GROUNDED);
    }

    @Nullable
    public Entity lookTarget() {
        int id = entityData.get(LOOK_TARGET);
        return id < 0 ? null : level().getEntity(id);
    }

    public void lookAt(@Nullable Entity target) {
        if (lookTicks <= 0) {
            entityData.set(LOOK_TARGET, target == null ? -1 : target.getId());
        }
    }

    /** Looks at somebody even if she is busy with something else. */
    public void lookAtFor(Entity target, int ticks) {
        entityData.set(LOOK_TARGET, target.getId());
        lookTicks = ticks;
    }

    /** Position of the middle of her face, close enough for particles, bites and sounds. */
    public Vec3 face() {
        Entity target = lookTarget();
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        DragonAction action = action();
        if (target != null && (action.isHealing() || action.isTasting() || action == DragonAction.GAZE)) {
            Vec3 neck = position().add(forward.scale(1.5)).add(0.0, 3.6, 0.0);
            Vec3 to = target.getEyePosition().subtract(neck);
            return neck.add(to.normalize().scale(Math.min(5.0, Math.max(0.0, to.length() - 0.8))));
        }
        return position().add(forward.scale(5.0)).add(0.0, 5.0, 0.0);
    }

    // ---- movement --------------------------------------------------------------------------------------------------

    public Vec3 velocity() {
        return velocity;
    }

    public void setVelocity(Vec3 velocity) {
        this.velocity = velocity;
    }

    /** Height of the ground below a point, or negative infinity above the void. */
    public double groundAt(double x, double z) {
        int height = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return height <= level().getMinBuildHeight() ? NO_GROUND : height;
    }

    /** Ground for all four feet: the highest point below the body. */
    public double standingHeight(double x, double z) {
        double height = groundAt(x, z);
        for (int side = 0; side < 4; side++) {
            height = Math.max(height, groundAt(x + (side % 2 == 0 ? 1.2 : -1.2), z + (side < 2 ? 1.2 : -1.2)));
        }
        return height;
    }

    /** Leaves the ground, or gets up. */
    public void takeOff() {
        entityData.set(GROUNDED, false);
        if (action() == DragonAction.SIT) {
            act(DragonAction.NONE, 0);
        }
    }

    /**
     * One tick of flight towards a point, slowing down in front of it.
     *
     * @param agility how fast she changes direction, from 0 to 1
     * @param careful fly around pillars and stay above the ground
     */
    public void flyTo(Vec3 target, double speed, double agility, boolean careful) {
        takeOff();
        Vec3 to = target.subtract(position());
        double distance = to.length();
        Vec3 wanted = distance < 0.05 ? Vec3.ZERO : to.scale(Math.min(speed, distance * 0.14 + 0.02) / distance);
        if (careful && distance > 6.0) {
            wanted = avoid(wanted, speed);
        }
        velocity = velocity.lerp(wanted, agility);
        Vec3 next = position().add(velocity);
        if (careful) {
            double ground = standingHeight(next.x, next.z);
            if (next.y < ground && ground - next.y < 12.0) {
                next = new Vec3(next.x, Math.min(ground, next.y + 0.6), next.z);
            }
        }
        turn(velocity.horizontalDistance() > 0.12 ? velocity : null, 7.0F);
        setPos(next);
    }

    /** Turns away from everything that stands much higher than she flies, and rises above everything else. */
    private Vec3 avoid(Vec3 wanted, double speed) {
        double look = 7.0 + speed * 9.0;
        Vec3 flat = new Vec3(wanted.x, 0.0, wanted.z);
        if (flat.lengthSqr() < 1.0E-4) {
            return wanted;
        }
        for (int step = 0; step < 7; step++) {
            float angle = (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 0.45F;
            Vec3 ahead = flat.yRot(angle).normalize();
            double highest = Math.max(standingHeight(getX() + ahead.x * look, getZ() + ahead.z * look),
                    standingHeight(getX() + ahead.x * look * 0.5, getZ() + ahead.z * look * 0.5));
            if (highest < getY() + 10.0) {
                Vec3 turned = wanted.yRot(angle);
                return highest > getY() - 2.5 ? new Vec3(turned.x, Math.max(turned.y, 0.35), turned.z) : turned;
            }
        }
        return new Vec3(wanted.x * 0.3, 0.6, wanted.z * 0.3);
    }

    /**
     * Flies to a place on the ground, lands and stays there.
     *
     * @return true as soon as she stands
     */
    public boolean landAt(Vec3 target, double speed) {
        double ground = standingHeight(target.x, target.z);
        boolean solid = ground > NO_GROUND && Math.abs(ground - target.y) < 6.0;
        Vec3 place = new Vec3(target.x, solid ? ground : target.y, target.z);
        double flat = place.subtract(position()).horizontalDistance();
        if (solid && flat < 1.5 && Math.abs(getY() - ground) < 0.6 || isGrounded() && solid && flat < 3.0) {
            entityData.set(GROUNDED, true);
            velocity = Vec3.ZERO;
            setPos(getX(), Mth.lerp(0.3, getY(), standingHeight(getX(), getZ())), getZ());
            turn(null, 4.0F);
            return true;
        }
        flyTo(flat > 7.0 ? place.add(0.0, Math.min(9.0, flat * 0.35), 0.0) : place, speed, 0.13, true);
        return !solid && flat < 1.5;
    }

    /** Walks over the ground. @return false if there is no way for four feet */
    public boolean walkTo(Vec3 target, double speed) {
        Vec3 to = target.subtract(position()).multiply(1.0, 0.0, 1.0);
        Vec3 step = to.normalize().scale(speed);
        double ground = standingHeight(getX() + step.x * 12.0, getZ() + step.z * 12.0);
        double here = standingHeight(getX() + step.x, getZ() + step.z);
        if (!isGrounded() || Math.abs(ground - getY()) > 1.6 || Math.abs(here - getY()) > 1.6) {
            return false;
        }
        if (action() == DragonAction.SIT) {
            act(DragonAction.NONE, 0);
        }
        turn(step, 4.0F);
        if (Math.abs(Mth.wrapDegrees(yawOf(step) - getYRot())) < 50.0F) {
            setPos(getX() + step.x, Mth.lerp(0.25, getY(), here), getZ() + step.z);
        }
        return true;
    }

    private static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Mth.atan2(-direction.x, direction.z));
    }

    /** @param direction null: towards the one she looks at */
    public void turn(@Nullable Vec3 direction, float maximum) {
        Entity target = lookTarget();
        Vec3 wanted = direction != null ? direction : target == null || hasPassenger(target) ? null : target.position().subtract(position());
        if (wanted != null && wanted.horizontalDistanceSqr() > 1.0E-3) {
            setYRot(getYRot() + Mth.clamp(Mth.wrapDegrees(yawOf(wanted) - getYRot()), -maximum, maximum));
        }
        yBodyRot = yHeadRot = getYRot();
    }

    /** Through the void like an Enderman, together with whoever she holds. */
    public void blinkTo(Vec3 target) {
        velocity = Vec3.ZERO;
        teleportTo(target.x, target.y, target.z);
    }

    /** After a teleport she is there at once, she must not be seen racing over the sky. */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (distanceToSqr(x, y, z) > 400.0) {
            setPos(x, y, z);
            xo = xOld = x;
            yo = yOld = y;
            zo = zOld = z;
            setYRot(yaw);
            yRotO = yaw;
        }
        super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
    }

    @Override
    public void tick() {
        noPhysics = true;
        doingTicks = action() == doing ? doingTicks + 1 : 0;
        doing = action();
        Vec3 wanted = seatFor(doing, doingTicks);
        seat = isVehicle() ? seat.lerp(wanted, doing == DragonAction.DOLL_SWING || doing == DragonAction.DOLL_TOSS ? 0.5 * Math.min(1.0, 0.2 + doingTicks / 12.0) : 0.14) : wanted;
        super.tick();
        if (level().isClientSide) {
            motion.tick(this);
        }
    }

    @Override
    protected void customServerAiStep() {
        if (actionTicks > 0 && --actionTicks == 0) {
            act(DragonAction.NONE, 0);
        }
        if (emotionTicks > 0 && --emotionTicks == 0) {
            feel(mood(), 0);
        }
        if (lookTicks > 0) {
            lookTicks--;
        }
        feelings.tick();
        brain.tick();
        // The wings are heard while she is in the air.
        if (!isGrounded() && tickCount % 24 == 0) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, getSoundSource(), 1.2F, 0.75F + random.nextFloat() * 0.2F);
        }
    }

    @Override
    public void travel(Vec3 input) {
        // Moved by flyTo, landAt and walkTo only.
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected float tickHeadTurn(float yaw, float step) {
        yBodyRot = getYRot();
        return step;
    }

    // ---- carrying a player -----------------------------------------------------------------------------------------

    private static Vec3 seatFor(DragonAction action, int ticks) {
        return switch (action) {
            case RIDE -> new Vec3(0.0, 3.55, 0.35);
            case PLAY, PLAY_LICK, SCOLD -> new Vec3(0.0, 2.5, 4.5);
            case DOLL_SWING -> new Vec3(DollMoves.swing(ticks) * 1.3, 2.4 + Math.abs(DollMoves.swing(ticks)) * 0.25, 4.0);
            case DOLL_TOSS -> new Vec3(0.0, 2.3 + DollMoves.toss(ticks) * 1.5, 4.1);
            case HUG -> new Vec3(0.0, 2.55, 2.75);
            case REST -> new Vec3(2.4, 0.0, 2.2);
            case CUDDLE -> new Vec3(-1.1, 0.0, 2.5);
            default -> new Vec3(0.0, HOLD_UP, HOLD_FORWARD);
        };
    }

    private Vec3 seatOffset() {
        return Vec3.directionFromRotation(0.0F, getYRot()).scale(seat.z).add(Vec3.directionFromRotation(0.0F, getYRot() + 90.0F).scale(seat.x))
                .add(0.0, seat.y, 0.0);
    }

    public Vec3 holdOffset() {
        return Vec3.directionFromRotation(0.0F, getYRot()).scale(HOLD_FORWARD).add(0.0, HOLD_UP, 0.0);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (hasPassenger(passenger)) {
            Vec3 hold = position().add(seatOffset());
            move.accept(passenger, hold.x, hold.y, hold.z);
            passenger.fallDistance = 0.0F;
        }
    }

    @Override
    public boolean shouldRiderSit() {
        return action() == DragonAction.RIDE;
    }

    public void setDismountAt(@Nullable Vec3 position) {
        dismountAt = position;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return dismountAt != null ? dismountAt : position().add(holdOffset());
    }

    // ---- being a character, not a monster --------------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer visitor) {
            // Food in the hand is for her; sneaking players talk to her all the same.
            if (visitor.isShiftKeyDown() || !brain.feeding().offer(visitor)) {
                DialogueService.open(visitor, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** She cannot be killed in this form, but she notices who strikes her. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer player) {
            PeaceEvents.onDragonStruck(this, player);
        }
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return getType().getDimensions();
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return 4.6F;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected float getSoundVolume() {
        return 2.0F;
    }
}
