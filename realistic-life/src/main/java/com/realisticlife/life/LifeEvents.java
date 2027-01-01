package com.realisticlife.life;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.compat.CuriosCompat;
import com.realisticlife.compat.McaCompat;
import com.realisticlife.compat.TanCompat;
import com.realisticlife.config.CommonConfig;
import com.realisticlife.network.LifeNetwork;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.world.TemporaryBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-side life cycle of {@link PlayerLife}. */
@Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID)
public final class LifeEvents {
    private LifeEvents() {
    }

    @SubscribeEvent
    public static void onAttach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player player) {
            event.addCapability(RealisticLife.id("life"), new PlayerLifeProvider(player));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        PlayerLife held = PlayerLife.get(event.player);
        if (held != null) {
            held.holdBody(event.player);
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        PlayerLife life = PlayerLife.get(player);
        if (life == null) {
            return;
        }
        drinkTick(player, life);
        if (player.tickCount % 20 == 0) {
            life.setCharacter(McaCompat.isFemale(player), McaCompat.isAdult(player));
            returnUnavailableClothing(player, life);
            CuriosCompat.updateSlots(player, life);
            life.moveIntoCurios().forEach(stack -> give(player, stack));
            for (ToiletNeed need : ToiletNeed.values()) {
                warn(player, life, need);
            }
        }
        ToiletInteraction.tick(player, life);
        if (life.takeDirty()) {
            LifeNetwork.sync(player, life);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            TemporaryBlocks.get(level).tick(level);
        }
    }

    // ---- eating and drinking ---------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PlayerLife life = PlayerLife.get(player);
        if (life == null) {
            return;
        }
        ItemStack stack = event.getItem();
        FoodProperties food = stack.getFoodProperties(player);
        if (food != null) {
            life.addNeed(ToiletNeed.DEFECATION, food.getNutrition() * CommonConfig.FOOD_GAIN.get());
        }
        if (stack.getUseAnimation() == UseAnim.DRINK) {
            life.drankItem = true;
        }
    }

    /** Follows the thirst of Tough As Nails, which covers its canteens and drinking by hand as well. */
    private static void drinkTick(ServerPlayer player, PlayerLife life) {
        int thirst = TanCompat.thirst(player);
        int restored = life.lastThirst < 0 || thirst < 0 ? 0 : thirst - life.lastThirst;
        life.lastThirst = thirst;
        if (restored > 0) {
            life.addNeed(ToiletNeed.URINATION, restored * CommonConfig.THIRST_GAIN.get());
        } else if (life.drankItem) {
            life.addNeed(ToiletNeed.URINATION, CommonConfig.DRINK_GAIN.get());
        }
        life.drankItem = false;
    }

    // ---- warnings and effects --------------------------------------------------------------------------------------

    private static void warn(ServerPlayer player, PlayerLife life, ToiletNeed need) {
        float level = life.level(need);
        int stage = level >= 1.0F ? 2 : level >= CommonConfig.WARNING_LEVEL.get() ? 1 : 0;
        if (stage > life.warned[need.ordinal()]) {
            player.displayClientMessage(Component.translatable("message.realisticlife." + need.id() + "." + stage), true);
        }
        life.warned[need.ordinal()] = stage;
        if (stage == 2 && CommonConfig.NEGATIVE_EFFECTS.get() && !player.isCreative() && !player.isSpectator()) {
            for (String entry : CommonConfig.need(need).effects().get()) {
                String[] parts = entry.trim().split("\\s+");
                ResourceLocation id = ResourceLocation.tryParse(parts[0]);
                MobEffect effect = id == null ? null : ForgeRegistries.MOB_EFFECTS.getValue(id);
                if (effect != null) {
                    player.addEffect(new MobEffectInstance(effect, 60, amplifier(parts), true, false, true));
                }
            }
        }
    }

    private static int amplifier(String[] parts) {
        try {
            return parts.length > 1 ? Math.max(0, Math.min(255, Integer.parseInt(parts[1]))) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** After a change of character in MCA, clothing that no longer fits goes back to the inventory instead of staying in a hidden slot. */
    private static void returnUnavailableClothing(ServerPlayer player, PlayerLife life) {
        for (ClothingType type : ClothingType.VALUES) {
            ItemStack stack = life.clothing().getStackInSlot(type.ordinal());
            if (stack.getItem() instanceof ClothingItem item && !item.fits(life)) {
                life.clothing().setStackInSlot(type.ordinal(), ItemStack.EMPTY);
                give(player, stack);
            }
        }
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    // ---- death, dimensions and synchronisation ---------------------------------------------------------------------

    /** What is in the slots of Curios is dropped or kept by Curios. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            PlayerLife life = PlayerLife.get(player);
            if (life != null) {
                for (ItemStack stack : life.takeOwnClothing()) {
                    ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack);
                    item.setDefaultPickUpDelay();
                    event.getDrops().add(item);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        original.reviveCaps();
        PlayerLife before = PlayerLife.get(original);
        PlayerLife after = PlayerLife.get(event.getEntity());
        if (before != null && after != null) {
            after.load(before.save());
            if (event.isWasDeath()) {
                for (ToiletNeed need : ToiletNeed.values()) {
                    after.setNeed(need, 0.0F);
                }
            }
        }
        original.invalidateCaps();
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            PlayerLife life = PlayerLife.get(target);
            if (life != null) {
                LifeNetwork.syncTo(viewer, target, life);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        PlayerLife life = PlayerLife.get(event.getEntity());
        if (life != null && life.action() != null) {
            life.end();
        }
        resync(event.getEntity());
    }

    private static void resync(Player player) {
        PlayerLife life = PlayerLife.get(player);
        if (life != null) {
            life.markDirty();
        }
    }

    @Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void onRegister(RegisterCapabilitiesEvent event) {
            event.register(PlayerLife.class);
        }
    }
}
