package com.bandits.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;

/**
 * The fallen iron golem. Ragdollified knows the body of the stone golem only, and would wrap it into the picture of the girl. With the pack "Iron Girl"
 * it gets a human body in her size instead, whose parts are taken over from the model that the pack shows.
 */
public final class Knight {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** She is so much larger than a player. */
    public static final float SIZE = 4.0F / 3.0F;

    private static HumanoidModel<?> model;
    private static Object madeOf;
    private static Object human;

    private Knight() {}

    /** @param type the id of a mob, like "minecraft:iron_golem" */
    public static boolean is(String type) {
        return model != null && type != null && (type.endsWith("iron_golem") || type.endsWith("clay_golem"));
    }

    public static boolean is(Entity entity) {
        return entity instanceof IronGolem && ready(entity);
    }

    public static HumanoidModel<?> model() {
        return model;
    }

    /** The constant of Ragdollified for human bodies. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object human() {
        if (human == null) {
            try {
                human = Enum.valueOf((Class) Class.forName("com.raiiiden.ragdollified.MobModelHelper$ModelType"), "HUMANOID_STANDARD");
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
        return human;
    }

    private static boolean ready(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) {
            return model != null;
        }
        if (minecraft.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?> renderer
                && renderer.getModel() instanceof IronGolemModel<?> golem && golem.root() != madeOf) {
            madeOf = golem.root();
            try {
                model = build(golem.root());
            } catch (RuntimeException e) {
                model = null;
                LOGGER.error("The body of the iron golem cannot be taken over from the resource pack", e);
            }
        }
        return model != null;
    }

    /** @return null if the golem has its normal shape */
    private static HumanoidModel<?> build(ModelPart root) {
        ModelPart body = root.getChild("body");
        PoseStack pose = new PoseStack();
        Map<String, ModelPart> limbs = new HashMap<>();
        Map<String, Matrix4f> places = new HashMap<>();
        search(body, pose, limbs, places);
        if (limbs.size() != 5) {
            return null;
        }
        // All measures in blocks; the feet are at 1.5.
        float hips = places.get("right_leg").transformPosition(new Vector3f()).z;
        ModelPart human = LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 128, 128).bakeRoot();
        Map<String, ModelPart> parts = new HashMap<>();
        for (String name : List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg")) {
            ModelPart joint = human.getChild(name);
            Recorder recorder = new Recorder();
            PoseStack place = new PoseStack();
            place.translate(-joint.x / 16.0F, 1.5F - joint.y / 16.0F, 0.0F);
            place.scale(1.0F / SIZE, 1.0F / SIZE, 1.0F / SIZE);
            place.translate(0.0F, -1.5F, -hips);
            if (name.equals("body")) {
                limbs.values().forEach(limb -> limb.visible = false);
                body.render(place, recorder, 0, OverlayTexture.NO_OVERLAY);
                limbs.values().forEach(limb -> limb.visible = true);
            } else if (!name.equals("hat")) {
                ModelPart limb = limbs.get(name);
                place.mulPoseMatrix(places.get(name));
                float[] angles = {limb.xRot, limb.yRot, limb.zRot, limb.x, limb.y, limb.z};
                limb.setRotation(0.0F, 0.0F, 0.0F);
                limb.setPos(0.0F, 0.0F, 0.0F);
                limb.render(place, recorder, 0, OverlayTexture.NO_OVERLAY);
                limb.setRotation(angles[0], angles[1], angles[2]);
                limb.setPos(angles[3], angles[4], angles[5]);
            }
            List<ModelPart.Cube> cubes = ObfuscationReflectionHelper.getPrivateValue(ModelPart.class, joint, "f_104212_");
            Recorded part = new Recorded(cubes, recorder.corners);
            part.setPos(joint.x, joint.y, joint.z);
            part.setInitialPose(part.storePose());
            parts.put(name, part);
        }
        LOGGER.info("Fallen iron golems get the body of the resource pack");
        return new HumanoidModel<>(new ModelPart(List.of(), parts));
    }

    /** Looks for the joints inside the body, and for where they are. Their own turn is left out. */
    private static void search(ModelPart part, PoseStack pose, Map<String, ModelPart> limbs, Map<String, Matrix4f> places) {
        pose.pushPose();
        part.translateAndRotate(pose);
        Map<String, ModelPart> children = ObfuscationReflectionHelper.getPrivateValue(ModelPart.class, part, "f_104213_");
        children.forEach((id, child) -> {
            for (String name : List.of("head", "right_arm", "left_arm", "right_leg", "left_leg")) {
                if (id.endsWith(name + "2")) {
                    limbs.put(name, child);
                    places.put(name, new Matrix4f(pose.last().pose()).translate(child.x / 16.0F, child.y / 16.0F, child.z / 16.0F));
                    return;
                }
            }
            search(child, pose, limbs, places);
        });
        pose.popPose();
    }

    private record Corner(Vector3f place, Vector3f normal, float u, float v) {}

    /** Writes down what is drawn. */
    private static final class Recorder implements VertexConsumer {
        final List<Corner> corners = new ArrayList<>();
        private final Vector3f place = new Vector3f();
        private final Vector3f normal = new Vector3f();
        private float u;
        private float v;

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            place.set(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            normal.set(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            corners.add(new Corner(new Vector3f(place), new Vector3f(normal).normalize(), u, v));
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }

    /** Has the joint and the measures of a human part, and shows the recorded one. */
    private static final class Recorded extends ModelPart {
        private final List<Corner> corners;

        Recorded(List<Cube> cubes, List<Corner> corners) {
            super(cubes, Map.of());
            this.corners = corners;
        }

        @Override
        public void render(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
            if (!visible || corners.isEmpty()) {
                return;
            }
            pose.pushPose();
            translateAndRotate(pose);
            Matrix4f matrix = pose.last().pose();
            Matrix3f turn = pose.last().normal();
            Vector4f p = new Vector4f();
            Vector3f n = new Vector3f();
            for (Corner c : corners) {
                matrix.transform(p.set(c.place, 1.0F));
                turn.transform(n.set(c.normal));
                buffer.vertex(p.x, p.y, p.z, r, g, b, a, c.u, c.v, overlay, light, n.x, n.y, n.z);
            }
            pose.popPose();
        }
    }
}
