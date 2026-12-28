package com.civilizations.trade;

import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Memory;
import com.civilizations.dialogue.Attention;
import com.civilizations.ender.EyeContact;
import com.civilizations.registry.ModRegistry;
import com.civilizations.reputation.Reputation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Trading with a citizen: a click on an offer exchanges the items directly from and into the inventory. */
public final class TradeMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 88;
    public static final int INVENTORY_Y = 132;
    /** Added to the button of an offer to trade as often as possible. */
    public static final int TRADE_ALL = 64;
    private static final double REPUTATION_PER_TRADE = 0.2;

    private final Inventory inventory;
    private final List<TradeOffer> offers;
    private final int[] left;
    private final DataSlot reputation = DataSlot.standalone();
    private final Civilization civilization;
    private final boolean eyeContact;
    @Nullable
    private final Entity trader;
    /** Only on the server. */
    @Nullable
    private final Citizen citizen;

    /** Client side. */
    public TradeMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
        this(id, inventory, inventory.player.level().getEntity(buf.readVarInt()), null,
                CivilizationsApi.civilization(buf.readResourceLocation()), buf.readBoolean(), buf.readList(TradeOffer::read));
    }

    private TradeMenu(int id, Inventory inventory, @Nullable Entity trader, @Nullable Citizen citizen,
                      Civilization civilization, boolean eyeContact, List<TradeOffer> offers) {
        super(ModRegistry.TRADE_MENU.get(), id);
        this.inventory = inventory;
        this.trader = trader;
        this.citizen = citizen;
        this.civilization = civilization;
        this.eyeContact = eyeContact;
        this.offers = offers;
        this.left = new int[offers.size()];
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 58));
        }
        for (int i = 0; i < left.length; i++) {
            addDataSlot(DataSlot.shared(left, i));
        }
        addDataSlot(reputation);
        refresh();
    }

    public static boolean open(ServerPlayer player, Mob trader, boolean eyeContact) {
        Citizen citizen = Citizen.active(trader);
        if (citizen == null || citizen.customer() != null && citizen.customer() != player) {
            player.displayClientMessage(Component.translatable("message.civilizations.busy"), true);
            return false;
        }
        citizen.restock(trader.level().getGameTime());
        List<TradeOffer> offers = TradeManager.offersOf(citizen);
        if (offers.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.civilizations.no_offers"), true);
            return false;
        }
        player.closeContainer();
        citizen.setCustomer(player);
        Attention.hold(player, trader);
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, opener) -> new TradeMenu(id, inventory, trader,
                citizen, citizen.civilization(), eyeContact, offers), Component.literal(citizen.name())), buf -> {
            buf.writeVarInt(trader.getId());
            buf.writeResourceLocation(citizen.civilization().id());
            buf.writeBoolean(eyeContact);
            buf.writeCollection(offers, (out, offer) -> offer.write(out));
        });
        return true;
    }

    // ---- shown by the screen ---------------------------------------------------------------------------------------

    public List<TradeOffer> offers() {
        return offers;
    }

    public int left(int index) {
        return left[index];
    }

    public int reputation() {
        return reputation.get();
    }

    public Civilization civilization() {
        return civilization;
    }

    public boolean isEyeContact() {
        return eyeContact;
    }

    @Nullable
    public Entity trader() {
        return trader;
    }

    public boolean canAfford(TradeOffer offer) {
        return count(offer.cost()) >= offer.cost().getCount()
                && (offer.secondCost().isEmpty() || count(offer.secondCost()) >= offer.secondCost().getCount());
    }

    // ---- trading ---------------------------------------------------------------------------------------------------

    private void refresh() {
        if (citizen != null && inventory.player instanceof ServerPlayer player) {
            for (int i = 0; i < left.length; i++) {
                left[i] = Math.max(0, offers.get(i).uses() - citizen.uses(offers.get(i).id()));
            }
            reputation.set(Mth.floor(Reputation.get(player, civilization)));
        }
    }

    @Override
    public boolean clickMenuButton(Player clicker, int button) {
        int index = button % TRADE_ALL;
        if (citizen == null || !(clicker instanceof ServerPlayer player) || index < 0 || index >= offers.size()) {
            return false;
        }
        TradeOffer offer = offers.get(index);
        int wanted = button >= TRADE_ALL ? offer.uses() : 1;
        int done = 0;
        while (done < wanted && left[index] > 0 && Reputation.get(player, civilization) >= offer.reputation() && canAfford(offer)) {
            take(offer.cost());
            take(offer.secondCost());
            player.getInventory().placeItemBackInInventory(offer.result().copy());
            citizen.use(offer.id());
            left[index]--;
            done++;
        }
        if (done == 0) {
            return false;
        }
        citizen.remember(player.getUUID(), Memory.TRADED);
        Reputation.remember(player, civilization, Memory.TRADED);
        Reputation.add(player, civilization, REPUTATION_PER_TRADE * done);
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, player.getSoundSource(), 0.4F, 0.8F);
        refresh();
        return true;
    }

    private int count(ItemStack wanted) {
        int total = 0;
        for (ItemStack stack : inventory.items) {
            if (ItemStack.isSameItemSameTags(stack, wanted)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private void take(ItemStack wanted) {
        int missing = wanted.getCount();
        for (int i = 0; i < inventory.items.size() && missing > 0; i++) {
            ItemStack stack = inventory.items.get(i);
            if (!wanted.isEmpty() && ItemStack.isSameItemSameTags(stack, wanted)) {
                int taken = Math.min(missing, stack.getCount());
                stack.shrink(taken);
                missing -= taken;
            }
        }
        inventory.setChanged();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return citizen == null || citizen.customer() == player && trader instanceof Mob mob && Attention.isHeldBy(mob, player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (citizen != null && citizen.customer() == player) {
            citizen.setCustomer(null);
            Attention.release(player);
            if (eyeContact) {
                EyeContact.onTradeClosed(player);
            }
        }
    }
}
