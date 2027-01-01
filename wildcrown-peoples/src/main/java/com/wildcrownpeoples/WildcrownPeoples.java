package com.wildcrownpeoples;

import com.wildcrownpeoples.city.CityPiece;
import com.wildcrownpeoples.city.TreeCity;
import com.wildcrownpeoples.entity.Member;
import com.wildcrownpeoples.quest.QuestEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

@Mod(WildcrownPeoples.ID)
public final class WildcrownPeoples {
    public static final String ID = "wildcrownpeoples";

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ID);

    public static final Map<People, RegistryObject<EntityType<Member>>> TYPES = new EnumMap<>(People.class);
    private static final Map<People, RegistryObject<Item>> EGGS = new EnumMap<>(People.class);
    private static final int[][] EGG_COLOURS = {{0xC9A15A, 0x7A1F1F}, {0x22304A, 0xA3242A}, {0x2F6B35, 0xE8D9B0}};

    static {
        for (People people : People.values()) {
            RegistryObject<EntityType<Member>> type = ENTITIES.register(people.id(), () -> EntityType.Builder.<Member>of(Member::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build(ID + ":" + people.id()));
            TYPES.put(people, type);
            int[] colours = EGG_COLOURS[people.ordinal()];
            EGGS.put(people, ITEMS.register(people.id() + "_spawn_egg", () -> new ForgeSpawnEggItem(type, colours[0], colours[1], new Item.Properties())));
        }
    }

    public static final RegistryObject<StructureType<TreeCity>> TREE_CITY = STRUCTURES.register("tree_city", () -> () -> TreeCity.CODEC);
    public static final RegistryObject<StructurePieceType> CITY_PIECE = PIECES.register("tree_city", () -> (StructurePieceType.ContextlessType) CityPiece::new);

    public WildcrownPeoples() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
        bus.addListener(WildcrownPeoples::attributes);
        bus.addListener(WildcrownPeoples::tab);
        Talk.register();
        MinecraftForge.EVENT_BUS.register(GroupSpawner.class);
        MinecraftForge.EVENT_BUS.register(QuestEvents.class);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    public static People people(EntityType<?> type) {
        for (People people : People.values()) {
            if (TYPES.get(people).get() == type) {
                return people;
            }
        }
        throw new IllegalArgumentException("Not one of the peoples: " + type);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        TYPES.values().forEach(type -> event.put(type.get(), Member.attributes().build()));
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS)) {
            EGGS.values().forEach(event::accept);
        }
    }
}
