package com.enderguardian.entity.brain;

import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.voice.Emotion;
import com.enderguardian.world.DragonManager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Her last seconds as a character: she rises, spreads her wings and roars. Then the boss fight takes over. */
public final class WarCry implements Behaviour {
    private static final int LENGTH = 90;

    private final GuardianDragon dragon;
    @Nullable
    private Entity enemy;
    private int time = -1;

    WarCry(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    public void begin(Entity enemy) {
        this.enemy = enemy;
        time = 0;
    }

    @Override
    public boolean wantsToRun() {
        return time >= 0;
    }

    @Override
    public void tick() {
        dragon.feel(Emotion.ANGRY, 100);
        if (enemy != null) {
            dragon.lookAtFor(enemy, 100);
            Vec3 away = Spots.from(enemy, dragon).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            dragon.flyTo(enemy.position().add(away.scale(14.0)).add(0.0, 7.0, 0.0), 0.35, 0.1, true);
            dragon.turn(null, 9.0F);
        }
        if (time == 45) {
            dragon.act(DragonAction.ROAR, 45);
            dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 5.0F, 0.75F);
        }
        if (++time > LENGTH) {
            time = -1;
            DragonManager.unleash(dragon);
        }
    }
}
