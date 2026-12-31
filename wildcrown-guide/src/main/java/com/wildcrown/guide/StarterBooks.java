package com.wildcrown.guide;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The first time a player joins with this mod, the guide takes the place of the starter books. Each mod hands its book out at a
 * moment of its own, so the inventory is watched for a few seconds. Books found or crafted later are left alone.
 */
@Mod.EventBusSubscriber(modid = WildcrownGuide.ID)
public final class StarterBooks {
    static final int WATCH_TICKS = 200;
    private static final String DONE = "wildcrownguide:given";
    private static final String PEOPLES_DONE = "wildcrownguide:peoples_given";
    private static final Map<UUID, Integer> WATCHED = new ConcurrentHashMap<>();

    private StarterBooks() {}

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!persisted(player).getBoolean(DONE)) {
                WATCHED.put(player.getUUID(), WATCH_TICKS);
            }
            giveOnce(player, PEOPLES_DONE, WildcrownGuide.PEOPLES.get());
        }
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || WATCHED.isEmpty()) {
            return;
        }
        Integer left = WATCHED.get(player.getUUID());
        if (left == null) {
            return;
        }
        removeBooks(player);
        // One tick after joining every listener for the join has run.
        if (left == WATCH_TICKS - 1) {
            giveOnce(player, DONE, WildcrownGuide.GUIDE.get());
        }
        if (left <= 0) {
            WATCHED.remove(player.getUUID());
        } else {
            WATCHED.put(player.getUUID(), left - 1);
        }
    }

    static void giveOnce(ServerPlayer player, String done, Item book) {
        CompoundTag data = persisted(player);
        if (data.getBoolean(done)) {
            return;
        }
        data.putBoolean(done, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        if (!player.getInventory().contains(new ItemStack(book))) {
            ItemStack guide = new ItemStack(book);
            if (!player.getInventory().add(guide)) {
                player.drop(guide, false);
            }
        }
    }

    static void removeBooks(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isUntouchedStarterBook(inventory.getItem(slot))) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
        for (ItemEntity drop : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2))) {
            if (isUntouchedStarterBook(drop.getItem())) {
                drop.discard();
            }
        }
    }

    /** A renamed, enchanted or signed book belongs to its owner and stays. */
    static boolean isUntouchedStarterBook(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (stack.isEmpty() || !WildcrownGuide.STARTER_BOOKS.contains(id) || stack.hasCustomHoverName() || stack.isEnchanted()) {
            return false;
        }
        return !id.getNamespace().equals("starcatcher") || !stack.hasTag();
    }

    private static CompoundTag persisted(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }
}
