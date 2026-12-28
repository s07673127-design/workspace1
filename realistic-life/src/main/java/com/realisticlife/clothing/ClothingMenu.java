package com.realisticlife.clothing;

import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/** The four clothing slots next to the player's inventory. */
public class ClothingMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 80;
    public static final int SLOT_Y = 8;
    private static final int COUNT = ClothingType.VALUES.length;

    /** Client side: the contents arrive through the regular menu synchronisation. */
    public ClothingMenu(int id, Inventory inventory) {
        this(id, inventory, new ItemStackHandler(COUNT));
    }

    public ClothingMenu(int id, Inventory inventory, IItemHandler clothing) {
        super(ModMenus.CLOTHING.get(), id);
        for (ClothingType type : ClothingType.VALUES) {
            addSlot(new ClothingSlot(clothing, type, inventory.player));
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < COUNT ? moveItemStackTo(stack, COUNT, slots.size(), true)
                : moveItemStackTo(stack, 0, COUNT, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }

    public static final class ClothingSlot extends SlotItemHandler {
        private final ClothingType type;
        private final Player player;

        private ClothingSlot(IItemHandler handler, ClothingType type, Player player) {
            super(handler, type.ordinal(), SLOT_X, SLOT_Y + type.ordinal() * 18);
            this.type = type;
            this.player = player;
        }

        public ClothingType type() {
            return type;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            PlayerLife life = PlayerLife.get(player);
            return life != null && stack.getItem() instanceof ClothingItem item && item.type() == type
                    && life.canWear(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean isActive() {
            PlayerLife life = PlayerLife.get(player);
            return life != null && type.isAvailable(life);
        }
    }
}
