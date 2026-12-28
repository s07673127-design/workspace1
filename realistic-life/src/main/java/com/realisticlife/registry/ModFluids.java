package com.realisticlife.registry;

import com.realisticlife.RealisticLife;
import com.realisticlife.world.UrineFluid;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;

public final class ModFluids {
    private static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, RealisticLife.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, RealisticLife.MOD_ID);

    public static final RegistryObject<FluidType> TYPE = TYPES.register("urine", () -> new FluidType(
            FluidType.Properties.create().fallDistanceModifier(0.0F).canExtinguish(true).supportsBoating(true)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)) {
        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new Look());
        }
    });
    public static final RegistryObject<FlowingFluid> SOURCE =
            FLUIDS.register("urine", () -> new UrineFluid.Source(properties()));
    public static final RegistryObject<FlowingFluid> FLOWING =
            FLUIDS.register("flowing_urine", () -> new UrineFluid.Flowing(properties()));
    public static final RegistryObject<Item> BUCKET = ModItems.ITEMS.register("urine_bucket", () ->
            new BucketItem(SOURCE, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private ModFluids() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(TYPE, SOURCE, FLOWING).block(ModBlocks.URINE).bucket(BUCKET);
    }

    /** Vanilla's water textures with a yellow tint. Only loaded on clients. */
    private static final class Look implements IClientFluidTypeExtensions {
        private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still");
        private static final ResourceLocation FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");

        @Override
        public ResourceLocation getStillTexture() {
            return STILL;
        }

        @Override
        public ResourceLocation getFlowingTexture() {
            return FLOW;
        }

        @Override
        public int getTintColor() {
            return 0xE6F0D23C;
        }
    }
}
