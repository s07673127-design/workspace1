package com.mcatogether.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import forge.net.conczin.mca.client.model.VillagerEntityModelMCA;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

/**
 * Knees and elbows. The game draws an arm or leg as one stiff box. A bent limb hides its own box and draws two halves
 * instead, which are children of it, so skin, clothing and armour can all bend the same way. The halves are made from
 * the box the first time it bends; a straight limb is drawn as always.
 */
public final class Joints {
    private static final String UPPER = "mcatogether_upper";
    private static final String LOWER = "mcatogether_lower";
    private static final float LEAST = 0.02F;

    private Joints() {
    }

    /** @param angle 0 is straight; positive bends the lower half backwards like a knee, negative forwards like an elbow */
    public static void bend(ModelPart limb, float angle) {
        ModelPart lower = limb.children.get(LOWER);
        if (Math.abs(angle) < LEAST) {
            // Realistic Life bends the same limbs in the same way: only what was bent here is made straight again.
            if (lower != null && lower.visible) {
                limb.skipDraw = false;
                lower.visible = limb.children.get(UPPER).visible = false;
                lower.xRot = 0.0F;
            }
            return;
        }
        if (lower == null) {
            lower = split(limb);
            if (lower == null) {
                return;
            }
        }
        limb.skipDraw = true;
        lower.visible = limb.children.get(UPPER).visible = true;
        lower.xRot = angle;
    }

    /** The angle that was set last, 0 for a straight limb. */
    public static float angle(ModelPart limb) {
        ModelPart lower = limb.children.get(LOWER);
        return lower == null || !lower.visible ? 0.0F : lower.xRot;
    }

    /** Lets clothing and armour follow the figure below. */
    public static void copy(HumanoidModel<?> from, HumanoidModel<?> to) {
        bend(to.rightArm, angle(from.rightArm));
        bend(to.leftArm, angle(from.leftArm));
        bend(to.rightLeg, angle(from.rightLeg));
        bend(to.leftLeg, angle(from.leftLeg));
        if (to instanceof PlayerModel<?> player) {
            outer(player);
        } else if (to instanceof VillagerEntityModelMCA villager) {
            bend(villager.rightArmwear, angle(from.rightArm));
            bend(villager.leftArmwear, angle(from.leftArm));
            bend(villager.rightLegwear, angle(from.rightLeg));
            bend(villager.leftLegwear, angle(from.leftLeg));
        }
    }

    /** The second layer of the skin bends with the first. */
    public static void outer(PlayerModel<?> model) {
        bend(model.rightSleeve, angle(model.rightArm));
        bend(model.leftSleeve, angle(model.leftArm));
        bend(model.rightPants, angle(model.rightLeg));
        bend(model.leftPants, angle(model.leftLeg));
    }

    public static void straighten(PlayerModel<?> model) {
        bend(model.rightArm, 0.0F);
        bend(model.leftArm, 0.0F);
        bend(model.rightLeg, 0.0F);
        bend(model.leftLeg, 0.0F);
        outer(model);
    }

    /** Moves a held item from the end of the straight arm to the end of the bent one. */
    public static void followLower(ModelPart limb, PoseStack pose) {
        ModelPart lower = limb.children.get(LOWER);
        if (lower != null && lower.visible) {
            pose.translate(lower.x / 16.0F, lower.y / 16.0F, lower.z / 16.0F);
            pose.mulPose(Axis.XP.rotation(lower.xRot));
            pose.translate(-lower.x / 16.0F, -lower.y / 16.0F, -lower.z / 16.0F);
        }
    }

    private static ModelPart split(ModelPart limb) {
        if (limb.cubes.isEmpty()) {
            return null;
        }
        ModelPart.Cube first = limb.cubes.get(0);
        float middle = (first.minY + first.maxY) / 2.0F;
        float depth = (first.minZ + first.maxZ) / 2.0F;
        List<ModelPart.Cube> above = new ArrayList<>();
        List<ModelPart.Cube> below = new ArrayList<>();
        for (ModelPart.Cube cube : limb.cubes) {
            halve(Box.of(cube), middle, depth, above, below);
        }
        ModelPart upper = new ModelPart(above, Map.of());
        ModelPart lower = new ModelPart(below, Map.of());
        lower.setPos(0.0F, middle, depth);
        if (!add(limb, Map.of(UPPER, upper, LOWER, lower))) {
            return null; // a model of another mod that cannot be extended stays stiff
        }
        return lower;
    }

    /**
     * Oculus locks the list of children of every part, and the fast drawing of Embeddium and Oculus keeps a list of its
     * own. Both have to know the halves, or the limb stays stiff and the figure hangs in the air above its bent knees.
     */
    private static boolean add(ModelPart limb, Map<String, ModelPart> halves) {
        try {
            try {
                limb.children.putAll(halves);
            } catch (UnsupportedOperationException locked) {
                Map<String, ModelPart> children = new LinkedHashMap<>(limb.children);
                children.putAll(halves);
                for (Field field : ModelPart.class.getDeclaredFields()) {
                    if (field.getType() == Map.class && !Modifier.isStatic(field.getModifiers())) {
                        field.setAccessible(true);
                        field.set(limb, children);
                    }
                }
            }
            for (Field field : ModelPart.class.getDeclaredFields()) {
                if (field.getType() == ModelPart[].class && !Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(limb, limb.children.values().toArray(new ModelPart[0]));
                }
            }
            return limb.children.containsKey(LOWER);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LogUtils.getLogger().error("Knees and elbows cannot bend", e);
            return false;
        }
    }

    /** The lower half begins above the joint, so that it fills the corner of a bent limb. */
    private static void halve(Box box, float middle, float depth, List<ModelPart.Cube> above, List<ModelPart.Cube> below) {
        Set<Direction> sides = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
        Set<Direction> withTop = EnumSet.copyOf(sides);
        withTop.add(Direction.DOWN); // models hang upside down: this is the end at the shoulder or hip
        int start = Math.round(middle - box.d / 2.0F - box.y);
        above.add(box.cut(box.v, box.y, middle - box.y, 0.0F, withTop));
        Box lower = box.moved(-depth);
        float y = box.y + start - middle;
        float length = box.h - start;
        below.add(lower.cut(box.v + start, y, length, 0.02F, sides));
        // The kneecap continues the picture of the front, the sole keeps its own.
        below.add(lower.cut(box.v + start + Math.round(box.d), y, length, 0.02F, EnumSet.of(Direction.DOWN)));
        below.add(lower.cut(box.v, y, length, 0.02F, EnumSet.of(Direction.UP)));
    }

    /** What a box was made from. */
    private record Box(int u, int v, float x, float y, float z, float w, float h, float d, float growX, float growY,
                       float growZ, boolean mirror, float textureWidth, float textureHeight) {
        static Box of(ModelPart.Cube cube) {
            float w = cube.maxX - cube.minX;
            float h = cube.maxY - cube.minY;
            float d = cube.maxZ - cube.minZ;
            float x = Float.MAX_VALUE;
            float y = Float.MAX_VALUE;
            float z = Float.MAX_VALUE;
            float u0 = Float.MAX_VALUE;
            float v0 = Float.MAX_VALUE;
            float u1 = -Float.MAX_VALUE;
            float v1 = -Float.MAX_VALUE;
            boolean mirror = false;
            for (ModelPart.Polygon side : cube.polygons) {
                for (ModelPart.Vertex corner : side.vertices) {
                    x = Math.min(x, corner.pos.x());
                    y = Math.min(y, corner.pos.y());
                    z = Math.min(z, corner.pos.z());
                    u0 = Math.min(u0, corner.u);
                    v0 = Math.min(v0, corner.v);
                    u1 = Math.max(u1, corner.u);
                    v1 = Math.max(v1, corner.v);
                }
                if (side.normal.z() < -0.5F) {
                    // On the front of a box that is not mirrored the picture runs from low to high x.
                    ModelPart.Vertex a = side.vertices[0];
                    ModelPart.Vertex b = side.vertices[1];
                    mirror = (a.pos.x() - b.pos.x()) * (a.u - b.u) < 0.0F;
                }
            }
            float textureWidth = 2.0F * (w + d) / (u1 - u0);
            float textureHeight = (h + d) / (v1 - v0);
            return new Box(Math.round(u0 * textureWidth), Math.round(v0 * textureHeight), cube.minX, cube.minY, cube.minZ,
                    w, h, d, cube.minX - x, cube.minY - y, cube.minZ - z, mirror, textureWidth, textureHeight);
        }

        Box moved(float dz) {
            return new Box(u, v, x, y, z + dz, w, h, d, growX, growY, growZ, mirror, textureWidth, textureHeight);
        }

        ModelPart.Cube cut(int v, float y, float h, float wider, Set<Direction> sides) {
            return new ModelPart.Cube(u, v, x, y, z, w, h, d, growX + wider, growY, growZ, mirror, textureWidth, textureHeight, sides);
        }
    }
}
