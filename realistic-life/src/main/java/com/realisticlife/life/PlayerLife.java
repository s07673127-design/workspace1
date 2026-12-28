package com.realisticlife.life;

import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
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
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Everything this mod knows about one player: both needs, the worn clothing and a running toilet interaction. */
public final class PlayerLife {
    public static final Capability<PlayerLife> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });

    private final float[] needs = new float[ToiletNeed.values().length];
    private final Wardrobe clothing = new Wardrobe();
    private boolean female;
    private boolean adult;
    private boolean dirty = true;

    @Nullable
    private ToiletNeed action;
    private ToiletPose pose = ToiletPose.STANDING;
    private int actionTicks;
    private int actionDuration;
    private Vec3 actionStart = Vec3.ZERO;
    private double streamRange = 2.0;
    /** Client: entity age at which the interaction started. */
    private int animationStart;

    // Server-side bookkeeping, not saved.
    int lastThirst = -1;
    boolean drankItem;
    final int[] warned = new int[ToiletNeed.values().length];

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

    public int animationStart() {
        return animationStart;
    }

    public void begin(ToiletNeed need, ToiletPose newPose, int duration, Vec3 position) {
        action = need;
        pose = newPose;
        actionTicks = 0;
        actionDuration = duration;
        actionStart = position;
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
            streamRange = tag.getDouble("Range");
        } else {
            action = null;
        }
    }

    private final class Wardrobe extends ItemStackHandler {
        private Wardrobe() {
            super(ClothingType.VALUES.length);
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
