package com.modpackoptimizer.fix;

import com.raiiiden.ragdollified.MobModelHelper.ModelType;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.DrownedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;
import org.slf4j.LoggerFactory;

/** Models of dead zombies, skeletons and illagers, made from what was drawn while they lived. Render thread only. */
public final class RagdollModels {
    /** Other names of the limbs. In the common layout of modelling programs leg 0 and arm 0 are the right ones. */
    private static final Map<String, String> LIMBS = Map.ofEntries(
            Map.entry("head", "head"), Map.entry("body", "body"),
            Map.entry("rightarm", "right_arm"), Map.entry("leftarm", "left_arm"), Map.entry("arm0", "right_arm"), Map.entry("arm1", "left_arm"),
            Map.entry("rightleg", "right_leg"), Map.entry("leftleg", "left_leg"), Map.entry("leg0", "right_leg"), Map.entry("leg1", "left_leg"));
    private static final int LIMB_COUNT = 6;
    /** Only the names of the parts of this are ever compared, and it has none: whether a model fits is decided here. */
    private static final ModelPart ANYTHING = PlainPart.empty();
    private static final Map<ModelPart, EntityModel<?>> MADE = new WeakHashMap<>();
    private static final Map<ModelPart, Float> HEADS = new WeakHashMap<>();

    private RagdollModels() {}

    static String limb(String name) {
        return LIMBS.get(name.toLowerCase(Locale.ROOT).replace("_", ""));
    }

    /** What the snapshot is compared with, or null to leave that to Ragdollified. */
    public static ModelPart base(ClientRagdoll ragdoll) {
        return of(ragdoll) == null ? null : ANYTHING;
    }

    /** Half the height of a head made here, or 0 for any other part. */
    public static float headCentre(ModelPart part) {
        return HEADS.getOrDefault(part, 0.0F);
    }

    /** The snapshot of Ragdollified in a form that is drawn correctly, or one of a model it has no snapshot of. */
    public static ClientModelSnapshots.Snapshot improve(int id, ClientModelSnapshots.Snapshot snapshot) {
        if (snapshot != null) {
            return new ClientModelSnapshots.Snapshot(PlainPart.copy(snapshot.root()), snapshot.texture());
        }
        Minecraft game = Minecraft.getInstance();
        Entity entity = game.level == null ? null : game.level.getEntity(id);
        EntityRenderer<?> renderer = entity == null ? null : game.getEntityRenderDispatcher().getRenderer(entity);
        if (renderer instanceof LivingEntityRenderer<?, ?> living) {
            ModelPart root = foreign(living.getModel());
            return root == null ? null : new ClientModelSnapshots.Snapshot(root, null);
        }
        return renderer != null && ModList.get().isLoaded("geckolib") ? GeckoRagdolls.snapshot(entity, renderer) : null;
    }

    /** The parts of a model that a mod brought along; null for vanilla ones, which Ragdollified knows itself. */
    private static ModelPart foreign(EntityModel<?> model) {
        if (model.getClass().getName().startsWith("net.minecraft.")) {
            return null;
        }
        if (model instanceof HierarchicalModel<?> whole) {
            return PlainPart.copy(whole.root());
        }
        Map<String, ModelPart> parts = new HashMap<>();
        for (Field field : model.getClass().getDeclaredFields()) {
            if (field.getType() == ModelPart.class && limb(field.getName()) != null) {
                try {
                    field.setAccessible(true);
                    parts.put(field.getName(), PlainPart.copy((ModelPart) field.get(model)));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    LoggerFactory.getLogger("Modpack Optimizer").warn("Cannot read {} for its ragdoll", model.getClass(), e);
                    return null;
                }
            }
        }
        return parts.size() == LIMB_COUNT ? new PlainPart(List.of(), parts) : null;
    }

    /** Null when nothing usable was drawn. */
    public static EntityModel<?> of(ClientRagdoll ragdoll) {
        var snapshot = ragdoll.getModelSnapshot();
        ModelType type = ragdoll.getModelType();
        if (snapshot == null || type != ModelType.HUMANOID_STANDARD && type != ModelType.HUMANOID_SKELETON && type != ModelType.HUMANOID_DROWNED && type != ModelType.ILLAGER
                || type == ModelType.ILLAGER && ragdoll.getMobType().contains("villager")) {
            return null;
        }
        // The model does not refer back to this root, so the entry goes away together with the body.
        return MADE.computeIfAbsent(snapshot.root(), root -> make(root, type));
    }

    private static EntityModel<?> make(ModelPart drawn, ModelType type) {
        Map<String, ModelPart> parts = new HashMap<>();
        collect(drawn, parts);
        if (parts.size() < LIMB_COUNT) {
            return null;
        }
        boolean illager = type == ModelType.ILLAGER;
        ModelPart head = parts.get("head");
        if (illager) {
            // Ragdollified hides the part "hat"; under another name it stays as it was in life.
            Map<String, ModelPart> children = new HashMap<>(head.children);
            ModelPart hat = children.put("hat", PlainPart.empty());
            if (hat != null) {
                children.put("hat_in_life", hat);
            }
            ModelPart copy = new PlainPart(head.cubes, children);
            copy.skipDraw = head.skipDraw;
            parts.put("head", head = copy);
            parts.put("arms", PlainPart.empty());
        } else {
            parts.put("hat", drawn.children.getOrDefault("hat", PlainPart.empty()));
        }
        // The head of an illager is taller, and only it has a nose of its own.
        HEADS.put(head, illager || head.children.containsKey("nose") ? 5.0F : 4.0F);
        ModelPart root = new PlainPart(List.of(), parts);
        return switch (type) {
            case ILLAGER -> new IllagerModel<>(root);
            case HUMANOID_SKELETON -> new SkeletonModel<>(root);
            case HUMANOID_DROWNED -> new DrownedModel<>(root);
            default -> new HumanoidModel<>(root, RenderType::entityCutoutNoCull);
        };
    }

    private static void collect(ModelPart from, Map<String, ModelPart> parts) {
        from.children.forEach((name, part) -> {
            String limb = limb(name);
            if (limb != null) {
                parts.putIfAbsent(limb, part);
            }
        });
        if (parts.size() < LIMB_COUNT) {
            from.children.values().forEach(part -> collect(part, parts));
        }
    }
}
