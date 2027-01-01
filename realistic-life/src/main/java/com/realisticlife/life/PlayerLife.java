package com.realisticlife.life;

import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.compat.CuriosCompat;
import com.realisticlife.config.CommonConfig;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Everything this mod knows about one player: both needs, the worn clothing and a running toilet interaction. */
public final class PlayerLife {
    public static final Capability<PlayerLife> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });

    private final float[] needs = new float[ToiletNeed.values().length];
    private final Player player;
    private final Wardrobe clothing = new Wardrobe();
    private boolean female;
    private boolean adult;
    private boolean dirty = true;

    @Nullable
    private ToiletNeed action;
    private ToiletPose pose = ToiletPose.STANDING;
    private int actionTicks;
    private int actionDuration;
    private float actionYaw;
    private Vec3 actionStart = Vec3.ZERO;
    private double streamRange = 2.0;
    /** Client: entity age at which the interaction started. */
    private int animationStart;

    // Server-side bookkeeping, not saved.
    int lastThirst = -1;
    boolean drankItem;
    final int[] warned = new int[ToiletNeed.values().length];

    PlayerLife(Player player) {
        this.player = player;
    }

    @Nullable
    public static PlayerLife get(Player player) {
        return player.getCapability(CAPABILITY).orElse(null);
    }

    // ---- needs -----------------------------------------------------------------------------------------------------

    public float need(ToiletNeed need) {
        return needs[need.ordinal()];
    }

    /** 0..1 */
    public float level(ToiletNeed need) {
        return Mth.clamp(need(need) / capacity(need), 0.0F, 1.0F);
    }

    public static int capacity(ToiletNeed need) {
        return CommonConfig.need(need).capacity().get();
    }

    public void setNeed(ToiletNeed need, float value) {
        float clamped = Mth.clamp(value, 0.0F, capacity(need));
        if (clamped != needs[need.ordinal()]) {
            needs[need.ordinal()] = clamped;
            dirty = true;
        }
    }

    public void addNeed(ToiletNeed need, double amount) {
        setNeed(need, need(need) + (float) amount);
    }

    // ---- clothing --------------------------------------------------------------------------------------------------

    public ItemStackHandler clothing() {
        return clothing;
    }

    /** The piece to draw; empty while the player hides it with the button beside the Curios slot. */
    public ItemStack visibleClothing(ClothingType type) {
        return CuriosCompat.isShown(player, type) ? clothing.getStackInSlot(type.ordinal()) : ItemStack.EMPTY;
    }

    /** Takes out what this mod keeps itself, which is nothing once Curios has taken over the slots. */
    List<ItemStack> takeOwnClothing() {
        return clothing.takeOwn();
    }

    /** Moves clothing of worlds from before the Curios slots into them. @return what found no room */
    List<ItemStack> moveIntoCurios() {
        return clothing.moveIntoCurios();
    }

    public boolean isFemale() {
        return female;
    }

    public boolean isAdult() {
        return adult;
    }

    /** Taken from the character of Minecraft Comes Alive. */
    public void setCharacter(boolean female, boolean adult) {
        if (this.female != female || this.adult != adult) {
            this.female = female;
            this.adult = adult;
            dirty = true;
        }
    }

    public boolean canWear(ItemStack stack) {
        return stack.getItem() instanceof ClothingItem item && item.fits(this)
                && !Contamination.isRuined(stack);
    }

    // ---- toilet interaction ----------------------------------------------------------------------------------------

    @Nullable
    public ToiletNeed action() {
        return action;
    }

    public ToiletPose pose() {
        return pose;
    }

    public int actionTicks() {
        return actionTicks;
    }

    public int actionDuration() {
        return actionDuration;
    }

    public Vec3 actionStart() {
        return actionStart;
    }

    /** Client: range configured on the server. */
    public double streamRange() {
        return streamRange;
    }

    /** Direction of the body at the start: decides where the heap lies, also when the player looks around meanwhile. */
    public float actionYaw() {
        return actionYaw;
    }

    /** Who squats or sits turns only the head, so that everything lands below the back; the body follows a wide turn. */
    public void holdBody(Player holder) {
        if (action != ToiletNeed.DEFECATION) {
            return;
        }
        float turn = Mth.wrapDegrees(holder.getYRot() - actionYaw);
        if (Math.abs(turn) > 75.0F) {
            actionYaw += turn - Math.copySign(75.0F, turn);
        }
        holder.yBodyRot = actionYaw;
    }

    public int animationStart() {
        return animationStart;
    }

    public void begin(ToiletNeed need, ToiletPose newPose, int duration, Vec3 position, float bodyYaw) {
        action = need;
        pose = newPose;
        actionTicks = 0;
        actionDuration = duration;
        actionStart = position;
        actionYaw = bodyYaw;
        dirty = true;
    }

    public void end() {
        action = null;
        actionTicks = 0;
        dirty = true;
    }

    public int advance() {
        return ++actionTicks;
    }

    // ---- data ------------------------------------------------------------------------------------------------------

    public void markDirty() {
        dirty = true;
    }

    public boolean takeDirty() {
        boolean result = dirty;
        dirty = false;
        return result;
    }

    /** Permanent data. A running interaction ends with the session. */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (ToiletNeed need : ToiletNeed.values()) {
            tag.putFloat(need.id(), need(need));
        }
        tag.put("Clothing", clothing.serializeNBT());
        tag.putBoolean("Female", female);
        tag.putBoolean("Adult", adult);
        return tag;
    }

    public void load(CompoundTag tag) {
        for (ToiletNeed need : ToiletNeed.values()) {
            needs[need.ordinal()] = Math.max(0.0F, tag.getFloat(need.id()));
        }
        clothing.deserializeNBT(tag.getCompound("Clothing"));
        female = tag.getBoolean("Female");
        adult = tag.getBoolean("Adult");
        dirty = true;
    }

    public CompoundTag saveForClient() {
        CompoundTag tag = save();
        if (action != null) {
            tag.putInt("Action", action.ordinal());
            tag.putInt("Pose", pose.ordinal());
            tag.putInt("Ticks", actionTicks);
            tag.putInt("Duration", actionDuration);
            tag.putFloat("Yaw", actionYaw);
            tag.putDouble("Range", CommonConfig.STREAM_RANGE.get());
        }
        return tag;
    }

    public void loadOnClient(CompoundTag tag, int entityAge) {
        load(tag);
        if (tag.contains("Action")) {
            actionTicks = tag.getInt("Ticks");
            if (action == null) {
                animationStart = entityAge - actionTicks;
            }
            action = ToiletNeed.values()[Mth.clamp(tag.getInt("Action"), 0, 1)];
            pose = ToiletPose.values()[Mth.clamp(tag.getInt("Pose"), 0, 2)];
            actionDuration = tag.getInt("Duration");
            actionYaw = tag.getFloat("Yaw");
            streamRange = tag.getDouble("Range");
        } else {
            action = null;
        }
    }

    private final class Wardrobe extends ItemStackHandler {
        private Wardrobe() {
            super(ClothingType.VALUES.length);
        }

        /** The slot of Curios when there is one; then the list of this handler stays empty. */
        @Nullable
        private IItemHandlerModifiable curios(int slot) {
            validateSlotIndex(slot);
            return CuriosCompat.stacks(player, ClothingType.VALUES[slot]);
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            IItemHandlerModifiable curios = curios(slot);
            return curios == null ? super.getStackInSlot(slot) : curios.getStackInSlot(0);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            IItemHandlerModifiable curios = curios(slot);
            if (curios == null) {
                super.setStackInSlot(slot, stack);
            } else {
                curios.setStackInSlot(0, stack);
            }
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (curios(slot) == null) {
                return super.insertItem(slot, stack, simulate);
            }
            if (stack.isEmpty() || !isItemValid(slot, stack) || !getStackInSlot(slot).isEmpty()) {
                return stack;
            }
            if (!simulate) {
                setStackInSlot(slot, stack.copyWithCount(1));
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (curios(slot) == null) {
                return super.extractItem(slot, amount, simulate);
            }
            ItemStack stack = getStackInSlot(slot);
            if (amount <= 0 || stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            if (!simulate) {
                setStackInSlot(slot, ItemStack.EMPTY);
            }
            return stack.copy();
        }

        private List<ItemStack> takeOwn() {
            List<ItemStack> taken = new ArrayList<>();
            for (int slot = 0; slot < stacks.size(); slot++) {
                ItemStack stack = stacks.set(slot, ItemStack.EMPTY);
                if (!stack.isEmpty()) {
                    taken.add(stack);
                    dirty = true;
                }
            }
            return taken;
        }

        private List<ItemStack> moveIntoCurios() {
            List<ItemStack> left = new ArrayList<>();
            for (int slot = 0; slot < stacks.size(); slot++) {
                IItemHandlerModifiable curios = stacks.get(slot).isEmpty() ? null : curios(slot);
                if (curios != null) {
                    ItemStack stack = stacks.set(slot, ItemStack.EMPTY);
                    if (curios.getStackInSlot(0).isEmpty()) {
                        curios.setStackInSlot(0, stack);
                    } else {
                        left.add(stack);
                    }
                    dirty = true;
                }
            }
            return left;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return canWear(stack) && ((ClothingItem) stack.getItem()).type().ordinal() == slot;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            dirty = true;
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            // Never let saved data change the number of slots.
            tag.putInt("Size", ClothingType.VALUES.length);
            super.deserializeNBT(tag);
        }
    }
}
