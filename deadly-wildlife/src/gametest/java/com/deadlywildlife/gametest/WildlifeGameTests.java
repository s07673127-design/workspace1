package com.deadlywildlife.gametest;

import com.deadlywildlife.Config;
import com.deadlywildlife.DeadlyWildlife;
import com.deadlywildlife.Species;
import com.deadlywildlife.entity.DeadlyAnimal;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(DeadlyWildlife.ID)
@PrefixGameTestTemplate(false)
public final class WildlifeGameTests {
    private static final String ARENA = "arena";
    private static final BlockPos MIDDLE = new BlockPos(8, 2, 8);

    private WildlifeGameTests() {
    }

    private static void room(GameTestHelper helper, boolean water) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 16, 8, 16)) {
            boolean edge = pos.getX() == 0 || pos.getX() == 16 || pos.getZ() == 0 || pos.getZ() == 16;
            helper.setBlock(pos, pos.getY() == 1 ? Blocks.DIRT : edge ? Blocks.GLASS : water && pos.getY() < 7 ? Blocks.WATER : Blocks.AIR);
        }
        helper.setBlock(new BlockPos(0, 0, 0), Blocks.STONE);
    }

    private static DeadlyAnimal animal(GameTestHelper helper, String id, BlockPos pos) {
        DeadlyAnimal animal = helper.spawn(DeadlyWildlife.TYPES.get(id).get(), pos);
        animal.setPersistenceRequired();
        return animal;
    }

    private static DeadlyAnimal still(GameTestHelper helper, String id, BlockPos pos) {
        DeadlyAnimal animal = animal(helper, id, pos);
        animal.setNoAi(true);
        return animal;
    }

    private static <T extends Mob> T dummy(GameTestHelper helper, EntityType<T> type, BlockPos pos, double health) {
        T mob = helper.spawnWithNoFreeWill(type, pos);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        return mob;
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        player.setHealth(400);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static MobEffect venom(String name) {
        return DeadlyWildlife.VENOMS.get(name).get();
    }

    // All 50

    @GameTestGenerator
    public static Collection<TestFunction> everyAnimal() {
        List<TestFunction> tests = new ArrayList<>();
        for (int i = 0; i < Species.ALL.size(); i++) {
            Species species = Species.ALL.get(i);
            tests.add(new TestFunction("all" + i / 10, "animal_" + species.id, DeadlyWildlife.ID + ":" + ARENA, 200, 0, true, helper -> lives(helper, species)));
        }
        return tests;
    }

    private static void lives(GameTestHelper helper, Species species) {
        room(helper, species.swims());
        DeadlyAnimal animal = animal(helper, species.id, MIDDLE);
        DeadlyAnimal fighter = still(helper, species.id, new BlockPos(3, 3, 3));
        LivingEntity victim = dummy(helper, EntityType.HUSK, new BlockPos(4, 3, 3), 300);
        helper.assertTrue(Species.ALL.size() == 50, "not 50 animals");
        helper.assertTrue(animal.species() == species, "wrong species");
        helper.assertTrue(helper.getLevel().getServer().getLootData().getLootTable(animal.getLootTable()) != LootTable.EMPTY, "no loot table");
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getTag(TagKey.create(Registries.BIOME, DeadlyWildlife.id("lives_in/" + species.id)));
        helper.assertTrue(biomes.isPresent() && biomes.get().size() > 0, "lives nowhere");
        boolean listed = biomes.get().stream().allMatch(biome -> biome.value().getMobSettings().getMobs(animal.getType().getCategory()).unwrap().stream().anyMatch(data -> data.type == animal.getType()));
        helper.assertTrue(listed, "not in the spawn list of its biomes");
        Vec3 start = animal.position();
        helper.runAfterDelay(20, () -> {
            if (species.damage > 0) {
                helper.assertTrue(fighter.doHurtTarget(victim), "attack failed");
                helper.assertTrue(victim.getHealth() < 300, "attack did no damage");
                for (Species.Venom venom : species.venom) {
                    helper.assertTrue(victim.hasEffect(venom(venom.effect)), "no " + venom.effect);
                }
            }
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(animal.isAlive(), "died: " + animal.getLastDamageSource() + " by " + animal.getLastHurtByMob() + " at " + animal.position());
            helper.assertTrue(animal.getHealth() == animal.getMaxHealth(), "lost health: " + animal.getHealth() + ", last hurt " + animal.getLastDamageSource() + " by " + animal.getLastHurtByMob());
            helper.assertTrue(animal.position().distanceTo(start) < (species.flies() ? 60 : 14) && Double.isFinite(animal.getX()), "left the room");
            helper.succeed();
        });
    }

    // Behaviour

    @GameTest(template = ARENA, batch = "cobra", timeoutTicks = 300)
    public static void cobraWarnsFirst(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal cobra = animal(helper, "king_cobra", MIDDLE);
        ServerPlayer player = player(helper, new BlockPos(8, 2, 12));
        boolean[] warned = {false};
        helper.onEachTick(() -> {
            if (cobra.state() == DeadlyAnimal.THREAT && player.getHealth() == 400) {
                warned[0] = true;
            }
            if (player.getHealth() < 400) {
                helper.assertTrue(warned[0], "no warning");
                helper.assertTrue(player.hasEffect(venom("neurotoxin")), "no venom");
                done(helper, player);
            }
        });
    }

    @GameTest(template = ARENA, batch = "cobra2", timeoutTicks = 300)
    public static void cobraLetsPlayerGo(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal cobra = animal(helper, "king_cobra", new BlockPos(3, 2, 3));
        ServerPlayer player = player(helper, new BlockPos(3, 2, 7));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cobra.state() == DeadlyAnimal.THREAT, "no warning")).thenExecute(() -> {
            Vec3 far = helper.absoluteVec(new Vec3(14.5, 2, 14.5));
            player.teleportTo(far.x, far.y, far.z);
        }).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(cobra.getTarget() == null && cobra.state() != DeadlyAnimal.THREAT && player.getHealth() == 400, "does not calm down");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "baboon", timeoutTicks = 500)
    public static void baboonStealsFood(GameTestHelper helper) {
        room(helper, false);
        ServerPlayer player = player(helper, new BlockPos(8, 2, 10));
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND));
        player.getInventory().setItem(5, new ItemStack(Items.BREAD, 4));
        DeadlyAnimal baboon = animal(helper, "chacma_baboon", MIDDLE);
        helper.runAfterDelay(80, () -> baboon.setTarget(player));
        helper.onEachTick(() -> {
            if (player.getInventory().countItem(Items.BREAD) == 3) {
                helper.assertTrue(baboon.getMainHandItem().is(Items.BREAD) && baboon.isFleeing() && baboon.getTarget() == null, "does not run away");
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 1, "stole something else");
                done(helper, player);
            }
        });
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 200)
    public static void beeDiesAfterSting(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal bee = still(helper, "killer_bee", MIDDLE);
        LivingEntity cow = dummy(helper, EntityType.COW, new BlockPos(9, 2, 8), 100);
        bee.setNoAi(false);
        bee.doHurtTarget(cow);
        helper.succeedWhen(() -> helper.assertFalse(bee.isAlive(), "bee still lives"));
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 400)
    public static void pythonHoldsUntilHurt(GameTestHelper helper) {
        holds(helper, "reticulated_python", EntityType.PIG);
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 400)
    public static void crocodileHoldsUntilHurt(GameTestHelper helper) {
        holds(helper, "saltwater_crocodile", EntityType.COW);
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 400)
    public static void gilaMonsterHoldsUntilHurt(GameTestHelper helper) {
        holds(helper, "gila_monster", EntityType.PIG);
    }

    private static void holds(GameTestHelper helper, String id, EntityType<? extends Mob> type) {
        room(helper, false);
        DeadlyAnimal animal = animal(helper, id, MIDDLE);
        LivingEntity victim = dummy(helper, type, new BlockPos(9, 2, 8), 300);
        float[] health = {0};
        helper.startSequence().thenWaitUntil(() -> {
            victim.invulnerableTime = 0;
            animal.doHurtTarget(victim);
            helper.assertTrue(animal.isHolding() && animal.state() == DeadlyAnimal.HOLD, "does not hold");
        }).thenExecute(() -> health[0] = victim.getHealth()).thenIdle(45).thenExecute(() -> {
            helper.assertTrue(victim.getHealth() < health[0], "holding does no damage");
            helper.assertTrue(animal.distanceTo(victim) < 3, "victim is away");
            animal.hurt(animal.damageSources().generic(), 12);
        }).thenIdle(2).thenExecute(() -> helper.assertFalse(animal.isHolding(), "does not let go")).thenSucceed();
    }

    @GameTest(template = ARENA, batch = "water", timeoutTicks = 200)
    public static void eelShocksTheWater(GameTestHelper helper) {
        room(helper, true);
        DeadlyAnimal eel = animal(helper, "electric_eel", MIDDLE);
        LivingEntity first = dummy(helper, EntityType.COW, new BlockPos(10, 3, 8), 100);
        LivingEntity second = dummy(helper, EntityType.PIG, new BlockPos(8, 3, 11), 100);
        eel.setTarget(first);
        helper.succeedWhen(() -> {
            helper.assertTrue(first.getHealth() < 100 && second.getHealth() < 100, "no shock for both");
            helper.assertTrue(eel.getHealth() == eel.getMaxHealth(), "eel hurt itself");
        });
    }

    @GameTest(template = ARENA, batch = "water", timeoutTicks = 200)
    public static void manOWarDriftsAndStings(GameTestHelper helper) {
        room(helper, true);
        DeadlyAnimal jelly = animal(helper, "man_o_war", MIDDLE);
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(jelly.getY() > helper.absolutePos(MIDDLE).getY() + 3, "not at the surface: " + jelly.position());
            LivingEntity swimmer = dummy(helper, EntityType.PIG, MIDDLE, 100);
            swimmer.moveTo(jelly.position().add(0, -2.5, 0));
            helper.succeedWhen(() -> helper.assertTrue(swimmer.getHealth() < 100 && swimmer.hasEffect(venom("agony")), "tentacles do nothing"));
        });
    }

    @GameTest(template = ARENA, batch = "water", timeoutTicks = 200)
    public static void sharkNeedsWater(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal shark = animal(helper, "tiger_shark", MIDDLE);
        helper.succeedWhen(() -> helper.assertTrue(shark.getHealth() < shark.getMaxHealth(), "shark is fine on land"));
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 100)
    public static void poisonFrogIsToxic(GameTestHelper helper) {
        room(helper, false);
        still(helper, "golden_poison_frog", MIDDLE);
        LivingEntity pig = dummy(helper, EntityType.PIG, MIDDLE, 100);
        LivingEntity other = dummy(helper, EntityType.PIG, new BlockPos(12, 2, 12), 100);
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.hasEffect(venom("cardiotoxin")) || pig.hasEffect(venom("neurotoxin")), "touch does nothing");
            helper.assertTrue(other.getActiveEffects().isEmpty(), "works without a touch");
        });
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 400)
    public static void honeyBadgerHuntsSnakes(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal badger = animal(helper, "honey_badger", MIDDLE);
        DeadlyAnimal cobra = animal(helper, "king_cobra", new BlockPos(11, 2, 8));
        badger.addEffect(new MobEffectInstance(venom("neurotoxin"), 200));
        helper.assertTrue(badger.getActiveEffects().isEmpty(), "badger is not immune");
        helper.runAfterDelay(5, () -> badger.setTarget(cobra));
        helper.succeedWhen(() -> {
            helper.assertTrue(cobra.getHealth() < cobra.getMaxHealth(), "badger does not fight");
            helper.assertTrue(badger.getActiveEffects().isEmpty(), "venom works on the badger");
        });
    }

    @GameTest(template = ARENA, batch = "buffalo", timeoutTicks = 400)
    public static void buffaloCharges(GameTestHelper helper) {
        room(helper, false);
        ServerPlayer player = player(helper, new BlockPos(14, 2, 8));
        DeadlyAnimal buffalo = animal(helper, "cape_buffalo", new BlockPos(4, 2, 8));
        boolean[] charged = {false};
        helper.runAfterDelay(70, () -> buffalo.setTarget(player));
        helper.onEachTick(() -> {
            charged[0] |= buffalo.state() == DeadlyAnimal.CHARGE;
            if (player.getHealth() < 400) {
                helper.assertTrue(charged[0], "hit without a charge");
                done(helper, player);
            }
        });
    }

    @GameTest(template = ARENA, batch = "leopard", timeoutTicks = 400)
    public static void leopardStopsWhenSeen(GameTestHelper helper) {
        room(helper, false);
        ServerPlayer player = player(helper, new BlockPos(14, 2, 14));
        DeadlyAnimal leopard = animal(helper, "leopard", new BlockPos(2, 2, 2));
        Vec3[] seen = {null};
        helper.startSequence().thenExecute(() -> {
            player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(16, 3, 30)));
            leopard.setTarget(player);
        }).thenWaitUntil(() -> helper.assertTrue(leopard.state() == DeadlyAnimal.SNEAK && leopard.position().distanceTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5))) > 2, "does not sneak closer")).thenExecute(() -> player.lookAt(EntityAnchorArgument.Anchor.EYES, leopard.getEyePosition())).thenIdle(12).thenExecute(() -> seen[0] = leopard.position()).thenIdle(15).thenExecute(() -> {
            helper.assertTrue(leopard.position().distanceTo(seen[0]) < .3, "moves while it is seen");
            helper.assertTrue(player.getHealth() == 400, "bit already");
        }).thenExecute(() -> player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(16, 3, 30))))
          .thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 400, "never attacks")).thenExecute(() -> done(helper, player));
    }

    private static void huntsFaction(GameTestHelper helper, String id, EntityType<? extends Mob> type) {
        room(helper, false);
        // Bright and dark enough for both the animals of the day and those of the night.
        helper.setDayTime(Species.ALL.stream().filter(species -> species.id.equals(id)).findFirst().orElseThrow().has("night") ? 18000 : 6000);
        DeadlyAnimal hunter = animal(helper, id, MIDDLE);
        LivingEntity victim = dummy(helper, type, new BlockPos(11, 2, 8), 300);
        helper.succeedWhen(() -> helper.assertTrue(victim.getLastHurtByMob() == hunter, id + " has not attacked, target " + hunter.getTarget()));
    }

    @GameTest(template = ARENA, batch = "faction_a", timeoutTicks = 600)
    public static void wildDogHuntsVillager(GameTestHelper helper) {
        huntsFaction(helper, "african_wild_dog", EntityType.VILLAGER);
    }

    @GameTest(template = ARENA, batch = "faction_b", timeoutTicks = 600)
    public static void wildDogHuntsPillager(GameTestHelper helper) {
        huntsFaction(helper, "african_wild_dog", EntityType.PILLAGER);
    }

    @GameTest(template = ARENA, batch = "faction_c", timeoutTicks = 600)
    public static void buffaloAttacksGolem(GameTestHelper helper) {
        huntsFaction(helper, "cape_buffalo", EntityType.IRON_GOLEM);
    }

    @GameTest(template = ARENA, batch = "faction_d", timeoutTicks = 600)
    public static void leopardHuntsBandit(GameTestHelper helper) {
        huntsFaction(helper, "leopard", EntityType.HUSK);
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 200)
    public static void packHelps(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal first = animal(helper, "african_wild_dog", MIDDLE);
        DeadlyAnimal second = animal(helper, "african_wild_dog", new BlockPos(12, 2, 12));
        LivingEntity husk = dummy(helper, EntityType.HUSK, new BlockPos(4, 2, 4), 300);
        first.setTarget(husk);
        helper.succeedWhen(() -> helper.assertTrue(second.getTarget() == husk, "nobody helps"));
    }

    @GameTest(template = ARENA, batch = "wolverine", timeoutTicks = 200)
    public static void wolverineBreaksGuard(GameTestHelper helper) {
        room(helper, false);
        ServerPlayer player = player(helper, new BlockPos(9, 2, 8));
        DeadlyAnimal wolverine = still(helper, "wolverine", MIDDLE);
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(wolverine.doHurtTarget(player), "no hit");
            helper.assertTrue(player.getCooldowns().isOnCooldown(Items.SHIELD), "shield still works");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 700)
    public static void venomWorks(GameTestHelper helper) {
        room(helper, false);
        LivingEntity bleeding = dummy(helper, EntityType.PIG, new BlockPos(3, 2, 3), 100);
        LivingEntity weak = dummy(helper, EntityType.PIG, new BlockPos(6, 2, 3), 2);
        LivingEntity shrunk = dummy(helper, EntityType.PIG, new BlockPos(9, 2, 3), 20);
        bleeding.addEffect(new MobEffectInstance(venom("hemotoxin"), 100));
        weak.addEffect(new MobEffectInstance(venom("neurotoxin"), 400, 1));
        shrunk.addEffect(new MobEffectInstance(venom("cytotoxin"), 100, 1));
        helper.assertTrue(shrunk.getMaxHealth() == 14, "max health is " + shrunk.getMaxHealth());
        helper.runAfterDelay(60, () -> {
            float health = bleeding.getHealth();
            helper.assertTrue(health < 100, "no bleeding");
            bleeding.heal(1);
            helper.assertTrue(bleeding.getHealth() == health, "heals while bleeding");
            bleeding.heal(4);
            helper.assertTrue(bleeding.getHealth() > health, "potions do not help");
        });
        helper.runAfterDelay(200, () -> {
            helper.assertFalse(weak.isAlive(), "venom does not kill");
            helper.assertTrue(shrunk.getMaxHealth() == 20, "max health does not come back");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "small", timeoutTicks = 1200)
    public static void viperHides(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal viper = animal(helper, "gaboon_viper", MIDDLE);
        helper.succeedWhen(() -> helper.assertTrue(viper.state() == DeadlyAnimal.HIDDEN, "never hides"));
    }

    @GameTest(template = ARENA, batch = "spawning", timeoutTicks = 600)
    public static void spawnRules(GameTestHelper helper) {
        room(helper, false);
        ServerLevel level = helper.getLevel();
        double before = Config.SPAWN_CHANCE.get();
        List<? extends String> off = Config.DISABLED.get();
        EntityType<DeadlyAnimal> jaguar = DeadlyWildlife.TYPES.get("jaguar").get();
        // The test rooms are deep under the ground.
        BlockPos covered = helper.absolutePos(MIDDLE);
        BlockPos open = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, covered);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.canSeeSky(open), "no daylight")).thenExecute(() -> {
            try {
                Config.SPAWN_CHANCE.set(1.0);
                helper.assertTrue(DeadlyAnimal.canAppear(jaguar, level, MobSpawnType.NATURAL, open, level.random), "not under the sky");
                helper.assertFalse(DeadlyAnimal.canAppear(jaguar, level, MobSpawnType.NATURAL, covered, level.random), "appears under a roof");
                Config.DISABLED.set(List.of("jaguar"));
                helper.assertFalse(DeadlyAnimal.canAppear(jaguar, level, MobSpawnType.NATURAL, open, level.random), "appears although it is off");
                Config.DISABLED.set(off);
                Config.SPAWN_CHANCE.set(0.0);
                helper.assertFalse(DeadlyAnimal.canAppear(jaguar, level, MobSpawnType.NATURAL, open, level.random), "appears with chance 0");
            } finally {
                Config.SPAWN_CHANCE.set(before);
                Config.DISABLED.set(off);
            }
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "zz_peaceful")
    public static void goneInPeaceful(GameTestHelper helper) {
        room(helper, false);
        DeadlyAnimal animal = helper.spawn(DeadlyWildlife.TYPES.get("jaguar").get(), MIDDLE);
        helper.getLevel().getServer().setDifficulty(Difficulty.PEACEFUL, true);
        helper.runAfterDelay(5, () -> {
            helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
            helper.assertTrue(animal.isRemoved(), "still there in Peaceful");
            helper.succeed();
        });
    }
}
