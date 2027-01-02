package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/** A tub for two, two blocks long and wide. Nobody undresses: who sits in it is drawn in swimwear. */
public final class Bath extends Block {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, McaTogether.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, McaTogether.ID);
    public static final RegistryObject<Block> BLOCK = BLOCKS.register("bath", Bath::new);
    public static final RegistryObject<Item> ITEM = ITEMS.register("bath", () -> new BlockItem(BLOCK.get(), new Item.Properties().stacksTo(1)));

    /** Clockwise from above: north west, north east, south east, south west. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    private static final double FLOOR = 1 / 16.0;

    static {
        VoxelShape floor = box(0, 0, 0, 16, 1, 16);
        VoxelShape north = box(0, 0, 0, 16, 12, 2);
        VoxelShape south = box(0, 0, 14, 16, 12, 16);
        VoxelShape west = box(0, 0, 0, 2, 12, 16);
        VoxelShape east = box(14, 0, 0, 16, 12, 16);
        SHAPES[0] = Shapes.or(floor, north, west);
        SHAPES[1] = Shapes.or(floor, north, east);
        SHAPES[2] = Shapes.or(floor, south, east);
        SHAPES[3] = Shapes.or(floor, south, west);
    }

    private Bath() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(ITEM);
            }
        });
    }

    // ---- four blocks that are one thing ------------------------------------------------------------------------------

    private static BlockPos part(BlockPos northWest, int part) {
        return northWest.offset(part == 1 || part == 2 ? 1 : 0, 0, part > 1 ? 1 : 0);
    }

    public static BlockPos northWest(BlockPos pos, BlockState state) {
        return pos.subtract(part(BlockPos.ZERO, state.getValue(PART)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    /** Away from the player and to their right, as far as there is room. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Direction ahead = context.getHorizontalDirection();
        for (Direction side : new Direction[]{ahead.getClockWise(), ahead.getCounterClockWise()}) {
            BlockPos far = pos.relative(ahead).relative(side);
            BlockPos first = new BlockPos(Math.min(pos.getX(), far.getX()), pos.getY(), Math.min(pos.getZ(), far.getZ()));
            int mine = 0;
            boolean room = true;
            for (int i = 0; i < 4; i++) {
                BlockPos each = part(first, i);
                mine = each.equals(pos) ? i : mine;
                room &= context.getLevel().getBlockState(each).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(each)
                        && context.getLevel().isUnobstructed(defaultBlockState().setValue(PART, i), each, CollisionContext.empty());
            }
            if (room) {
                return defaultBlockState().setValue(PART, mine);
            }
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (!level.isClientSide) {
            fill(level, northWest(pos, state));
        }
    }

    public static void fill(Level level, BlockPos northWest) {
        // First all four, then the neighbours learn of it: a part alone would fall to pieces.
        for (int i = 0; i < 4; i++) {
            level.setBlock(part(northWest, i), BLOCK.get().defaultBlockState().setValue(PART, i), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
        for (int i = 0; i < 4; i++) {
            level.blockUpdated(part(northWest, i), BLOCK.get());
        }
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        BlockPos first = northWest(pos, state);
        for (int i = 0; i < 4; i++) {
            if (part(first, i).equals(otherPos) && !(other.is(this) && other.getValue(PART) == i)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return state;
    }

    /** Only the first part leaves an item behind; not in creative mode. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos first = northWest(pos, state);
        if (!level.isClientSide && player.isCreative() && !first.equals(pos) && level.getBlockState(first).is(this)) {
            level.setBlock(first, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(16) == 0) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.2 + 0.6 * random.nextDouble(), pos.getY() + 0.8, pos.getZ() + 0.2 + 0.6 * random.nextDouble(), 0, 0.025, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.2 + 0.6 * random.nextDouble(), pos.getY() + 0.66, pos.getZ() + 0.2 + 0.6 * random.nextDouble(), 0, 0.01, 0);
        }
    }

    // ---- bathing -----------------------------------------------------------------------------------------------------

    /** A click on the tub: in with the partner. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player who, InteractionHand hand, BlockHitResult hit) {
        if (who instanceof ServerPlayer player && hand == InteractionHand.MAIN_HAND && Scenes.of(player) == null) {
            VillagerEntityMCA partner = level.getEntitiesOfClass(VillagerEntityMCA.class, player.getBoundingBox().inflate(6), npc -> Mca.isPartner(npc, player) && npc.distanceTo(player) <= 6)
                    .stream().findFirst().orElse(null);
            if (partner == null) {
                player.displayClientMessage(Component.translatable("chat.mcatogether.no.bath_partner"), true);
            } else {
                partner.stopRiding();
                Scenes.ask(player, partner.getId(), Act.BATH_RELAX, 0);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The north west part of the nearest tub where nobody sits. */
    @Nullable
    private static BlockPos near(ServerPlayer player) {
        return BlockPos.findClosestMatch(player.blockPosition(), 5, 2, pos -> {
            BlockState state = player.level().getBlockState(pos);
            return state.getBlock() instanceof Bath && state.getValue(PART) == 0 && Scenes.inBath(player.serverLevel(), middle(pos)) == null;
        }).orElse(null);
    }

    static Vec3 middle(BlockPos northWest) {
        return new Vec3(northWest.getX() + 1, northWest.getY() + FLOOR, northWest.getZ() + 1);
    }

    /** They look where the player was going, so that the camera stays behind them. */
    @Nullable
    static Scene place(ServerPlayer player, VillagerEntityMCA npc, Act act) {
        BlockPos bath = near(player);
        if (bath == null) {
            return null;
        }
        Vec3 middle = middle(bath);
        Vec3 way = middle.subtract(player.position());
        Direction ahead = way.horizontalDistance() < 0.3 ? player.getDirection() : Direction.getNearest(way.x, 0, way.z);
        float yaw = ahead.toYRot();
        Vec3 front = Vec3.atLowerCornerOf(ahead.getNormal());
        Vec3 right = Vec3.atLowerCornerOf(ahead.getClockWise().getNormal());
        Vec3 mine;
        Vec3 theirs;
        switch (act) {
            case BATH_HAIR -> {
                mine = middle.add(front.scale(0.2));
                theirs = middle.add(front.scale(-0.45));
            }
            case BATH_SPLASH -> {
                mine = middle.add(front.scale(-0.55));
                theirs = middle.add(front.scale(0.55));
            }
            default -> {
                double apart = act == Act.BATH_SHOULDER ? 0.27 : 0.4;
                mine = middle.add(front.scale(-0.45)).add(right.scale(-apart));
                theirs = middle.add(front.scale(-0.45)).add(right.scale(apart));
            }
        }
        player.stopRiding();
        player.teleportTo(player.serverLevel(), mine.x, mine.y, mine.z, yaw, 10);
        return new Scene(act, player, npc, mine, theirs, yaw, act == Act.BATH_SPLASH ? yaw + 180 : yaw, 0);
    }

    /** A quick puff, and they wear something else. */
    static void change(Scene scene) {
        ServerLevel level = Mca.level(scene.npc);
        for (LivingEntity who : new LivingEntity[]{scene.npc, scene.player}) {
            level.sendParticles(ParticleTypes.CLOUD, who.getX(), who.getY() + 0.9, who.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
        }
        level.playSound(null, scene.npc.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 0.8F, 1.1F);
        level.playSound(null, scene.npc.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.3F, 1.2F);
    }

    /** @return false when the tub is gone */
    static boolean tick(Scene scene, ServerLevel level) {
        Vec3 middle = scene.act == Act.BATH_HAIR ? scene.npcAt : scene.npcAt.add(scene.playerAt).scale(0.5);
        if (!level.getBlockState(BlockPos.containing(middle)).is(BLOCK.get())) {
            return false;
        }
        int age = scene.age;
        if (scene.act == Act.BATH_SPLASH ? age % 24 == 12 : age % 90 == 50) {
            LivingEntity by = age % 48 < 24 ? scene.npc : scene.player;
            LivingEntity at = by == scene.npc ? scene.player : scene.npc;
            boolean splash = scene.act == Act.BATH_SPLASH;
            Vec3 to = splash ? at.position() : middle;
            level.sendParticles(ParticleTypes.SPLASH, to.x, to.y + (splash ? 1.1 : 0.65), to.z, splash ? 40 : 6, 0.3, splash ? 0.25 : 0.02, 0.3, 0.1);
            level.playSound(null, scene.npc.blockPosition(), splash ? SoundEvents.PLAYER_SPLASH : SoundEvents.PLAYER_SWIM, SoundSource.NEUTRAL, splash ? 0.35F : 0.15F, 1.3F);
        }
        if (scene.act == Act.BATH_HAIR && age % 10 == 0 && age > 15) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, scene.playerAt.x, scene.playerAt.y + 1.3, scene.playerAt.z, 5, 0.22, 0.12, 0.22, 0.01);
        }
        return true;
    }
}
