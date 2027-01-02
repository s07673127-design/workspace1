package com.modpackoptimizer;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies a fix only when its mod is installed and its switch is on. */
public final class OptimizerPlugin implements IMixinConfigPlugin {
    private record Fix(String mod, boolean on) {}

    private static final Fix DISK = new Fix(null, Settings.DISK_FEATURES);
    private static final Fix SUBTLE = new Fix("subtle_effects", Settings.SUBTLE_EFFECTS);
    private static final Fix RAGDOLL = new Fix("ragdollified", Settings.RAGDOLL_MODELS);
    private static final Fix SCALE = new Fix(null, Settings.WORLD_SCALE < 100 || Settings.GRAPHICS_LOAD);
    private static final Map<String, Fix> FIXES = Map.ofEntries(
            Map.entry("AllOfPredicateMixin", DISK),
            Map.entry("AnyOfPredicateMixin", DISK),
            Map.entry("CombiningPredicateMixin", DISK),
            Map.entry("DiskFeatureMixin", DISK),
            Map.entry("StateTestingPredicateMixin", DISK),
            Map.entry("WorldGenRegionMixin", DISK),
            Map.entry("HundredYearsWarMapMixin", new Fix("hundred_years_war", Settings.HYW_MAP)),
            Map.entry("HundredYearsWarMapRestMixin", new Fix("hundred_years_war", Settings.HYW_MAP_REST)),
            Map.entry("BetterTagsMixin", new Fix("bclib", Settings.BETTER_TAGS)),
            Map.entry("TansHugeTreesLockMixin", new Fix("tanshugetrees", Settings.TREES_LOCK)),
            Map.entry("TansHugeTreesDownloadMixin", new Fix("tanshugetrees", Settings.TREES_LOCK)),
            Map.entry("TerraForgedTilesMixin", new Fix("ultraterraforged", Settings.UTF_SHARED_CHUNKS > 0)),
            Map.entry("TerraForgedTileCacheMixin", new Fix("ultraterraforged", Settings.UTF_TILES < 256)),
            Map.entry("TerraForgedSparesMixin", new Fix("ultraterraforged", Settings.UTF_TILES < 256)),
            Map.entry("TerraForgedErosionMixin", new Fix("ultraterraforged", Settings.UTF_EROSION)),
            Map.entry("TerraForgedClimateMixin", new Fix("ultraterraforged", Settings.UTF_CLIMATE)),
            Map.entry("TerraForgedDropletsMixin", new Fix("ultraterraforged", Settings.UTF_DROPLETS && version("ultraterraforged").startsWith("1.0.4"))),
            Map.entry("PupfishSearchMixin", new Fix("ultraterraforged", Settings.UTF_PUPFISH && !version("alexsmobs").isEmpty())),
            Map.entry("StreamReadsMixin", new Fix("ultraterraforged", Settings.UTF_STREAMS && !version("streamsreflowing").isEmpty())),
            Map.entry("TerraForgedLookupMixin", new Fix("ultraterraforged", Settings.UTF_STREAMS && !version("streamsreflowing").isEmpty())),
            Map.entry("TerraForgedLookingMixin", new Fix("ultraterraforged", Settings.UTF_STREAMS && !version("streamsreflowing").isEmpty())),
            Map.entry("ToughAsNailsFillMixin", new Fix("toughasnails", Settings.TAN_FILL)),
            Map.entry("ToughAsNailsPlayerMixin", new Fix("toughasnails", Settings.TAN_TICKS > 1)),
            Map.entry("ThinAirMixin", new Fix("thinair", Settings.THIN_AIR_TICKS > 1)),
            Map.entry("ThinAirScanMixin", new Fix("thinair", Settings.THIN_AIR_SCAN)),
            Map.entry("EntitySelectorMixin", new Fix(null, Settings.SELECTORS)),
            Map.entry("SubtleBlocksMixin", new Fix("subtle_effects", Settings.SUBTLE_BLOCKS)),
            Map.entry("WindowObserverMixin", new Fix("dynamic_fps", Settings.PICTURE)),
            Map.entry("DynamicFpsDrawMixin", new Fix("dynamic_fps", Settings.PICTURE)),
            Map.entry("TerraBlenderTwiceMixin", new Fix("elysium_api", Settings.BIOME_TWICE && !version("terrablender").isEmpty())),
            Map.entry("WorldScaleFrameMixin", SCALE),
            Map.entry("WorldScalePictureMixin", SCALE),
            Map.entry("WorldScaleWindowMixin", SCALE),
            Map.entry("WorldScaleOutlineMixin", SCALE),
            Map.entry("EdgeOfLandClientMixin", new Fix(null, Settings.UNFINISHED_LAND)),
            Map.entry("EdgeOfLandMixin", new Fix(null, Settings.UNFINISHED_LAND)),
            Map.entry("UnfinishedLandMixin", new Fix(null, Settings.UNFINISHED_LAND)),
            Map.entry("ModelManagerMixin", new Fix(null, Settings.MODEL_LEFTOVERS)),
            Map.entry("McaNewcomersMixin", new Fix("mca", Settings.MCA_NEWCOMERS)),
            Map.entry("SubtleGeyserMixin", new Fix("subtle_effects", Settings.SUBTLE_BLOCKS)),
            Map.entry("SoftImprintsMixin", new Fix("softimprints", Settings.SOFT_IMPRINTS)),
            Map.entry("SoftImprintsConfigMixin", new Fix("softimprints", Settings.SOFT_IMPRINTS_WORDS)),
            Map.entry("JeiGrindstoneMixin", new Fix("jei", Settings.JEI_GRINDSTONE)),
            Map.entry("JeiGrindstoneMenuMixin", new Fix("jei", Settings.JEI_GRINDSTONE)),
            Map.entry("SubtleBiomeMixin", SUBTLE),
            Map.entry("SubtleFireflyMixin", SUBTLE),
            Map.entry("CinematicArmorMixin", new Fix("cinematic", Settings.CINEMATIC_ARMOR)),
            Map.entry("RagdollMixin", RAGDOLL),
            Map.entry("MinecraftFrameMixin", new Fix(null, Settings.PICTURE)),
            Map.entry("RagdollSnapshotMixin", RAGDOLL),
            Map.entry("BlurSceneMixin", new Fix("blur", Settings.CINEMATIC_BLUR && !version("cinematic").isEmpty())),
            Map.entry("AmbientSoundsMixin", new Fix("ambientsounds", Settings.AMBIENT_MILLIS > 0)));
    private static final Set<String> ACTIVE = new TreeSet<>();

    private static String version(String mod) {
        var file = LoadingModList.get().getModFileById(mod);
        return file == null ? "" : file.versionString();
    }

    static synchronized String active() {
        return String.join(", ", ACTIVE);
    }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        Fix fix = FIXES.get(mixin.substring(mixin.lastIndexOf('.') + 1));
        return fix != null && fix.on && (fix.mod == null || LoadingModList.get().getModFileById(fix.mod) != null);
    }

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        synchronized (OptimizerPlugin.class) {
            ACTIVE.add(mixin.substring(mixin.lastIndexOf('.') + 1).replace("Mixin", ""));
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
