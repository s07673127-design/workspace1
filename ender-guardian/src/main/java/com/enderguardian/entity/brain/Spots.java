package com.enderguardian.entity.brain;

import com.enderguardian.entity.GuardianDragon;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Places beside somebody where she can stand. */
final class Spots {
    private Spots() {
    }

    /** @param direction preferred side; without ground anywhere she stays in the air on that side */
    static Vec3 beside(GuardianDragon dragon, Entity target, Vec3 direction, double distance) {
        Vec3 flat = direction.multiply(1.0, 0.0, 1.0);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
        for (int step = 0; step < 12; step++) {
            Vec3 side = flat.yRot((step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 0.52F);
            double x = target.getX() + side.x * distance;
            double z = target.getZ() + side.z * distance;
            double ground = dragon.standingHeight(x, z);
            if (Math.abs(ground - target.getY()) < 3.5) {
                return new Vec3(x, ground, z);
            }
        }
        return target.position().add(flat.scale(distance)).add(0.0, 0.5, 0.0);
    }

    static Vec3 from(Entity target, Entity to) {
        return to.position().subtract(target.position());
    }
}
