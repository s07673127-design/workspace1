package com.endcataclysm.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A sprite stretched along its direction of flight and turned towards the camera around that axis. */
abstract class StreakParticle extends GlowParticle {
    private static final Vector3f[] CORNERS = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

    protected float length = 1.0F;

    protected StreakParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        super(level, x, y, z, vx, vy, vz);
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        float speed = Mth.sqrt((float) (xd * xd + yd * yd + zd * zd));
        if (speed < 1.0E-4F) {
            return;
        }
        Vec3 origin = camera.getPosition();
        float px = (float) (Mth.lerp(partialTick, xo, x) - origin.x);
        float py = (float) (Mth.lerp(partialTick, yo, y) - origin.y);
        float pz = (float) (Mth.lerp(partialTick, zo, z) - origin.z);
        float light = glow(partialTick) * distanceFade(px, py, pz);
        if (light < 0.004F) {
            return;
        }
        float dx = (float) xd / speed;
        float dy = (float) yd / speed;
        float dz = (float) zd / speed;
        float sx = dy * pz - dz * py;
        float sy = dz * px - dx * pz;
        float sz = dx * py - dy * px;
        float sideLength = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (sideLength < 1.0E-4F) {
            return;
        }
        float scale = getQuadSize(partialTick) / sideLength;
        sx *= scale;
        sy *= scale;
        sz *= scale;
        float hx = dx * length * 0.5F;
        float hy = dy * length * 0.5F;
        float hz = dz * length * 0.5F;
        CORNERS[0].set(px + hx + sx, py + hy + sy, pz + hz + sz);
        CORNERS[1].set(px - hx + sx, py - hy + sy, pz - hz + sz);
        CORNERS[2].set(px - hx - sx, py - hy - sy, pz - hz - sz);
        CORNERS[3].set(px + hx - sx, py + hy - sy, pz + hz - sz);
        emit(consumer, CORNERS, light);
    }

    @Override
    public boolean shouldCull() {
        return false;
    }
}
