package com.modpackoptimizer.fix;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Turns the model of a GeckoLib mob with head, body, arms and legs into six vanilla parts. Only loaded together with GeckoLib. */
final class GeckoRagdolls {
    /** Where the vanilla limbs are attached. */
    private static final Map<String, Vector3f> JOINTS = Map.of("head", new Vector3f(), "body", new Vector3f(), "right_arm", new Vector3f(-5.0F, 2.0F, 0.0F),
            "left_arm", new Vector3f(5.0F, 2.0F, 0.0F), "right_leg", new Vector3f(-2.0F, 12.0F, 0.0F), "left_leg", new Vector3f(2.0F, 12.0F, 0.0F));
    private static final float GROUND = 24.0F;

    private GeckoRagdolls() {}

    static ClientModelSnapshots.Snapshot snapshot(Entity entity, EntityRenderer<?> renderer) {
        return renderer instanceof GeoEntityRenderer<?> gecko && entity instanceof GeoAnimatable ? read(entity, gecko) : null;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Entity & GeoAnimatable> ClientModelSnapshots.Snapshot read(Entity entity, GeoEntityRenderer<?> renderer) {
        GeoEntityRenderer<T> own = (GeoEntityRenderer<T>) renderer;
        T mob = (T) entity;
        var model = own.getGeoModel().getBakedModel(own.getGeoModel().getModelResource(mob));
        if (model == null) {
            return null;
        }
        Map<String, List<ModelPart.Cube>> cubes = new HashMap<>();
        model.topLevelBones().forEach(bone -> walk(bone, null, new Matrix4f(), cubes));
        if (!cubes.keySet().containsAll(JOINTS.keySet())) {
            return null;
        }
        Map<String, ModelPart> parts = new HashMap<>();
        cubes.forEach((limb, list) -> parts.put(limb, new PlainPart(list, Map.of())));
        return new ClientModelSnapshots.Snapshot(new PlainPart(List.of(), parts), own.getTextureLocation(mob));
    }

    private static void walk(GeoBone bone, String limb, Matrix4f parent, Map<String, List<ModelPart.Cube>> cubes) {
        // A second pair of arms, folded in front of the chest.
        if (bone.getName().equalsIgnoreCase("arms")) {
            return;
        }
        String own = RagdollModels.limb(bone.getName());
        Matrix4f matrix = new Matrix4f(parent);
        var rest = bone.getInitialSnapshot();
        if (own != null) {
            // The ragdoll decides how a limb is turned.
            limb = own;
            cubes.computeIfAbsent(limb, name -> new ArrayList<>());
        } else if (rest != null) {
            turn(matrix, bone.getPivotX(), bone.getPivotY(), bone.getPivotZ(), rest.getRotX(), rest.getRotY(), rest.getRotZ());
        }
        if (limb != null) {
            for (GeoCube cube : bone.getCubes()) {
                Matrix4f place = new Matrix4f(matrix);
                turn(place, cube.pivot().x, cube.pivot().y, cube.pivot().z, cube.rotation().x, cube.rotation().y, cube.rotation().z);
                cubes.get(limb).add(Shape.of(cube, place, JOINTS.get(limb)));
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            walk(child, limb, matrix, cubes);
        }
    }

    private static void turn(Matrix4f matrix, double x, double y, double z, double xRot, double yRot, double zRot) {
        if (xRot != 0.0 || yRot != 0.0 || zRot != 0.0) {
            matrix.translate((float) x / 16.0F, (float) y / 16.0F, (float) z / 16.0F);
            matrix.rotate(new Quaternionf().rotationZYX((float) zRot, (float) yRot, (float) xRot));
            matrix.translate((float) -x / 16.0F, (float) -y / 16.0F, (float) -z / 16.0F);
        }
    }

    /** A cube with the corners and the texture of the original. */
    private static final class Shape extends ModelPart.Cube {
        private record Corner(float x, float y, float z, float u, float v) {}

        private record Face(Corner[] corners, Vector3f normal) {}

        private final List<Face> faces;

        private Shape(List<Face> faces, Vector3f from, Vector3f to) {
            super(0, 0, from.x, from.y, from.z, to.x - from.x, to.y - from.y, to.z - from.z, 0.0F, 0.0F, 0.0F, false, 64.0F, 64.0F, Set.of());
            this.faces = faces;
        }

        static Shape of(GeoCube cube, Matrix4f place, Vector3f joint) {
            List<Face> faces = new ArrayList<>();
            Vector3f from = new Vector3f(Float.MAX_VALUE);
            Vector3f to = new Vector3f(-Float.MAX_VALUE);
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue;
                }
                GeoVertex[] vertices = quad.vertices();
                Corner[] corners = new Corner[vertices.length];
                for (int i = 0; i < corners.length; i++) {
                    // GeckoLib counts up from the ground in blocks, vanilla down from the shoulders in pixels, with left and right exchanged.
                    Vector3f at = place.transformPosition(new Vector3f(vertices[i].position()));
                    at.set(-16.0F * at.x, GROUND - 16.0F * at.y, 16.0F * at.z).sub(joint);
                    from.min(at);
                    to.max(at);
                    corners[i] = new Corner(at.x, at.y, at.z, vertices[i].texU(), vertices[i].texV());
                }
                Vector3f normal = place.transformDirection(new Vector3f(quad.normal()));
                faces.add(new Face(corners, normal.set(-normal.x, -normal.y, normal.z)));
            }
            return faces.isEmpty() ? new Shape(faces, new Vector3f(), new Vector3f()) : new Shape(faces, from, to);
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
            for (Face face : faces) {
                Vector3f normal = pose.normal().transform(new Vector3f(face.normal));
                for (Corner corner : face.corners) {
                    Vector4f at = pose.pose().transform(new Vector4f(corner.x / 16.0F, corner.y / 16.0F, corner.z / 16.0F, 1.0F));
                    buffer.vertex(at.x, at.y, at.z, red, green, blue, alpha, corner.u, corner.v, overlay, light, normal.x, normal.y, normal.z);
                }
            }
        }
    }
}
