package com.wildcrown.guide;

import java.util.Optional;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(WildcrownGuide.ID)
public final class WildcrownGuide {
    public static final String ID = "wildcrownguide";
    /** The starter books this guide stands in for. */
    public static final Set<ResourceLocation> STARTER_BOOKS = Set.of(
            new ResourceLocation("hundred_years_war", "conquerors_manual"),
            new ResourceLocation("starcatcher", "starcatcher_guide"),
            new ResourceLocation("alexsmobs", "animal_dictionary"),
            new ResourceLocation("unearthed_journey", "journey_guide"));

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> GUIDE = ITEMS.register("guide", () -> new GuideItem(new Item.Properties().stacksTo(1), ""));
    /** The second book: pillagers, bandits, factions, companions, Piglins and Endermen. */
    public static final RegistryObject<Item> PEOPLES = ITEMS.register("peoples", () -> new GuideItem(new Item.Properties().stacksTo(1), "peoples_"));

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public WildcrownGuide() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
                event.accept(GUIDE);
                event.accept(PEOPLES);
            }
        });
        CHANNEL.registerMessage(0, OpenOriginal.class, OpenOriginal::write, OpenOriginal::read, OpenOriginal::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** The server's half of opening one of the original books from the guide in the player's hand. */
    public record OpenOriginal(ResourceLocation book, InteractionHand hand) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(book);
            buffer.writeEnum(hand);
        }

        static OpenOriginal read(FriendlyByteBuf buffer) {
            return new OpenOriginal(buffer.readResourceLocation(), buffer.readEnum(InteractionHand.class));
        }

        void handle(java.util.function.Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> {
                ServerPlayer player = context.get().getSender();
                Item item = ForgeRegistries.ITEMS.getValue(book);
                if (player != null && item != null && STARTER_BOOKS.contains(book) && player.getItemInHand(hand).is(GUIDE.get())) {
                    item.use(player.level(), player, hand);
                }
            });
            context.get().setPacketHandled(true);
        }
    }
}
