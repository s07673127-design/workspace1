package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.voice.Voice;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A guardian sits on her back and steers with the usual keys. After an hour in the air she is exhausted. */
final class Ride extends Carrier {
    private static final int FOREVER = 1_000_000;
    private static final double LOWEST = 4.0;
    private static final double HIGHEST = 260.0;
    private static final int WARN_BEFORE = 5 * 60 * 20;

    private boolean landing;

    Ride(GuardianDragon dragon) {
        super(dragon);
    }

    static int limit() {
        return ServerConfig.RIDE_MINUTES.get() * 60 * 20;
    }

    static boolean isExhausted(PlayerRecord record) {
        return limit() > 0 && record.flown() >= limit();
    }

    void begin(ServerPlayer rider) {
        if (isExhausted(GuardianData.of(rider))) {
            Voice.say(rider, "ride_no");
            return;
        }
        if (dragon.isVehicle()) {
            return;
        }
        dragon.act(DragonAction.RIDE, FOREVER);
        if (lift(rider)) {
            player = rider;
            time = 0;
            landing = false;
            Voice.say(rider, "ride_up");
        } else {
            dragon.act(DragonAction.NONE, 0);
        }
    }

    @Override
    void onSneak() {
        ServerPlayer rider = player;
        if (rider == null || landing || time < 10) {
            return;
        }
        double ground = dragon.standingHeight(dragon.getX(), dragon.getZ());
        if (ground == Double.NEGATIVE_INFINITY || ground > dragon.getY() + 2.0) {
            Voice.warn(rider, "ride_nowhere", 8);
        } else {
            landing = true;
            Voice.say(rider, "ride_down");
        }
    }

    @Override
    public boolean wantsToRun() {
        if (player != null && (isLost(player) || player.getVehicle() != dragon)) {
            player = null;
            dragon.act(DragonAction.NONE, 0);
        }
        return player != null;
    }

    @Override
    public void tick() {
        ServerPlayer rider = player;
        if (rider == null) {
            return;
        }
        if (++time == 8) {
            rider.displayClientMessage(Component.translatable("message.enderguardian.ride"), true);
        }
        if (landing) {
            double ground = dragon.standingHeight(dragon.getX(), dragon.getZ());
            if (ground == Double.NEGATIVE_INFINITY) {
                landing = false;
            } else if (dragon.landAt(new Vec3(dragon.getX(), ground, dragon.getZ()), 0.9) && dragon.isGrounded()) {
                finish();
            }
            return;
        }
        dragon.lookAt(null);
        steer(rider);
        PlayerRecord record = GuardianData.of(rider);
        if (dragon.isGrounded()) {
            return;
        }
        int flown = record.fly();
        if (flown % 100 == 0) {
            GuardianData.changed(rider);
        }
        if (isExhausted(record)) {
            // She takes the player from her back into her front limbs, see Rest.
            player = null;
            dragon.brain().rest().carryHome(rider);
        } else if (limit() > WARN_BEFORE && flown == limit() - WARN_BEFORE) {
            Voice.warn(rider, "ride_soon", 60);
        } else if (time % 900 == 0) {
            Voice.remark(rider, "ride_talk", 40);
        }
    }

    /** Forward flies where the player looks, jump rises, without a key she hangs in the air or stands. */
    private void steer(ServerPlayer rider) {
        Vec3 look = rider.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0.0F, rider.getYRot() + 90.0F);
        Vec3 wish = look.scale(Mth.clamp(rider.zza, -0.4F, 1.0F)).add(right.scale(-rider.xxa * 0.6));
        boolean jumping = rider.jumping;
        if (jumping) {
            wish = wish.add(0.0, 0.7, 0.0);
        }
        double ground = dragon.standingHeight(dragon.getX(), dragon.getZ());
        double above = dragon.getY() - ground;
        boolean idle = wish.lengthSqr() < 0.01;
        if (idle && above > -1.0 && above < 2.5) {
            dragon.landAt(dragon.position(), 0.5);
            return;
        }
        if (dragon.isGrounded()) {
            if (!jumping && look.y < -0.35) {
                return;
            }
            dragon.takeOff();
        }
        if (above > -1.0 && above < 3.0 && !idle) {
            wish = new Vec3(wish.x, Math.max(wish.y, 0.35), wish.z);
        }
        Vec3 velocity = dragon.velocity().lerp(wish.scale(ServerConfig.RIDE_SPEED.get()), idle ? 0.10 : 0.06);
        Vec3 next = dragon.position().add(velocity);
        AABB body = rider.getBoundingBox().inflate(0.8).move(velocity.scale(2.5));
        if (!dragon.level().noCollision(rider, body)) {
            // A pillar or a hill: she climbs instead of flying into it.
            velocity = new Vec3(velocity.x * 0.2, 0.45, velocity.z * 0.2);
            next = dragon.position().add(velocity);
        }
        double below = dragon.standingHeight(next.x, next.z);
        if (next.y < below && dragon.getY() > below - 3.0) {
            next = new Vec3(next.x, Math.min(below, next.y + 0.6), next.z);
        }
        next = new Vec3(next.x, Mth.clamp(next.y, LOWEST, HIGHEST), next.z);
        dragon.setVelocity(velocity);
        dragon.setPos(next);
        dragon.turn(Vec3.directionFromRotation(0.0F, rider.getYRot()), 6.0F);
    }

    @Override
    void finish() {
        if (player != null) {
            Vec3 side = Vec3.directionFromRotation(0.0F, dragon.getYRot() + 90.0F).scale(4.0);
            release(player, dragon.position().add(side));
            dragon.act(DragonAction.NONE, 0);
        }
        player = null;
    }
}
