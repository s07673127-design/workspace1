package com.netherweather.client.render;

import com.netherweather.NetherWeather;
import net.minecraftforge.fml.ModList;

import java.util.function.BooleanSupplier;

/** Shader packs replace the pipeline that the full-screen passes rely on, so those rest while a pack is active. */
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
            NetherWeather.LOGGER.warn("Oculus is installed, but its API was not found", e);
            return () -> false;
        }
    }
}
