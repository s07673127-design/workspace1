package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One running interaction on the server. */
public final class Scene {
    /** In the data of the NPC: what they really hold while they hold something for the scene. */
    static final String HAND = "McaTogetherHand";
    static final double BESIDE = 0.85;
    private static final int WALK_IN = 10;

    public final Act act;
    @Nullable
    final ServerPlayer player;
    final VillagerEntityMCA npc;
    final Vec3 playerAt;
    final Vec3 npcAt;
    final float playerYaw;
    public final float npcYaw;
    public final int detail;
    public int age;
    /** TAG: whether the player has to catch. SNOWBALLS: hits. */
    boolean playerCatches = true;
    int playerPoints;
    int npcPoints;
    /** MUSIC: the song has begun. */
    boolean playing;
    /** What the NPC holds during the scene; villagers like to empty their hands on their own. */
    private ItemStack held = ItemStack.EMPTY;
    private final Vec3 from;
    /** TRY_ON: as long as it is not clear whose it is. */
    ItemStack outfit = ItemStack.EMPTY;
    private int pause;
    /** PEE and POOP: that somebody is watching. */
    boolean noticed;
    private int apart;
    /** COOK and at a table: the meal, the chairs, and the invitation that it belongs to. */
    ItemStack dish = ItemStack.EMPTY;
    @Nullable
    Dinner dinner;
    @Nullable
    private Table.Seat npcSeat;
    @Nullable
    private Table.Seat playerSeat;
    final List<BlockPos> blanket = new ArrayList<>();

    Scene(Act act, @Nullable ServerPlayer player, VillagerEntityMCA npc, Vec3 playerAt, Vec3 npcAt, float playerYaw, float npcYaw, int detail) {
        this.act = act;
        this.player = player;
        this.npc = npc;
        this.playerAt = playerAt;
        this.npcAt = npcAt;
        this.playerYaw = playerYaw;
        this.npcYaw = npcYaw;
        this.detail = detail;
        // Not straight across: the fire is in the way.
        from = act == Act.CAMPFIRE ? npcAt.add(npcAt.subtract(playerAt)) : npc.position();
    }

    static Scene table(Act act, @Nullable ServerPlayer player, VillagerEntityMCA npc, Table.Seat npcSeat, @Nullable Table.Seat playerSeat, ItemStack dish) {
        ServerLevel level = Mca.level(npc);
        Vec3 at = npcSeat.at(level);
        Scene scene = new Scene(act, player, npc, playerSeat == null ? at : playerSeat.at(level), at, playerSeat == null ? 0 : playerSeat.yaw(), npcSeat.yaw(), 0);
        scene.npcSeat = npcSeat;
        scene.playerSeat = playerSeat;
        scene.dish = dish.copy();
        return scene;
    }

    /** When a villager pushes: three times, as the player does in Realistic Life. */
    public static int push(int which, int length) {
        int first = Math.min(16, length / 6);
        int last = Math.max(first, length - 44);
        return first + Math.round((last - first) * new float[]{0, 0.5F, 0.88F}[which]);
    }

    int length() {
        return act == Act.PEE || act == Act.POOP ? Config.TOILET_SECONDS.get() * 20 : act.ticks;
    }

    Net.Show show() {
        return new Net.Show(act, player == null ? -1 : player.getId(), npc.getId(), age, length(), playerAt, npcAt, playerYaw, npcYaw, detail);
    }

    void begin() {
        switch (act) {
            case TOAST -> hold(new ItemStack(Items.HONEY_BOTTLE));
            case SNOWBALLS -> {
                hold(new ItemStack(Items.SNOWBALL));
                if (player.getInventory().countItem(Items.SNOWBALL) < 8) {
                    player.getInventory().add(new ItemStack(Items.SNOWBALL, 8));
                }
            }
            case MEAL -> {
                ItemStack food = player.getMainHandItem();
                hold(food.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    food.shrink(1);
                }
            }
            case MUSIC -> Music.begin(this);
            case PICNIC -> {
                hold(new ItemStack(npc.getRandom().nextBoolean() ? Items.BREAD : Items.PUMPKIN_PIE));
                BlockPos middle = BlockPos.containing(playerAt.add(npcAt).scale(0.5).add(0, 0.1, 0));
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
                    if (Litter.of(Mca.level(npc)).put(Mca.level(npc), pos.immutable(), Blocks.RED_CARPET.defaultBlockState(), length() + 40)) {
                        blanket.add(pos.immutable());
                    }
                }
            }
            case DINNER -> {
                hold(new ItemStack(Items.COOKED_BEEF));
                BlockPos middle = BlockPos.containing(playerAt.add(npcAt).scale(0.5).add(0, 0.1, 0));
                if (Litter.of(Mca.level(npc)).put(Mca.level(npc), middle, Blocks.RED_CANDLE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true), length() + 40)) {
                    blanket.add(middle);
                }
            }
            case TRY_ON -> hold(outfit.copy());
            case DINE, TABLE_MEAL, TABLE_DINNER -> hold(new ItemStack(Table.PLATE.get()));
            case BED_READ -> hold(new ItemStack(Items.BOOK));
            case FEED_CAKE -> hold(new ItemStack(Items.CAKE));
            case LOVE_LETTER -> hold(new ItemStack(Items.PAPER));
            case FLOWERS -> hold(new ItemStack(Items.POPPY));
            case BATH_RELAX, BATH_SHOULDER, BATH_HAIR, BATH_SPLASH -> Bath.change(this);
            case TAG -> Mca.say(npc, player, "tag.start");
            default -> {
            }
        }
    }

    /** Puts something into the hand of the NPC. What was there is kept in their data, so that nothing is lost even if the game stops now. */
    void hold(ItemStack stack) {
        take(npc, stack);
        held = stack;
    }

    static void take(VillagerEntityMCA npc, ItemStack stack) {
        CompoundTag data = npc.getPersistentData();
        if (!data.contains(HAND)) {
            data.put(HAND, npc.getMainHandItem().save(new CompoundTag()));
        }
        npc.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    static void giveBack(VillagerEntityMCA npc) {
        CompoundTag data = npc.getPersistentData();
        if (data.contains(HAND)) {
            npc.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.of(data.getCompound(HAND)));
            data.remove(HAND);
        }
    }

    /** @return false when it is over */
    boolean tick() {
        age++;
        if (!npc.isAlive() || npc.isRemoved() || npc.hurtTime > 0 && act != Act.SNOWBALLS
                || player != null && (!player.isAlive() || player.hasDisconnected() || player.level() != npc.level() || player.hurtTime > 0 && act != Act.SNOWBALLS)) {
            return false;
        }
        if (length() > 0 && age >= length()) {
            return false;
        }
        if (!held.isEmpty() && npc.getMainHandItem() != held) {
            npc.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
        Mca.hold(npc, act != Act.TAG && act != Act.SNOWBALLS);
        talk();
        if (act.moves()) {
            return move();
        }
        // Everybody at their place.
        double way = Mth.clamp(age / (double) WALK_IN, 0, 1);
        Vec3 at = from.lerp(npcAt, way);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.fallDistance = 0;
        npc.setPos(at.x, at.y, at.z);
        turn(npc, npcYaw);
        if (player != null && (player.isShiftKeyDown() && age > 15 || player.position().distanceToSqr(playerAt) > (act == Act.SLEEP_HUG ? 2.5 : 0.5) && age > 5)) {
            return false;
        }
        if (act == Act.RAIN_DANCE && !npc.level().isRaining()) {
            return false;
        }
        if (act == Act.SLEEP_HUG && age > 5 && !player.isSleeping()) {
            return false;
        }
        if (act.bath() && !Bath.tick(this, Mca.level(npc))) {
            return false;
        }
        if (act.atTable() && age % 10 == 0 && !(npcSeat.isThere(Mca.level(npc)) && (playerSeat == null || playerSeat.isThere(Mca.level(npc))))) {
            return false;
        }
        effects();
        return true;
    }

    /** They eat until here; after that two at a table raise their glasses. */
    public static int eaten(Act act) {
        return act == Act.DINE ? act.ticks - 60 : act.ticks - 150;
    }

    private void table(ServerLevel level) {
        if (age == 2 && act == Act.TABLE_DINNER) {
            Table.lay(level, npcSeat.table(), null, ItemStack.EMPTY, length() + 40);
            if (!npcSeat.table().equals(playerSeat.table())) {
                Table.lay(level, playerSeat.table(), null, ItemStack.EMPTY, length() + 40);
            }
            level.playSound(null, npcSeat.table(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.5F, 1.2F);
        } else if (age == 20) {
            for (Table.Seat seat : new Table.Seat[]{npcSeat, playerSeat}) {
                if (seat != null) {
                    Table.lay(level, seat.table(), seat.side(), dish, length() + 40);
                }
            }
            level.playSound(null, npcSeat.table(), SoundEvents.DECORATED_POT_HIT, SoundSource.BLOCKS, 0.9F, 1.4F);
            hold(new ItemStack(Table.FORK.get()));
        } else if (age > 34 && age < eaten(act) && (age % 32 == 8 || age % 32 == 14)) {
            bite(level, npc, dish);
            if (player != null) {
                bite(level, player, dish);
            }
        } else if (age == eaten(act)) {
            for (Table.Seat seat : new Table.Seat[]{npcSeat, playerSeat}) {
                if (seat != null) {
                    Table.serve(level, seat.table(), seat.side(), ItemStack.EMPTY);
                }
            }
            if (player == null) {
                level.playSound(null, npc.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.NEUTRAL, 0.25F, 1.3F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, npc.getX(), npc.getY() + 1.5, npc.getZ(), 5, 0.3, 0.2, 0.3, 0);
            } else {
                hold(new ItemStack(Items.HONEY_BOTTLE));
            }
        }
        if (player == null) {
            return;
        }
        boolean romantic = act == Act.TABLE_DINNER;
        String words = romantic ? "table.romantic." : "table.friend.";
        if (age == 40 || age == 150 || age == 260 && romantic) {
            Mca.say(npc, player, words + (age / 110 * 2 + 1 + npc.getRandom().nextInt(2)));
        } else if (age == eaten(act) + 12) {
            Mca.say(npc, player, words + "toast");
        } else if (age == eaten(act) + 50) {
            level.playSound(null, npcSeat.table(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
        } else if (age == eaten(act) + 75 || age == eaten(act) + 87) {
            level.playSound(null, npcSeat.table(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5F, 1);
        } else if (age == eaten(act) + 110) {
            if (romantic) {
                hearts(level, 5);
            } else {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (npc.getX() + player.getX()) / 2, npc.getY() + 1.3, (npc.getZ() + player.getZ()) / 2, 10, 0.6, 0.3, 0.6, 0);
            }
        }
    }

    private static void turn(LivingEntity who, float yaw) {
        who.setYRot(yaw);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        who.setXRot(0);
    }

    /** What was said already; nothing is said twice before everything was said once. */
    private final java.util.Set<String> said = new java.util.HashSet<>();

    /** Says one of the lines what.1 to what.count. */
    private void say(String what, int count) {
        List<String> left = new java.util.ArrayList<>();
        for (int i = 1; i <= count; i++) {
            if (!said.contains(what + "." + i)) {
                left.add(what + "." + i);
            }
        }
        if (left.isEmpty()) {
            said.removeIf(each -> each.startsWith(what + "."));
            say(what, count);
            return;
        }
        String line = left.get(npc.getRandom().nextInt(left.size()));
        said.add(line);
        Mca.say(npc, player, line);
    }

    /** Those that have no words of their own say one of some lines; in long ones they speak again from time to time. */
    private void talk() {
        if (player == null || !act.talks()) {
            return;
        }
        boolean cozy = act.inBed() || act.bath();
        if (age == 14 || length() == 0 && !cozy && age % 700 == 0) {
            say("line." + act.id(), cozy ? 4 : 2);
        } else if (cozy && act != Act.SLEEP_HUG && age % CHAT == 0) {
            // Every third time something about what they do, otherwise about anything.
            if (age / CHAT % 3 == 0) {
                say("line." + act.id(), 4);
            } else {
                say(act.bath() ? "bath" : "bed", 12);
            }
        }
    }

    /** Ticks between two lines in bed and in the bath. */
    public static final int CHAT = 260;

    private void effects() {
        ServerLevel level = Mca.level(npc);
        RandomSource random = npc.getRandom();
        switch (act) {
            case BED_READ -> {
                if (age % 160 == 80) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.7F, 1);
                }
                if (age % 300 == 100) {
                    say("read", 8);
                }
            }
            case BED_TALK -> {
                if (age % CHAT == 60) {
                    say("pillow", 12);
                }
            }
            case LIFT, SLOW_DANCE, LIE_HUG, SLEEP_HUG, BED_HANDS, BED_SHOULDER, BED_BACK_HUG, BED_CUDDLE -> {
                if (age % 50 == 20) {
                    hearts(level, 1);
                }
                if (act == Act.SLOW_DANCE && age % 20 == 0) {
                    level.sendParticles(ParticleTypes.NOTE, npc.getX(), npc.getY() + 2.1, npc.getZ(), 1, 0.4, 0.1, 0.4, 1);
                    // A slow waltz: one low note, two high ones.
                    int beat = age / 20;
                    float[] low = {0.53F, 0.71F, 0.6F, 0.79F};
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 0.5F,
                            low[beat / 3 % 4] * (beat % 3 == 0 ? 1 : beat % 3 == 1 ? 1.5F : 1.89F));
                }
            }
            case CAMPFIRE -> {
                if (age % 60 == 40) {
                    hearts(level, 1);
                }
                return;
            }
            case MEAL, EAT, PICNIC -> {
                if (age > 20 && age % 8 == 0 && age < length() - 15) {
                    ItemStack food = npc.getMainHandItem();
                    bite(level, npc, food);
                    if (player != null) {
                        bite(level, player, food);
                    }
                }
            }
            case DINNER -> {
                if (age == 200) {
                    hold(new ItemStack(Items.HONEY_BOTTLE));
                    Mca.say(npc, player, "dinner");
                } else if (age == 240) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
                } else if (age == 300) {
                    hearts(level, 4);
                } else if (age > 20 && age < 185 && age % 8 == 0) {
                    bite(level, npc, npc.getMainHandItem());
                }
            }
            case FEED_CAKE -> {
                if (age == 50 || age == 125) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.6F, 1);
                    hearts(level, 2);
                } else if (age == 70) {
                    Mca.say(npc, player, "cake");
                }
            }
            case LOVE_LETTER -> {
                if (age == 50) {
                    hearts(level, 3);
                    Mca.say(npc, player, "letter");
                }
            }
            case RAIN_DANCE -> {
                if (age % 10 == 0) {
                    level.sendParticles(ParticleTypes.SPLASH, npc.getX(), npc.getY() + 0.1, npc.getZ(), 12, 0.5, 0.05, 0.5, 0);
                    level.playSound(null, npc.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.12F, 1.7F);
                }
                if (age % 80 == 60) {
                    hearts(level, 2);
                }
            }
            case TOAST -> {
                if (age == 24) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
                } else if (age > 45 && age < 75 && age % 8 == 0) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5F, 1);
                }
            }
            case ROCK_PAPER_SCISSORS -> {
                if (age == 15 || age == 25 || age == 35) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1, 1);
                } else if (age == 46) {
                    result();
                }
            }
            case STARGAZE -> {
                if (age % 300 == 100) {
                    Mca.say(npc, player, "stars." + (1 + random.nextInt(4)));
                }
            }
            case PINKY_PROMISE -> {
                if (age == 40) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (npc.getX() + player.getX()) / 2, npc.getY() + 1.1, (npc.getZ() + player.getZ()) / 2, 8, 0.2, 0.2, 0.2, 0);
                }
            }
            case HUG, SHOULDER_REST, BATH_SHOULDER -> {
                if (age % 50 == 30) {
                    hearts(level, 1);
                }
            }
            case FIX_HAIR -> {
                if (age == 75 || age == 145) {
                    hearts(level, 2);
                } else if (age == 80) {
                    Mca.say(npc, player, "hair");
                }
            }
            case TRY_ON -> Outfits.tick(this, level);
            case FAMILY -> {
                if (age % 15 == 0 && age < 110) {
                    hearts(level, 2);
                }
            }
            case HAND_KISS, HEART_HANDS -> {
                if (age == 45) {
                    hearts(level, 4);
                }
            }
            case FLOWERS -> {
                if (age == 50) {
                    hearts(level, 3);
                    Mca.say(npc, player, "flowers." + (1 + random.nextInt(2)));
                }
            }
            case TWIRL -> {
                if (age == 20 || age == 45) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6F, age == 20 ? 1 : 1.5F);
                } else if (age == 74) {
                    hearts(level, 3);
                }
            }
            case SERENADE -> {
                if (age % 12 == 0 && age < length() - 20) {
                    float[] song = {1, 1.19F, 1.5F, 1.33F, 1.19F, 1, 0.89F, 1.19F, 1};
                    level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.RECORDS, 0.6F, song[age / 12 % song.length]);
                    level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 2, player.getZ(), 1, 0.3, 0.1, 0.3, 1);
                }
                if (age == length() - 25) {
                    hearts(level, 4);
                    Mca.say(npc, player, "serenade");
                }
            }
            case SWEET_WORDS -> {
                if (age == 30) {
                    hearts(level, 3);
                    Mca.say(npc, player, "sweet." + (1 + random.nextInt(4)));
                }
            }
            case RATE_OUTFIT -> {
                if (age == 25) {
                    Mca.say(npc, player, "rated." + detail);
                } else if (age == 65) {
                    int points = outfit();
                    Mca.say(npc, player, "rate." + (points >= 9 ? "great" : points >= 7 ? "good" : "fair"), points);
                    if (points >= 7) {
                        hearts(level, 2);
                    }
                }
            }
            case HIGH_FIVE, FIST_BUMP -> {
                if (age == 22) {
                    clap(level, 1.5F);
                }
            }
            case HANDSHAKE -> {
                if (age == 22 || age == 42 || age == 62 || age == 82) {
                    clap(level, 0.9F + age * 0.01F);
                }
            }
            case JOKE -> {
                if (age == 15) {
                    Mca.say(npc, player, "joke." + (1 + random.nextInt(5)));
                } else if (age == 60) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, npc.getX(), npc.getY() + 1.8, npc.getZ(), 8, 0.4, 0.2, 0.4, 0);
                }
            }
            case ARM_IN_ARM -> {
                if (age % 20 == 0 && age < length() - 20) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.RECORDS, 0.5F, new float[]{1, 1.26F, 1.5F, 1.26F}[age / 20 % 4]);
                    level.sendParticles(ParticleTypes.NOTE, npc.getX(), npc.getY() + 2.1, npc.getZ(), 1, 0.4, 0.1, 0.4, 1);
                }
            }
            case HAGGLE -> {
                if (age == 15) {
                    Mca.say(npc, player, "haggle.start");
                } else if (age == 75) {
                    clap(level, 1);
                    Mca.say(npc, player, "haggle.deal");
                }
            }
            case NEIGHBOUR -> {
                if (age == 20) {
                    Mca.say(npc, player, "neighbour." + (1 + random.nextInt(4)));
                }
            }
            case PEE, POOP -> Toilet.effects(this, level);
            case COOK -> Kitchen.tick(this, level);
            case DINE, TABLE_MEAL, TABLE_DINNER -> table(level);
            default -> {
            }
        }
    }

    private void clap(ServerLevel level, float pitch) {
        level.playSound(null, npc.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.8F, pitch);
        level.sendParticles(ParticleTypes.CRIT, (npc.getX() + player.getX()) / 2, npc.getY() + 1.3, (npc.getZ() + player.getZ()) / 2, 6, 0.1, 0.1, 0.1, 0.1);
    }

    /** 1 to 10: everybody has their own taste, and likes a complete set. */
    int outfit() {
        long taste = npc.getUUID().getLeastSignificantBits();
        int worn = 0;
        java.util.Set<Object> kinds = new java.util.HashSet<>();
        for (ItemStack piece : player.getArmorSlots()) {
            if (!piece.isEmpty()) {
                worn++;
                taste = taste * 31 + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(piece.getItem()).hashCode();
                kinds.add(piece.getItem() instanceof net.minecraft.world.item.ArmorItem armor ? armor.getMaterial() : piece.getItem());
            }
        }
        int set = worn > 1 && kinds.size() == 1 ? worn - 1 : 0;
        return Mth.clamp(5 + RandomSource.create(taste).nextInt(4) + set, 1, 10);
    }

    private void hearts(ServerLevel level, int count) {
        level.sendParticles(ParticleTypes.HEART, (npc.getX() + player.getX()) / 2, npc.getY() + (act.lies() ? 0.8 : 1.9), (npc.getZ() + player.getZ()) / 2, count, 0.3, 0.15, 0.3, 0);
    }

    private static void bite(ServerLevel level, LivingEntity who, ItemStack food) {
        if (food.isEmpty()) {
            return;
        }
        Vec3 mouth = who.position().add(Vec3.directionFromRotation(0, who.getYRot()).scale(0.35)).add(0, who.getBbHeight() * 0.75, 0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), mouth.x, mouth.y, mouth.z, 3, 0.05, 0.05, 0.05, 0.02);
        level.playSound(null, who.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5F, 0.9F + who.getRandom().nextFloat() * 0.2F);
    }

    /** detail holds both choices: player + 3 * NPC; 0 rock, 1 paper, 2 scissors. */
    private void result() {
        int mine = detail % 3;
        int theirs = detail / 3;
        int won = Math.floorMod(mine - theirs, 3);
        Component result = Component.translatable("chat.mcatogether.rps." + (won == 0 ? "draw" : won == 1 ? "player" : "npc"),
                Component.translatable("chat.mcatogether.rps." + mine), Component.translatable("chat.mcatogether.rps." + theirs));
        player.sendSystemMessage(Component.translatable("chat.mcatogether.says", npc.getDisplayName(), result));
        if (won != 0) {
            (won == 1 ? player : npc).playSound(SoundEvents.PLAYER_LEVELUP, 0.4F, 1.6F);
        }
    }

    // Those in which both walk

    private boolean move() {
        double distance = npc.distanceTo(player);
        switch (act) {
            case HOLD_HANDS, UMBRELLA -> {
                if (act == Act.UMBRELLA && age % 20 == 0 && !npc.level().isRaining()) {
                    return false;
                }
                if (distance > 8 || player.isShiftKeyDown() && age > 15 || player.isPassenger() || player.getAbilities().flying) {
                    return false;
                }
                float yaw = player.getYRot();
                Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
                Vec3 goal = player.position().add(right.scale(BESIDE));
                Vec3 step = goal.subtract(npc.position());
                npc.setMaxUpStep(1.1F);
                double far = step.horizontalDistance();
                if (far > 0.02) {
                    double most = Math.min(far, far > 1.5 ? 0.45 : 0.36);
                    npc.move(MoverType.SELF, new Vec3(step.x / far * most, npc.isInWater() ? 0.05 : 0, step.z / far * most));
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                turn(npc, yaw);
                // Hangs behind a wall: gives up after a while.
                apart = far > 2 ? apart + 1 : 0;
                if (age % 200 == 100) {
                    hearts(Mca.level(npc), 1);
                }
                return apart < 60;
            }
            case MUSIC -> {
                if (distance > 10) {
                    return false;
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                npc.getLookControl().setLookAt(player);
                return Music.goesOn(this);
            }
            case HELP -> {
                if (distance > 7) {
                    return false;
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                if (age % 20 == 0) {
                    work();
                }
                return true;
            }
            case TAG -> {
                return tag(distance);
            }
            default -> {
                return snowballs(distance);
            }
        }
    }

    private boolean tag(double distance) {
        if (distance > 32) {
            return false;
        }
        pause = Math.max(0, pause - 1);
        if (age % 5 == 0 && npc.onGround()) {
            if (playerCatches) {
                if (distance < 9) {
                    Vec3 away = DefaultRandomPos.getPosAway(npc, 10, 5, player.position());
                    if (away != null) {
                        goal = away;
                    }
                }
            } else {
                goal = pause > 0 ? null : player.position();
            }
        }
        if (goal != null) {
            npc.getNavigation().moveTo(goal.x, goal.y, goal.z, playerCatches ? 0.85 : 0.95);
        }
        if (!playerCatches && pause == 0 && distance < 1.5) {
            npcPoints++;
            caught(true);
        }
        return true;
    }

    @Nullable
    private Vec3 goal;

    /** Somebody was touched: now the other one runs. */
    void caught(boolean playerNext) {
        playerCatches = playerNext;
        pause = 50;
        goal = null;
        npc.swing(InteractionHand.MAIN_HAND);
        Mca.level(npc).playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1, playerNext ? 0.8F : 1.4F);
        player.displayClientMessage(Component.translatable("chat.mcatogether.tag." + (playerNext ? "you" : "they"), playerPoints, npcPoints), true);
    }

    boolean mayTouch() {
        return pause == 0;
    }

    private boolean snowballs(double distance) {
        if (distance > 32) {
            return false;
        }
        npc.getLookControl().setLookAt(player, 60, 60);
        if (age % 12 == 0 && (distance < 5 || distance > 11)) {
            Vec3 place = distance < 5 ? DefaultRandomPos.getPosAway(npc, 7, 3, player.position()) : player.position();
            goal = place;
        }
        if (goal != null && (distance < 5 || distance > 11)) {
            npc.getNavigation().moveTo(goal.x, goal.y, goal.z, 0.7);
        }
        if (age > 30 && --pause <= 0 && npc.hasLineOfSight(player)) {
            pause = 20 + npc.getRandom().nextInt(20);
            npc.swing(InteractionHand.MAIN_HAND);
            Snowball ball = new Snowball(npc.level(), npc);
            Vec3 way = player.getEyePosition().subtract(ball.position());
            ball.shoot(way.x, way.y - 0.3 + way.horizontalDistance() * 0.12, way.z, 1.1F, 6);
            npc.level().addFreshEntity(ball);
            npc.playSound(SoundEvents.SNOWBALL_THROW, 0.6F, 0.5F);
        }
        return true;
    }

    /** A snowball of one of the two has met the other one. */
    void snowballHit(Entity thrower) {
        if (thrower == player) {
            playerPoints++;
        } else {
            npcPoints++;
        }
        Entity hit = thrower == player ? npc : player;
        Mca.level(npc).sendParticles(ParticleTypes.ITEM_SNOWBALL, hit.getX(), hit.getY() + 1.2, hit.getZ(), 12, 0.2, 0.3, 0.2, 0.1);
        hit.playSound(SoundEvents.SNOW_BREAK, 1, 1);
        player.displayClientMessage(Component.translatable("chat.mcatogether.snowballs.score", playerPoints, npcPoints), true);
    }

    /** The everyday work of this villager goes faster with four hands. */
    private void work() {
        ServerLevel level = Mca.level(npc);
        npc.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, npc.blockPosition(), SoundEvents.VILLAGER_WORK_FARMER, SoundSource.NEUTRAL, 0.5F, 1);
        if (farms()) {
            List<BlockPos> crops = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(npc.blockPosition().offset(-6, -1, -6), npc.blockPosition().offset(6, 1, 6))) {
                if (level.getBlockState(at).getBlock() instanceof CropBlock crop && crop.isValidBonemealTarget(level, at, level.getBlockState(at), false)) {
                    crops.add(at.immutable());
                }
            }
            if (!crops.isEmpty()) {
                BlockPos at = crops.get(npc.getRandom().nextInt(crops.size()));
                ((BonemealableBlock) level.getBlockState(at).getBlock()).performBonemeal(level, level.random, at, level.getBlockState(at));
                level.levelEvent(1505, at, 0);
            }
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, npc.getX(), npc.getY() + 1, npc.getZ(), 3, 0.5, 0.5, 0.5, 0);
    }

    private boolean farms() {
        VillagerProfession job = npc.getProfession();
        return job == VillagerProfession.FARMER || job == VillagerProfession.NONE;
    }

    /** A written book that the player keeps. */
    private ItemStack letter() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Love letter");
        tag.putString("author", npc.getName().getString());
        net.minecraft.nbt.ListTag pages = new net.minecraft.nbt.ListTag();
        pages.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(
                net.minecraft.network.chat.Component.translatable("book.mcatogether.letter." + (1 + npc.getRandom().nextInt(3)), player.getName(), npc.getName()))));
        tag.put("pages", pages);
        book.setHoverName(net.minecraft.network.chat.Component.translatable("book.mcatogether.letter", npc.getName()));
        return book;
    }

    void end(boolean finished) {
        if (act == Act.TRY_ON) {
            Outfits.back(this);
        } else if (act == Act.FAMILY) {
            Family.news(npc, player);
        }
        if (act.bath()) {
            Bath.change(this);
            // Back to where they came from: villagers do not climb out on their own.
            if (npc.isAlive() && npc.level().noCollision(npc, npc.getBoundingBox().move(from.subtract(npc.position())).deflate(0.05))) {
                npc.teleportTo(from.x, from.y, from.z);
            }
        }
        if (act.toilet() && Toilet.how(detail) == Toilet.ON_TOILET && npc.isAlive()) {
            // Stands up in front of it, not in it.
            Vec3 front = npcAt.add(Vec3.directionFromRotation(0, npcYaw).scale(0.7));
            npc.setPos(front.x, front.y, front.z);
        }
        if (act.atTable()) {
            for (Table.Seat seat : new Table.Seat[]{npcSeat, playerSeat}) {
                if (seat != null) {
                    Table.clear(Mca.level(npc), seat.table(), seat.side());
                    if (act == Act.TABLE_DINNER) {
                        Table.clear(Mca.level(npc), seat.table(), null);
                    }
                }
            }
            // Stands up beside the chair: villagers do not climb down on their own.
            if (npc.isAlive() && npc.level().noCollision(npc, npc.getBoundingBox().move(from.subtract(npc.position())).deflate(0.05))) {
                npc.teleportTo(from.x, from.y, from.z);
            }
        }
        giveBack(npc);
        blanket.forEach(pos -> Litter.of(Mca.level(npc)).take(Mca.level(npc), pos));
        npc.setMaxUpStep(0.6F);
        if (npc.isAlive()) {
            npc.getNavigation().stop();
        }
        if (player == null) {
            if (act == Act.EAT || act == Act.DINE && finished) {
                npc.heal(4);
            }
            if (act == Act.COOK) {
                Kitchen.over(this, finished);
            }
            return;
        }
        if (act == Act.HELP && finished && !farms()) {
            npc.restock();
        }
        if (act == Act.SNOWBALLS || act == Act.TAG) {
            player.displayClientMessage(Component.translatable("chat.mcatogether.score", playerPoints, npcPoints), false);
        }
        if (act == Act.HAGGLE && finished) {
            player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 2400, 0));
        }
        if (act == Act.NEIGHBOUR && finished && Scenes.daily(npc, player)) {
            ItemStack gift = new ItemStack(new net.minecraft.world.item.Item[]{Items.BREAD, Items.APPLE, Items.CARROT, Items.EGG, Items.PUMPKIN_PIE}[npc.getRandom().nextInt(5)]);
            Mca.say(npc, player, "neighbour.gift", gift.getHoverName());
            if (!player.getInventory().add(gift)) {
                player.drop(gift, false);
            }
        }
        if (act == Act.FLOWERS && finished && Scenes.daily(npc, player)) {
            player.getInventory().add(new ItemStack(Items.POPPY));
        }
        if (act == Act.LOVE_LETTER && finished && Scenes.daily(npc, player)) {
            Mca.give(player, letter());
        }
        if ((act == Act.DINNER || act == Act.FEED_CAKE) && finished && Scenes.daily(npc, player)) {
            player.getFoodData().eat(act == Act.DINNER ? 8 : 2, 0.6F);
            npc.heal(4);
        }
        if (act.invites() && finished) {
            npc.heal(4);
            if (Scenes.daily(npc, player)) {
                player.getFoodData().eat(8, 0.6F);
            }
        }
        if (act == Act.PICNIC && finished && Scenes.daily(npc, player)) {
            player.getFoodData().eat(6, 0.6F);
            npc.heal(4);
        }
        if (act == Act.MEAL && finished) {
            player.getFoodData().eat(3, 0.6F);
            npc.heal(4);
        }
        // Hearts only for things done properly: to the end, or at least ten seconds long.
        if ((finished || length() == 0 && age > 200) && npc.isAlive() && Scenes.givesHearts(npc, act)) {
            Mca.reward(npc, player, act == Act.HELP ? 6 : act.who == Act.Who.PARTNER ? 5 : 4);
        }
    }

    static ItemStack item(String id) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)));
    }
}
