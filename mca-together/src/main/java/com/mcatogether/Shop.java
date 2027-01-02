package com.mcatogether;

import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The cloth shop and the tavern: the counter, the people who sell there, what they sell, and its place in the villages. */
public final class Shop {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, McaTogether.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, McaTogether.ID);
    private static final DeferredRegister<PoiType> PLACES = DeferredRegister.create(ForgeRegistries.POI_TYPES, McaTogether.ID);
    private static final DeferredRegister<VillagerProfession> JOBS = DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, McaTogether.ID);

    public static final RegistryObject<Block> COUNTER = BLOCKS.register("cloth_counter",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));
    public static final RegistryObject<Item> COUNTER_ITEM = ITEMS.register("cloth_counter", () -> new BlockItem(COUNTER.get(), new Item.Properties()));
    public static final RegistryObject<Item> OUTFIT = ITEMS.register("outfit", () -> new OutfitItem(new Item.Properties().stacksTo(1)));
    private static final ResourceKey<PoiType> PLACE = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, McaTogether.id("cloth_shop"));
    public static final RegistryObject<VillagerProfession> SELLER = JOBS.register("cloth_seller", () -> new VillagerProfession("cloth_seller",
            place -> place.is(PLACE), place -> place.is(PLACE), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_SHEPHERD));

    /** Hangs in the tavern; by this it is found. */
    public static final RegistryObject<Block> MENU = BLOCKS.register("tavern_menu", MenuBoard::new);
    public static final RegistryObject<Item> MENU_ITEM = ITEMS.register("tavern_menu", () -> new BlockItem(MENU.get(), new Item.Properties()));
    private static final ResourceKey<PoiType> TAVERN = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, McaTogether.id("tavern"));

    private static final String DAY = "McaTogetherStock";

    private Shop() {
    }

    static void register(IEventBus bus) {
        PLACES.register("cloth_shop", () -> new PoiType(ImmutableSet.copyOf(COUNTER.get().getStateDefinition().getPossibleStates()), 1, 1));
        PLACES.register("tavern", () -> new PoiType(ImmutableSet.copyOf(MENU.get().getStateDefinition().getPossibleStates()), 0, 1));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        PLACES.register(bus);
        JOBS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(COUNTER_ITEM);
                event.accept(MENU_ITEM);
            }
        });
    }

    public static boolean isSeller(AbstractVillager who) {
        return who instanceof Villager villager && villager.getVillagerData().getProfession() == SELLER.get();
    }

    @Nullable
    static BlockPos nearest(ServerLevel level, BlockPos from, int far) {
        Optional<BlockPos> place = level.getPoiManager().findClosest(type -> type.is(PLACE), from, far, PoiManager.Occupancy.ANY);
        return place.orElse(null);
    }

    @Nullable
    static BlockPos tavern(ServerLevel level, BlockPos from, int far) {
        return level.getPoiManager().findClosest(type -> type.is(TAVERN), from, far, PoiManager.Occupancy.ANY).orElse(null);
    }

    // ---- what they sell --------------------------------------------------------------------------------------------

    /** Every morning there are other outfits, and everything is there again. */
    static void tick(AbstractVillager who) {
        if (who.tickCount % 40 != 0 || who.isTrading() || !isSeller(who)) {
            return;
        }
        int day = (int) (who.level().getDayTime() / 24000);
        if (who.getPersistentData().contains(DAY) && who.getPersistentData().getInt(DAY) == day && who.getOffers().size() >= 4) {
            return;
        }
        who.getPersistentData().putInt(DAY, day);
        MerchantOffers offers = who.getOffers();
        offers.clear();
        for (String[] each : new String[][]{{"medieval_shirt", "5"}, {"medieval_trousers", "5"}, {"medieval_underpants", "2"}, {"medieval_bra", "2"}}) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("realisticlife", each[0]));
            if (item != null && item != Items.AIR) {
                offers.add(offer(Integer.parseInt(each[1]), new ItemStack(item)));
            }
        }
        for (boolean woman : new boolean[]{true, false}) {
            for (String clothes : Outfits.some(who.getRandom(), woman, 5)) {
                offers.add(offer(6 + Math.floorMod(clothes.hashCode(), 5), OutfitItem.of(clothes)));
            }
        }
    }

    private static MerchantOffer offer(int emeralds, ItemStack what) {
        return new MerchantOffer(new ItemStack(Items.EMERALD, emeralds), what, 16, 2, 0);
    }

    // ---- in the villages -------------------------------------------------------------------------------------------

    /** Village houses of the game and of other mods are in lists with such a name; the shop becomes one more of them. */
    static void build(MinecraftServer server) {
        boolean taverns = Config.TAVERNS.get() && ModList.get().isLoaded("cfm");
        if (!Config.SHOPS.get() && !taverns) {
            return;
        }
        var pools = server.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        for (var entry : pools.entrySet()) {
            String path = entry.getKey().location().getPath();
            if (!path.contains("village") || !path.matches(".*[/_]houses?") || path.contains("zombie") || path.contains("abandoned")
                    || path.contains("underground") || path.contains("piglin") || path.contains("crimson") || path.contains("warped") || path.contains("end") && entry.getKey().location().getNamespace().equals("betterend")) {
                continue;
            }
            String style = path.contains("desert") || path.contains("badlands") || path.contains("mesa") || path.contains("beach") ? "desert"
                    : path.contains("savanna") ? "savanna" : path.contains("snow") || path.contains("ice") || path.contains("christmas") ? "snowy"
                    : path.contains("taiga") || path.contains("spruce") || path.contains("mountain") || path.contains("alpine") ? "taiga" : "plains";
            // The game itself misspells the name of the entrance in the snow.
            for (String each : style.equals("snowy") ? new String[]{"snowy", "snowy_old"} : new String[]{style}) {
                int houses = templates(entry.getValue()).size();
                if (Config.SHOPS.get()) {
                    add(entry.getValue(), "cloth_shop_" + each, houses, Config.SHOP_SHARE.get());
                }
                if (taverns) {
                    add(entry.getValue(), "tavern_" + each, houses, 10);
                }
            }
        }
    }

    /** Right in front of the player, with the door to them. */
    static int placeTavern(ServerPlayer player) {
        if (!ModList.get().isLoaded("cfm")) {
            player.sendSystemMessage(Component.translatable("chat.mcatogether.tavern.cfm"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        String biome = level.getBiome(player.blockPosition()).unwrapKey().map(key -> key.location().getPath()).orElse("");
        String style = biome.contains("desert") || biome.contains("badlands") ? "desert" : biome.contains("savanna") ? "savanna"
                : biome.contains("snow") || biome.contains("frozen") || biome.contains("ice") ? "snowy" : biome.contains("taiga") ? "taiga" : "plains";
        StructureTemplate house = level.getStructureManager().getOrCreate(McaTogether.id("tavern_" + style));
        // The door of the building is in the north, with the doorstep at 5, 1, 0.
        Rotation turn = switch (player.getDirection()) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos door = player.blockPosition().relative(player.getDirection(), 2);
        BlockPos at = door.subtract(StructureTemplate.transform(new BlockPos(5, 1, 0), Mirror.NONE, turn, BlockPos.ZERO));
        house.placeInWorld(level, at, at, new StructurePlaceSettings().setRotation(turn).addProcessor(JigsawReplacementProcessor.INSTANCE), level.random, Block.UPDATE_CLIENTS);
        player.sendSystemMessage(Component.translatable("chat.mcatogether.tavern.built"));
        return 1;
    }

    /** Whether the village that this thread is just planning has its tavern. */
    private static final ThreadLocal<Boolean> STANDS = ThreadLocal.withInitial(() -> false);

    public static void begin() {
        STANDS.set(false);
    }

    private static boolean isTavern(StructurePoolElement element) {
        return element.toString().contains(McaTogether.ID + ":tavern_");
    }

    public static void stands(StructurePoolElement element) {
        if (isTavern(element)) {
            STANDS.set(true);
        }
    }

    /** The order in which the houses are tried on a plot. */
    public static List<StructurePoolElement> tavernFirst(List<StructurePoolElement> houses) {
        List<StructurePoolElement> taverns = new ArrayList<>();
        List<StructurePoolElement> others = new ArrayList<>(houses.size());
        for (StructurePoolElement house : houses) {
            if (!isTavern(house)) {
                others.add(house);
            } else if (!taverns.contains(house)) {
                taverns.add(house);
            }
        }
        if (taverns.isEmpty()) {
            return houses;
        }
        if (!STANDS.get()) {
            others.addAll(0, taverns);
        }
        return others;
    }

    /** Where there would be another one there is an empty plot. */
    public static PiecesContainer onlyOne(PiecesContainer all) {
        List<StructurePiece> pieces = new ArrayList<>();
        java.util.Set<String> found = new java.util.HashSet<>();
        for (StructurePiece piece : all.pieces()) {
            String house = piece instanceof PoolElementStructurePiece element ? element.getElement().toString() : "";
            String ours = house.contains(McaTogether.ID + ":cloth_shop") ? "shop" : house.contains(McaTogether.ID + ":tavern") ? "tavern" : null;
            if (ours == null || found.add(ours)) {
                pieces.add(piece);
            }
        }
        return pieces.size() == all.pieces().size() ? all : new PiecesContainer(pieces);
    }

    public static int shops(StructureTemplatePool pool) {
        return (int) templates(pool).stream().filter(piece -> piece.toString().contains(McaTogether.ID)).count();
    }

    @SuppressWarnings("unchecked")
    private static List<StructurePoolElement> templates(StructureTemplatePool pool) {
        for (Field field : StructureTemplatePool.class.getDeclaredFields()) {
            try {
                field.setAccessible(true);
                if (field.get(pool) instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof StructurePoolElement) {
                    return (List<StructurePoolElement>) list;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return new ArrayList<>();
    }

    private static void add(StructureTemplatePool pool, String name, int houses, int share) {
        List<StructurePoolElement> templates = templates(pool);
        if (templates.isEmpty()) {
            return;
        }
        StructurePoolElement shop = StructurePoolElement.single(McaTogether.ID + ":" + name).apply(StructureTemplatePool.Projection.RIGID);
        int weight = Math.max(1, Math.round(houses * share / (100F - share)));
        for (int i = 0; i < weight; i++) {
            templates.add(shop);
        }
        // The same with its weight: other mods make the list above anew out of this one.
        for (Field field : StructureTemplatePool.class.getDeclaredFields()) {
            try {
                field.setAccessible(true);
                if (field.get(pool) instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Pair<?, ?>) {
                    List<Object> more = new ArrayList<>(list);
                    more.add(Pair.of(shop, weight));
                    field.set(pool, more);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
