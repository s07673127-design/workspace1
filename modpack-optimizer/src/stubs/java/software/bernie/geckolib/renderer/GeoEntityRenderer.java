package software.bernie.geckolib.renderer;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
public abstract class GeoEntityRenderer<T extends Entity & GeoAnimatable> extends net.minecraft.client.renderer.entity.EntityRenderer<T> {
    protected GeoEntityRenderer() { super(null); }
    public software.bernie.geckolib.model.GeoModel<T> getGeoModel() { return null; }
}
