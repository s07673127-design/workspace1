package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Chairs at tables (of MrCrayfish's Furniture Mod, or whatever is in the tags), and what is laid on the table for a meal. */
public final class Table {
    public static final TagKey<Block> CHAIRS = TagKey.create(Registries.BLOCK, McaTogether.id("chairs"));
    public static final TagKey<Block> TABLES = TagKey.create(Registries.BLOCK, McaTogether.id("tables"));

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, McaTogether.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, McaTogether.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, McaTogether.ID);

    public static final RegistryObject<Block> SETTING = BLOCKS.register("table_setting", Setting::new);
    public static final RegistryObject<Item> PLATE = ITEMS.register("plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FORK = ITEMS.register("fork", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPOON = ITEMS.register("cooking_spoon", () -> new Item(new Item.Properties()));
    public static final RegistryObject<BlockEntityType<Plates>> PLATES = ENTITIES.register("table_setting",
            () -> BlockEntityType.Builder.of(Plates::new, SETTING.get()).build(null));

    private Table() {
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    // ---- chairs ----------------------------------------------------------------------------------------------------

    /** A chair that stands at a table. {@code looks} is the way from the chair to the table. */
    public record Seat(BlockPos chair, BlockPos table, Direction looks) {
        /** On the seat, with a little room to the back. */
        public Vec3 at(ServerLevel level) {
            double high = level.getBlockState(chair).getCollisionShape(level, chair).max(Direction.Axis.Y, 0.5, 0.5);
            return Vec3.atBottomCenterOf(chair).add(looks.getStepX() * 0.1, high > 0 && high <= 1 ? high : 0.625, looks.getStepZ() * 0.1);
        }

        public float yaw() {
            return looks.toYRot();
        }

        /** Where the plate is: on the side of the table that is nearest to the chair. */
        Direction side() {
            return looks.getOpposite();
        }

        public boolean isThere(ServerLevel level) {
            return equals(seat(level, chair));
        }
    }

    /** The seat at this place, or null if that is no chair or if there is no table in front of it. */
    @Nullable
    public static Seat seat(ServerLevel level, BlockPos pos) {
        BlockState chair = level.getBlockState(pos);
        if (!chair.is(CHAIRS) || !chair.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return null;
        }
        // The back of these chairs is on the side that they face.
        Direction looks = chair.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        BlockPos table = pos.relative(looks);
        return level.getBlockState(table).is(TABLES) && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                ? new Seat(pos.immutable(), table, looks) : null;
    }

    /** The one on the other side of the table, which may be two blocks wide. */
    @Nullable
    public static Seat opposite(ServerLevel level, Seat seat) {
        BlockPos pos = seat.table.relative(seat.looks);
        if (level.getBlockState(pos).is(TABLES)) {
            pos = pos.relative(seat.looks);
        }
        Seat other = seat(level, pos);
        return other != null && other.looks == seat.looks.getOpposite() ? other : null;
    }

    /** Nobody sits there or is on the way, and there is room for a plate. */
    static boolean isFree(ServerLevel level, Seat seat, VillagerEntityMCA npc) {
        BlockPos top = seat.table.above();
        BlockState on = level.getBlockState(top);
        if (!on.isAir() && !(on.is(SETTING.get()) && !on.getValue(plate(seat.side())))) {
            return false;
        }
        return !Everyday.isSeatTaken(npc, seat.chair) && !Dinner.isReserved(npc, seat.chair) && !Scenes.isSeat(level, seat.chair)
                && level.getEntitiesOfClass(Entity.class, new AABB(seat.chair), each -> each != npc && (each instanceof LivingEntity || each.isVehicle())).isEmpty();
    }

    /** Where somebody can stand who wants to sit down there. */
    static List<BlockPos> beside(ServerLevel level, Seat seat) {
        List<BlockPos> places = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = seat.chair.relative(side);
            if (side != seat.looks && Errand.isFirm(level, pos)) {
                places.add(pos);
            }
        }
        return places;
    }

    // ---- plates ----------------------------------------------------------------------------------------------------

    public static BooleanProperty plate(Direction side) {
        return switch (side) {
            case NORTH -> BlockStateProperties.NORTH;
            case EAST -> BlockStateProperties.EAST;
            case SOUTH -> BlockStateProperties.SOUTH;
            default -> BlockStateProperties.WEST;
        };
    }

    /** One more plate, or the candles if there is no side. Disappears by itself if nobody takes it away. */
    static boolean lay(ServerLevel level, BlockPos table, @Nullable Direction side, ItemStack food, int ticks) {
        BlockPos pos = table.above();
        BooleanProperty what = side == null ? BlockStateProperties.LIT : plate(side);
        BlockState on = level.getBlockState(pos);
        Litter litter = Litter.of(level);
        if (on.is(SETTING.get()) && litter.has(pos)) {
            level.setBlock(pos, on.setValue(what, true), Block.UPDATE_ALL);
            litter.keep(level, pos, ticks);
        } else if (!litter.put(level, pos, SETTING.get().defaultBlockState().setValue(what, true), ticks)) {
            return false;
        }
        if (side != null) {
            serve(level, table, side, food);
        }
        return true;
    }

    /** What is on that plate; nothing when it is eaten up. */
    static void serve(ServerLevel level, BlockPos table, Direction side, ItemStack food) {
        if (level.getBlockEntity(table.above()) instanceof Plates plates) {
            plates.put(side, food);
        }
    }

    static void clear(ServerLevel level, BlockPos table, @Nullable Direction side) {
        BlockPos pos = table.above();
        BlockState on = level.getBlockState(pos);
        if (!on.is(SETTING.get())) {
            return;
        }
        if (side != null) {
            serve(level, table, side, ItemStack.EMPTY);
        }
        BlockState left = on.setValue(side == null ? BlockStateProperties.LIT : plate(side), false);
        if (left == SETTING.get().defaultBlockState()) {
            Litter.of(level).take(level, pos);
        } else {
            level.setBlock(pos, left, Block.UPDATE_ALL);
        }
    }

    /** Plates on the four sides and candles in the middle. */
    private static final class Setting extends BaseEntityBlock {
        private static final VoxelShape SHAPE = box(0.5, 0, 0.5, 15.5, 1, 15.5);

        Setting() {
            super(BlockBehaviour.Properties.of().instabreak().noCollission().noOcclusion().noLootTable().sound(SoundType.STONE).pushReaction(PushReaction.DESTROY)
                    .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 9 : 0));
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.NORTH, false).setValue(BlockStateProperties.EAST, false)
                    .setValue(BlockStateProperties.SOUTH, false).setValue(BlockStateProperties.WEST, false).setValue(BlockStateProperties.LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.LIT);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Plates(pos, state);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (state.getValue(BlockStateProperties.LIT)) {
                level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 0.46, pos.getZ() + 0.5, 0, 0, 0);
            }
        }
    }

    /** What is on the plates. Only a picture: nobody can take it. */
    public static final class Plates extends BlockEntity {
        private final ItemStack[] food = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

        public Plates(BlockPos pos, BlockState state) {
            super(PLATES.get(), pos, state);
        }

        public ItemStack on(Direction side) {
            return food[side.get2DDataValue()];
        }

        void put(Direction side, ItemStack what) {
            food[side.get2DDataValue()] = what.copy();
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            for (int i = 0; i < 4; i++) {
                tag.put("Food" + i, food[i].save(new CompoundTag()));
            }
        }

        @Override
        public void load(CompoundTag tag) {
            for (int i = 0; i < 4; i++) {
                food[i] = ItemStack.of(tag.getCompound("Food" + i));
            }
        }

        @Override
        public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
