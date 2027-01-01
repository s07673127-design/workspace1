package com.mcatogether.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Immersive Melodies raises the instrument by itself, but other animation mods lay the arms of players down again. */
final class Playing {
    @Nullable
    private static final MethodHandle POSE = find();

    private Playing() {
    }

    static void pose(HumanoidModel<?> model, LivingEntity entity) {
        if (POSE != null) {
            try {
                POSE.invokeExact((HumanoidModel) model, entity);
            } catch (Throwable broken) {
                throw new IllegalStateException("Could not raise the instrument of Immersive Melodies", broken);
            }
        }
    }

    @Nullable
    private static MethodHandle find() {
        if (!ModList.get().isLoaded("immersive_melodies")) {
            return null;
        }
        try {
            String base = "immersive_melodies.client.animation.";
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> accessor = Class.forName(base + "accessors.ModelAccessor");
            MethodHandle create = lookup.findConstructor(Class.forName(base + "accessors.BipedModelAccessor"),
                    MethodType.methodType(void.class, HumanoidModel.class, LivingEntity.class));
            MethodHandle set = lookup.findStatic(Class.forName(base + "EntityModelAnimator"), "setAngles", MethodType.methodType(void.class, accessor));
            return MethodHandles.filterReturnValue(create.asType(create.type().changeReturnType(accessor)), set);
        } catch (ReflectiveOperationException | LinkageError changed) {
            LogUtils.getLogger().warn("Immersive Melodies has changed; the player may hold the instrument low while playing together", changed);
            return null;
        }
    }
}
