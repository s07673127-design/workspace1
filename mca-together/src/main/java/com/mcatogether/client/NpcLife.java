package com.mcatogether.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** MCA NPC Life bends the limbs of villagers in its own way. While a scene runs its bends have to rest, or there would be two forearms. */
final class NpcLife {
    @Nullable
    private static final MethodHandle CLEAR = find();

    private NpcLife() {
    }

    static void rest(HumanoidModel<?> model) {
        if (CLEAR != null) {
            try {
                CLEAR.invokeExact((Object) model);
            } catch (Throwable broken) {
                throw new IllegalStateException("Could not pause the walk of MCA NPC Life", broken);
            }
        }
    }

    @Nullable
    private static MethodHandle find() {
        if (!ModList.get().isLoaded("mcanpclife")) {
            return null;
        }
        try {
            Class<?> access = Class.forName("com.xaviercodes.mcanpclife.client.VillagerWalk$ModelAccess");
            Class<?> walk = Class.forName("com.xaviercodes.mcanpclife.client.VillagerWalk");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodHandle clear = MethodHandles.filterReturnValue(lookup.findVirtual(access, "mcanpclife$walk", MethodType.methodType(walk)),
                    lookup.findVirtual(walk, "clear", MethodType.methodType(void.class))).asType(MethodType.methodType(void.class, Object.class));
            MethodHandle is = lookup.findVirtual(Class.class, "isInstance", MethodType.methodType(boolean.class, Object.class)).bindTo(access);
            return MethodHandles.guardWithTest(is, clear, MethodHandles.empty(MethodType.methodType(void.class, Object.class)));
        } catch (ReflectiveOperationException | LinkageError changed) {
            LogUtils.getLogger().warn("MCA NPC Life has changed; its villagers may bend twice during interactions", changed);
            return null;
        }
    }
}
