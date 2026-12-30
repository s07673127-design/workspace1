package com.collidingplanets.client.render;

import com.collidingplanets.CollidingPlanets;
import net.minecraftforge.fml.ModList;

import java.util.function.BooleanSupplier;

/** Shader packs paint their own sky at the end of the picture, so ours has to come after it. */
final class ShaderPackCheck {
    private static final BooleanSupplier IN_USE = find();

    private ShaderPackCheck() {
    }

    static boolean isPackActive() {
        return IN_USE.getAsBoolean();
    }

    private static BooleanSupplier find() {
        if (!ModList.get().isLoaded("oculus")) {
            return () -> false;
        }
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = type.getMethod("getInstance").invoke(null);
            var method = type.getMethod("isShaderPackInUse");
            return () -> {
                try {
                    return (boolean) method.invoke(api);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException e) {
            CollidingPlanets.LOGGER.warn("Oculus is installed, but its API was not found", e);
            return () -> false;
        }
    }
}
