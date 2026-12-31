package software.bernie.geckolib.model;
import net.minecraft.resources.ResourceLocation;
public abstract class GeoModel<T extends software.bernie.geckolib.core.animatable.GeoAnimatable> {
    public abstract ResourceLocation getModelResource(T animatable);
    public software.bernie.geckolib.cache.object.BakedGeoModel getBakedModel(ResourceLocation location) { return null; }
}
