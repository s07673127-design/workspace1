package com.deadlywildlife;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

@Mod(DeadlyWildlife.ID)
public final class DeadlyWildlife {
    public static final String ID = "deadlywildlife";
    /** Places of their own, so that these animals never take the places of other mobs. */
    public static final MobCategory LAND = MobCategory.create("DEADLY_LAND", "deadly_land", 9, false, false, 96);
    public static final MobCategory WATER = MobCategory.create("DEADLY_WATER", "deadly_water", 7, false, false, 96);

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final Map<String, RegistryObject<EntityType<DeadlyAnimal>>> TYPES = new LinkedHashMap<>();
    private static final Map<EntityType<?>, Species> SPECIES = new HashMap<>();
    private static final Map<String, RegistryObject<SoundEvent>> VOICES = new HashMap<>();
    private static final Map<String, RegistryObject<Item>> EGGS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<MobEffect>> VENOMS = new LinkedHashMap<>();

    public static final ResourceKey<DamageType> VENOM_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, id("venom"));
    public static final ResourceKey<DamageType> SHOCK_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, id("shock"));

    static {
        for (Species species : Species.ALL) {
            RegistryObject<EntityType<DeadlyAnimal>> type = ENTITIES.register(species.id, () -> {
                EntityType<DeadlyAnimal> built = EntityType.Builder.of(DeadlyAnimal::new, species.swims() ? WATER : LAND)
                        .sized(species.width, species.height).clientTrackingRange(8).build(ID + ":" + species.id);
                SPECIES.put(built, species);
                return built;
            });
            TYPES.put(species.id, type);
            EGGS.put(species.id, ITEMS.register(species.id + "_spawn_egg", () -> new ForgeSpawnEggItem(type, species.egg[0], species.egg[1], new Item.Properties())));
            for (String event : new String[] {"ambient", "warn", "attack", "hurt", "death"}) {
                String name = species.id + "." + event;
                VOICES.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name))));
            }
        }
        VENOMS.put("neurotoxin", EFFECTS.register("neurotoxin", () -> new Venom(0x6A3FA0, new int[] {60, 40, 25, 16}, -.12, -.10, 0, 0)));
        VENOMS.put("hemotoxin", EFFECTS.register("hemotoxin", () -> new Venom(0xA01818, new int[] {50, 35, 24, 16}, -.05, 0, 0, 0)));
        VENOMS.put("cytotoxin", EFFECTS.register("cytotoxin", () -> new Venom(0x5F6B1F, new int[] {90, 60, 40, 30}, 0, 0, 0, -3)));
        VENOMS.put("cardiotoxin", EFFECTS.register("cardiotoxin", () -> new Venom(0x7A1F45, new int[] {70, 45, 30, 20}, -.10, -.05, -.10, 0)));
        VENOMS.put("agony", EFFECTS.register("agony", () -> new Venom(0xD8701C, null, -.12, -.08, -.18, 0)));
        TABS.register("animals", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.deadlywildlife"))
                .icon(() -> new ItemStack(EGGS.get("king_cobra").get()))
                .displayItems((parameters, output) -> EGGS.values().forEach(egg -> output.accept(egg.get()))).build());
    }

    public DeadlyWildlife() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        EFFECTS.register(bus);
        TABS.register(bus);
        bus.addListener(DeadlyWildlife::attributes);
        bus.addListener(DeadlyWildlife::placements);
        MinecraftForge.EVENT_BUS.register(Events.class);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    public static Species species(EntityType<?> type) {
        return SPECIES.get(type);
    }

    public static SoundEvent voice(Species species, String event) {
        return VOICES.get(species.id + "." + event).get();
    }

    public static DamageSource damage(Level level, ResourceKey<DamageType> type, @Nullable Entity from) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), from);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        TYPES.values().forEach(type -> event.put(type.get(), DeadlyAnimal.attributes(species(type.get())).build()));
    }

    private static void placements(SpawnPlacementRegisterEvent event) {
        TYPES.values().forEach(type -> {
            Species species = species(type.get());
            SpawnPlacements.Type place = species.swims() ? SpawnPlacements.Type.IN_WATER : SpawnPlacements.Type.ON_GROUND;
            event.register(type.get(), place, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, DeadlyAnimal::canAppear, SpawnPlacementRegisterEvent.Operation.REPLACE);
        });
    }
}
