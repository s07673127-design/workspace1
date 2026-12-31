package com.realisticlife.gametest;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.compat.CuriosCompat;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModItems;
import com.realisticlife.toilet.ToiletNeed;
import forge.net.conczin.mca.entity.ai.Genetics;
import forge.net.conczin.mca.entity.ai.relationship.AgeState;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.List;

/** The slots in the list of Curios. Nothing to test when it is left out with -PwithoutCurios. */
@GameTestHolder(RealisticLife.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CuriosGameTests {
    private CuriosGameTests() {
    }

    /** Apart, because the tests are looked through even when Curios is missing. */
    private static final class Slots {
        static ICurioStacksHandler slot(ServerPlayer player, ClothingType type) {
            return CuriosApi.getCuriosInventory(player).resolve().orElseThrow().getStacksHandler(CuriosCompat.slot(type)).orElseThrow();
        }

        static boolean fits(ServerPlayer player, ClothingType type, ItemStack stack) {
            SlotContext context = new SlotContext(CuriosCompat.slot(type), player, 0, false, true);
            return CuriosApi.isStackValid(context, stack) && CuriosApi.getCurio(stack).map(curio -> curio.canEquip(context)).orElse(true);
        }
    }

    @GameTest(template = "empty")
    public static void clothingIsInTheCuriosSlots(GameTestHelper helper) {
        if (CuriosCompat.LOADED) {
            ServerPlayer player = RealisticLifeGameTests.player(helper);
            PlayerLife life = PlayerLife.get(player);
            CuriosCompat.updateSlots(player, life);
            for (ClothingType type : ClothingType.VALUES) {
                helper.assertTrue(Slots.slot(player, type).getSlots() == 1, type + " slots " + Slots.slot(player, type).getSlots());
                ModItems.CLOTHING.forEach(item -> helper.assertTrue(Slots.fits(player, type, new ItemStack(item.get())) == (item.get().type() == type),
                        item.getId() + " in " + type));
                helper.assertTrue(!Slots.fits(player, type, new ItemStack(Items.LEATHER_CHESTPLATE)), "armour in " + type);
            }
            ItemStack ruined = new ItemStack(ModItems.UNDERPANTS.get());
            for (int i = 0; i < 10; i++) {
                Contamination.add(ruined, ToiletNeed.URINATION);
            }
            helper.assertTrue(!Slots.fits(player, ClothingType.UNDERWEAR, ruined), "ruined");
            life.clothing().setStackInSlot(ClothingType.BRA.ordinal(), new ItemStack(ModItems.BRA.get()));
            helper.assertTrue(Slots.slot(player, ClothingType.BRA).getStacks().getStackInSlot(0).is(ModItems.BRA.get()), "not in Curios");
            Slots.slot(player, ClothingType.SHIRT).getStacks().setStackInSlot(0, new ItemStack(ModItems.SHIRT.get()));
            helper.assertTrue(life.clothing().getStackInSlot(ClothingType.SHIRT.ordinal()).is(ModItems.SHIRT.get()), "not on the body");
            helper.assertTrue(life.clothing().insertItem(0, new ItemStack(ModItems.SHIRT.get()), false).getCount() == 1, "second shirt");
            Slots.slot(player, ClothingType.SHIRT).getRenders().set(0, false);
            helper.assertTrue(life.visibleClothing(ClothingType.SHIRT).isEmpty() && !life.visibleClothing(ClothingType.BRA).isEmpty(), "hidden");
            helper.assertTrue(life.clothing().extractItem(0, 1, false).is(ModItems.SHIRT.get())
                    && Slots.slot(player, ClothingType.SHIRT).getStacks().getStackInSlot(0).isEmpty(), "taken off");
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            life.clothing().setStackInSlot(ClothingType.BRA.ordinal(), ItemStack.EMPTY);
            player.load(saved);
            helper.assertTrue(life.clothing().getStackInSlot(ClothingType.BRA.ordinal()).is(ModItems.BRA.get()), "bra after loading");
            // The character changes: the slot goes, the bra comes back.
            life.setCharacter(false, true);
            tick(player);
            helper.assertTrue(Slots.slot(player, ClothingType.BRA).getSlots() == 0, "bra slot of a man");
            helper.assertTrue(count(player, helper) == 1, "bras: " + count(player, helper));
            player.server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** The once-a-second check. In the tests MCA knows no character, so everybody counts as what it says. */
    private static void tick(ServerPlayer player) {
        player.tickCount = 20;
        com.realisticlife.life.LifeEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
    }

    private static int count(ServerPlayer player, GameTestHelper helper) {
        List<ItemStack> all = new ArrayList<>(player.getInventory().items);
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(6))) {
            all.add(item.getItem());
        }
        PlayerLife life = PlayerLife.get(player);
        for (int slot = 0; slot < 4; slot++) {
            all.add(life.clothing().getStackInSlot(slot));
        }
        return all.stream().filter(stack -> stack.is(ModItems.BRA.get()) || stack.is(ModItems.SHIRT.get())).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "empty")
    public static void clothingOfOldWorldsMovesAndDropsOnce(GameTestHelper helper) {
        ServerPlayer player = RealisticLifeGameTests.player(helper);
        PlayerLife life = PlayerLife.get(player);
        ItemStackHandler old = new ItemStackHandler(4);
        old.setStackInSlot(0, new ItemStack(ModItems.SHIRT.get()));
        CompoundTag tag = life.save();
        tag.put("Clothing", old.serializeNBT());
        life.load(tag);
        tick(player);
        tick(player);
        helper.assertTrue(life.clothing().getStackInSlot(0).is(ModItems.SHIRT.get()) && count(player, helper) == 1, "shirts: " + count(player, helper));
        if (CuriosCompat.LOADED) {
            helper.assertTrue(Slots.slot(player, ClothingType.SHIRT).getStacks().getStackInSlot(0).is(ModItems.SHIRT.get()), "not moved");
            helper.assertTrue(new ItemStackHandlerView(life.save()).isEmpty(), "saved twice");
        }
        player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(player.isDeadOrDying(), "alive");
        helper.assertTrue(life.clothing().getStackInSlot(0).isEmpty() && count(player, helper) == 1, "after death: " + count(player, helper));
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(6)).forEach(ItemEntity::discard);
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    /** To the End, to the Nether and home through the portal of the End, which makes a new player. */
    @GameTest(template = "empty")
    public static void womenKeepTheirClothesInOtherDimensions(GameTestHelper helper) {
        ServerPlayer player = RealisticLifeGameTests.player(helper);
        PlayerSaveData data = PlayerSaveData.get(player);
        CompoundTag character = data.getEntityData();
        Genetics.writeGender(character, Gender.FEMALE);
        character.putInt("AgeState", AgeState.ADULT.ordinal());
        data.setEntityData(character);
        data.setEntityDataSet(true);
        tick(player);
        PlayerLife.get(player).clothing().setStackInSlot(ClothingType.BRA.ordinal(), new ItemStack(ModItems.BRA.get()));
        for (var dimension : List.of(Level.END, Level.NETHER, Level.OVERWORLD, Level.END)) {
            player.teleportTo(player.server.getLevel(dimension), 0.5, 100.0, 0.5, 0.0F, 0.0F);
            helper.assertTrue(player.level().dimension() == dimension, "not in " + dimension.location());
            tick(player);
            wearsBra(helper, player, dimension.location().toString());
        }
        player = player.server.getPlayerList().respawn(player, true);
        wearsBra(helper, player, "back from the End");
        tick(player);
        wearsBra(helper, player, "home");
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    private static void wearsBra(GameTestHelper helper, ServerPlayer player, String where) {
        helper.assertTrue(PlayerLife.get(player).clothing().getStackInSlot(ClothingType.BRA.ordinal()).is(ModItems.BRA.get()), "no bra: " + where);
        helper.assertTrue(!CuriosCompat.LOADED || Slots.slot(player, ClothingType.BRA).getSlots() == 1, "no slot: " + where);
    }

    private record ItemStackHandlerView(CompoundTag saved) {
        private boolean isEmpty() {
            return saved.getCompound("Clothing").getList("Items", 10).isEmpty();
        }
    }
}
