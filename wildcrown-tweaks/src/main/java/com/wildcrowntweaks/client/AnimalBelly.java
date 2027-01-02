package com.wildcrowntweaks.client;

import com.wildcrowntweaks.WildcrownTweaks;
import com.wildcrowntweaks.mobs.Expecting;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Animal;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * An animal that is expecting gets rounder from day to day. The trunk of its own model is made wider and deeper for this one
 * picture, together with wool and saddle, so it works with every texture. Models that are not made of the parts of Minecraft stay as they are.
 */
@Mod.EventBusSubscriber(modid = WildcrownTweaks.MOD_ID, value = Dist.CLIENT)
public final class AnimalBelly {
    private static final Map<LivingEntityRenderer<?, ?>, List<EntityModel<?>>> MODELS = new WeakHashMap<>();
    private static final Map<EntityModel<?>, Trunk> TRUNKS = new WeakHashMap<>();
    private static final List<Changed> CHANGED = new ArrayList<>();

    /** The largest part of a model. {@code top} and {@code back} are the edges that face up when the part lies or stands. */
    private record Trunk(ModelPart part, float top, float back) {
    }

    private record Changed(ModelPart part, float x, float y, float z, float height) {
    }

    private AnimalBelly() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderLivingEvent.Pre<?, ?> event) {
        restore();
        int progress = event.getEntity() instanceof Animal animal && !animal.isBaby() ? Expecting.seen(animal) : -1;
        if (progress < 0) {
            return;
        }
        float size = 0.35F + 0.65F * progress / 100;
        for (EntityModel<?> model : MODELS.computeIfAbsent(event.getRenderer(), AnimalBelly::models)) {
            Trunk trunk = TRUNKS.computeIfAbsent(model, AnimalBelly::trunk);
            ModelPart part = trunk.part;
            if (part == null) {
                continue;
            }
            CHANGED.add(new Changed(part, part.xScale, part.yScale, part.zScale, part.y));
            float deep = 1 + 0.28F * size;
            part.xScale *= 1 + 0.38F * size;
            // The back stays where it is, so that only the belly hangs lower.
            if (Math.abs(Mth.cos(part.xRot)) < 0.5F) {
                part.zScale *= deep;
                part.y += trunk.back * (deep - 1);
            } else {
                part.yScale *= deep;
                part.y -= trunk.top * (deep - 1);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderLivingEvent.Post<?, ?> event) {
        restore();
    }

    private static void restore() {
        for (Changed each : CHANGED) {
            each.part.xScale = each.x;
            each.part.yScale = each.y;
            each.part.zScale = each.z;
            each.part.y = each.height;
        }
        CHANGED.clear();
    }

    /** The model itself and those of its layers, such as wool. */
    private static List<EntityModel<?>> models(LivingEntityRenderer<?, ?> renderer) {
        List<EntityModel<?>> models = new ArrayList<>();
        models.add(renderer.getModel());
        for (Object value : values(renderer, LivingEntityRenderer.class, List.class)) {
            for (Object layer : (List<?>) value) {
                for (Object model : values(layer, Object.class, EntityModel.class)) {
                    if (!models.contains(model)) {
                        models.add((EntityModel<?>) model);
                    }
                }
            }
        }
        return models;
    }

    private static Trunk trunk(EntityModel<?> model) {
        List<ModelPart> parts = new ArrayList<>();
        if (model instanceof HierarchicalModel<?> whole) {
            whole.root().getAllParts().forEach(parts::add);
        } else {
            for (Object part : values(model, Object.class, ModelPart.class)) {
                parts.add((ModelPart) part);
            }
        }
        Trunk best = new Trunk(null, 0, 0);
        float most = 0;
        for (ModelPart part : parts) {
            for (Object cubes : values(part, Object.class, List.class)) {
                for (Object each : (Collection<?>) cubes) {
                    if (each instanceof ModelPart.Cube cube) {
                        float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
                        if (volume > most) {
                            most = volume;
                            best = new Trunk(part, cube.minY, cube.maxZ);
                        }
                    }
                }
            }
        }
        return best;
    }

    /** Looked up by kind and not by name, as names differ between the game and a workshop. */
    private static List<Object> values(Object owner, Class<?> last, Class<?> kind) {
        List<Object> found = new ArrayList<>();
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && kind.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        Object value = field.get(owner);
                        if (value != null) {
                            found.add(value);
                        }
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        WildcrownTweaks.LOGGER.debug("{} stays as it is", field, e);
                    }
                }
            }
            if (type == last) {
                break;
            }
        }
        return found;
    }
}
