package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.BiomeCentres;
import com.pandaismyname1.ultraterraforged.world.worldgen.continent.Continent;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Noise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** See {@link BiomeCentres}. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.climate.BiomeNoise", remap = false)
abstract class TerraForgedClimateMixin {
    @Unique private final ThreadLocal<BiomeCentres[]> modpackoptimizer$centres = ThreadLocal.withInitial(BiomeCentres::four);

    @Redirect(method = "apply(Lcom/pandaismyname1/ultraterraforged/world/worldgen/cell/Cell;FFFFZ)V", remap = false, at = @At(value = "INVOKE", ordinal = 2, remap = false,
            target = "Lcom/pandaismyname1/ultraterraforged/world/worldgen/noise/module/Noise;compute(FFI)F"))
    private float modpackoptimizer$moisture(Noise noise, float x, float z, int seed) {
        BiomeCentres centres = modpackoptimizer$centres.get()[0];
        return centres.find(x, z) ? centres.found() : centres.keep(noise.compute(x, z, seed));
    }

    @Redirect(method = "apply(Lcom/pandaismyname1/ultraterraforged/world/worldgen/cell/Cell;FFFFZ)V", remap = false, at = @At(value = "INVOKE", ordinal = 3, remap = false,
            target = "Lcom/pandaismyname1/ultraterraforged/world/worldgen/noise/module/Noise;compute(FFI)F"))
    private float modpackoptimizer$temperature(Noise noise, float x, float z, int seed) {
        BiomeCentres centres = modpackoptimizer$centres.get()[1];
        return centres.find(x, z) ? centres.found() : centres.keep(noise.compute(x, z, seed));
    }

    @Redirect(method = "apply(Lcom/pandaismyname1/ultraterraforged/world/worldgen/cell/Cell;FFFFZ)V", remap = false, at = @At(value = "INVOKE", ordinal = 4, remap = false,
            target = "Lcom/pandaismyname1/ultraterraforged/world/worldgen/noise/module/Noise;compute(FFI)F"))
    private float modpackoptimizer$region(Noise noise, float x, float z, int seed) {
        BiomeCentres centres = modpackoptimizer$centres.get()[2];
        return centres.find(x, z) ? centres.found() : centres.keep(noise.compute(x, z, seed));
    }

    @Redirect(method = "apply(Lcom/pandaismyname1/ultraterraforged/world/worldgen/cell/Cell;FFFFZ)V", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/pandaismyname1/ultraterraforged/world/worldgen/continent/Continent;getLandValue(FF)F"))
    private float modpackoptimizer$land(Continent continent, float x, float z) {
        BiomeCentres centres = modpackoptimizer$centres.get()[3];
        return centres.find(x, z) ? centres.found() : centres.keep(continent.getLandValue(x, z));
    }
}
