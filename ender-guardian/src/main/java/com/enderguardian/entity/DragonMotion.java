package com.enderguardian.entity;

import com.enderguardian.voice.Emotion;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Client side: turns the few synchronised states into smooth values for the model. */
public final class DragonMotion {
    private static final int GROUND = 0;
    private static final int WALK = 1;
    private static final int SPEED = 2;
    private static final int PITCH = 3;
    private static final int ROLL = 4;
    private static final int LOOK_YAW = 5;
    private static final int LOOK_PITCH = 6;
    private static final int REACH_PITCH = 7;
    private static final int FLAP = 8;
    private static final int STRIDE = 9;
    private static final int CLIMB = 10;
    private static final int ACTIONS = 11;
    private static final int EMOTIONS = ACTIONS + DragonAction.values().length;

    private final float[] now = new float[EMOTIONS + Emotion.values().length];
    private final float[] before = new float[now.length];
    private Vec3 last;
    private DragonAction acting = DragonAction.NONE;
    private int actingTime;
    private float lastYaw;

    void tick(GuardianDragon dragon) {
        System.arraycopy(now, 0, before, 0, now.length);
        Vec3 moved = last == null ? Vec3.ZERO : dragon.position().subtract(last);
        last = dragon.position();
        float turned = Mth.wrapDegrees(dragon.getYRot() - lastYaw);
        lastYaw = dragon.getYRot();
        boolean grounded = dragon.isGrounded();
        float flat = (float) Math.min(moved.horizontalDistance(), 4.0);
        float up = (float) Mth.clamp(moved.y, -4.0, 4.0);
        ease(GROUND, grounded ? 1.0F : 0.0F, 0.12F);
        ease(WALK, grounded ? Mth.clamp(flat * 9.0F + Math.abs(turned) * 0.2F, 0.0F, 1.0F) : 0.0F, 0.2F);
        ease(SPEED, grounded ? 0.0F : Mth.clamp(flat / 0.7F, 0.0F, 1.0F), 0.1F);
        ease(PITCH, grounded ? 0.0F : Mth.clamp(-up * 0.9F, -0.8F, 0.9F), 0.12F);
        ease(CLIMB, grounded ? 0.0F : Mth.clamp(up * 1.6F, -1.0F, 1.0F), 0.12F);
        ease(ROLL, grounded ? 0.0F : Mth.clamp(turned * 0.09F, -0.6F, 0.6F), 0.1F);
        // Fast beats while climbing or hovering, long glides while sinking.
        now[FLAP] += Mth.lerp(now[SPEED], 0.27F, 0.19F) + Math.max(0.0F, now[CLIMB]) * 0.16F + now[ACTIONS + DragonAction.HOLD.ordinal()] * 0.06F;
        now[STRIDE] += grounded ? Math.max(flat * 1.15F, Math.abs(turned) * 0.02F) : 0.0F;
        look(dragon);
        actingTime = dragon.action() == acting ? actingTime + 1 : 0;
        acting = dragon.action();
        for (DragonAction action : DragonAction.values()) {
            float speed = switch (action) {
                case BITE -> 0.45F;
                case HEAL, LICK, GAZE -> 0.09F;
                case SLEEP, REST, CUDDLE -> 0.05F;
                case SIT, PLAY, PLAY_LICK, DANCE, DOLL_SWING, DOLL_TOSS, HUG, SCOLD -> 0.10F;
                default -> 0.16F;
            };
            ease(ACTIONS + action.ordinal(), dragon.action() == action ? 1.0F : 0.0F, speed);
        }
        for (Emotion emotion : Emotion.values()) {
            ease(EMOTIONS + emotion.ordinal(), dragon.emotion() == emotion ? 1.0F : 0.0F, 0.09F);
        }
    }

    private void look(GuardianDragon dragon) {
        Entity target = dragon.lookTarget();
        float yaw = 0.0F;
        float pitch = 0.0F;
        float reach = 0.35F;
        if (target != null) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, dragon.getYRot());
            Vec3 chest = dragon.position().add(forward.scale(1.5)).add(0.0, 3.8, 0.0);
            Vec3 face = chest.add(forward.scale(3.3)).add(0.0, 1.4, 0.0);
            Vec3 eyes = target.getEyePosition();
            Vec3 to = eyes.subtract(dragon.position());
            yaw = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(-to.x, to.z)) - dragon.getYRot()) * Mth.DEG_TO_RAD;
            Vec3 low = eyes.subtract(face);
            pitch = (float) -Mth.atan2(low.y, Math.max(1.0, low.horizontalDistance()));
            Vec3 near = eyes.subtract(chest);
            reach = (float) -Mth.atan2(near.y, Math.max(1.0, near.horizontalDistance()));
        }
        ease(LOOK_YAW, Mth.clamp(yaw, -1.7F, 1.7F), 0.14F);
        ease(LOOK_PITCH, Mth.clamp(pitch, -1.0F, 1.1F), 0.14F);
        ease(REACH_PITCH, Mth.clamp(reach, -0.9F, 1.2F), 0.14F);
    }

    private void ease(int index, float target, float speed) {
        now[index] += (target - now[index]) * speed;
    }

    private float get(int index, float partialTick) {
        return Mth.lerp(partialTick, before[index], now[index]);
    }

    public float ground(float partialTick) {
        return get(GROUND, partialTick);
    }

    public float walk(float partialTick) {
        return get(WALK, partialTick);
    }

    public float stride(float partialTick) {
        return get(STRIDE, partialTick);
    }

    public float speed(float partialTick) {
        return get(SPEED, partialTick);
    }

    public float pitch(float partialTick) {
        return get(PITCH, partialTick);
    }

    public float climb(float partialTick) {
        return get(CLIMB, partialTick);
    }

    public float roll(float partialTick) {
        return get(ROLL, partialTick);
    }

    public float flap(float partialTick) {
        return get(FLAP, partialTick);
    }

    public float lookYaw(float partialTick) {
        return get(LOOK_YAW, partialTick);
    }

    public float lookPitch(float partialTick) {
        return get(LOOK_PITCH, partialTick);
    }

    public float reachPitch(float partialTick) {
        return get(REACH_PITCH, partialTick);
    }

    /** Way of the tongue from 0 to 1, see {@link Licks}. */
    public float stroke(float partialTick) {
        return Licks.stroke(acting, actingTime + partialTick);
    }

    /** Ticks since she began what she is doing. */
    public float acting(float partialTick) {
        return actingTime + partialTick;
    }

    public int lick() {
        return Licks.index(actingTime);
    }

    public float action(DragonAction action, float partialTick) {
        return get(ACTIONS + action.ordinal(), partialTick);
    }

    public float emotion(Emotion emotion, float partialTick) {
        return get(EMOTIONS + emotion.ordinal(), partialTick);
    }
}
