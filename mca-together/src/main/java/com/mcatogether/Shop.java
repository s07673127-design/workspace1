package com.mcatogether;

import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The cloth shop: its counter, the people who sell there, what they sell, and its place in the villages. */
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

    private static final String DAY = "McaTogetherStock";

    private Shop() {
    }

    static void register(IEventBus bus) {
        PLACES.register("cloth_shop", () -> new PoiType(ImmutableSet.copyOf(COUNTER.get().getStateDefinition().getPossibleStates()), 1, 1));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        PLACES.register(bus);
        JOBS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(COUNTER_ITEM);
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
        if (!Config.SHOPS.get()) {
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
            add(entry.getValue(), style);
            if (style.equals("snowy")) {
                add(entry.getValue(), "snowy_old"); // the game itself misspells the name of the entrance there
            }
        }
    }

    /** Where there would be another one there is an empty plot. */
    public static PiecesContainer onlyOne(PiecesContainer all) {
        List<StructurePiece> pieces = new ArrayList<>();
        boolean found = false;
        for (StructurePiece piece : all.pieces()) {
            boolean shop = piece instanceof PoolElementStructurePiece house && house.getElement().toString().contains(McaTogether.ID + ":cloth_shop");
            if (!shop || !found) {
                pieces.add(piece);
            }
            found |= shop;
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

    private static void add(StructureTemplatePool pool, String style) {
        List<StructurePoolElement> templates = templates(pool);
        if (templates.isEmpty()) {
            return;
        }
        StructurePoolElement shop = StructurePoolElement.single(McaTogether.ID + ":cloth_shop_" + style).apply(StructureTemplatePool.Projection.RIGID);
        int weight = Math.max(1, Math.round(templates.size() * Config.SHOP_SHARE.get() / (100F - Config.SHOP_SHARE.get())));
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
