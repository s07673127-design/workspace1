package com.netherweather.gametest;

import com.netherweather.NetherWeather;
import com.netherweather.config.CommonConfig;
import com.netherweather.network.WeatherPacket;
import com.netherweather.registry.ModSounds;
import com.netherweather.weather.NetherWeatherManager;
import com.netherweather.weather.WeatherStage;
import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.WeatherZones;
import com.netherweather.weather.ZoneWeather;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Run with {@code ./gradlew runGameTestServer}. */
@GameTestHolder(NetherWeather.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NetherWeatherGameTests {
    @GameTest(template = "empty")
    public static void everyNetherBiomeHasItsOwnWeather(GameTestHelper helper) {
        Map<ResourceKey<Biome>, WeatherZone> expected = Map.of(
                Biomes.NETHER_WASTES, WeatherZone.EMBER, Biomes.CRIMSON_FOREST, WeatherZone.CRIMSON,
                Biomes.WARPED_FOREST, WeatherZone.WARPED, Biomes.SOUL_SAND_VALLEY, WeatherZone.SOUL,
                Biomes.BASALT_DELTAS, WeatherZone.ASH);
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        expected.forEach((biome, zone) -> helper.assertTrue(
                WeatherZones.of(biomes.getHolderOrThrow(biome)) == zone, "wrong weather in " + biome.location()));
        helper.assertTrue(ModSounds.SOUNDS.getEntries().stream().allMatch(sound -> sound.isPresent()), "sounds");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyTheNetherHasWeather(GameTestHelper helper) {
        for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
            boolean accepted;
            try {
                NetherWeatherManager.get(level);
                accepted = true;
            } catch (IllegalArgumentException expected) {
                accepted = false;
            }
            helper.assertTrue(accepted == (level.dimension() == Level.NETHER), "wrong answer for " + level.dimension());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void packetSurvivesTheNetwork(GameTestHelper helper) {
        ZoneWeather[] zones = new ZoneWeather[WeatherZone.COUNT];
        Arrays.setAll(zones, i -> new ZoneWeather(WeatherStage.values()[i], 5_000_000_000L + i, 300 + i, i * 0.2F));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new WeatherPacket(-77L, zones).encode(buf);
        helper.assertTrue(buf.readableBytes() < 100, "packet has " + buf.readableBytes() + " bytes");
        WeatherPacket copy = WeatherPacket.decode(buf);
        helper.assertTrue(copy.seed() == -77L && Arrays.equals(copy.zones(), zones), "packet changed");
        helper.assertTrue(buf.readableBytes() == 0, "bytes left over");
        helper.succeed();
    }

    /** Lets one zone run through its real cycle on the server, with stages shortened to a few ticks. */
    @GameTest(template = "empty", batch = "cycle", timeoutTicks = 400)
    public static void cycleRunsByItselfAndChangesSmoothly(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        NetherWeatherManager manager = NetherWeatherManager.get(nether);
        manager.set(nether, WeatherZone.SOUL, WeatherStage.BUILDING, 100);
        Set<WeatherStage> seen = EnumSet.noneOf(WeatherStage.class);
        float[] last = {manager.weather(WeatherZone.SOUL).intensity(nether.getGameTime())};
        helper.onEachTick(() -> {
            ZoneWeather weather = manager.weather(WeatherZone.SOUL);
            float value = weather.intensity(nether.getGameTime());
            helper.assertTrue(Math.abs(value - last[0]) < 0.04F, "intensity jumped from " + last[0] + " to " + value);
            last[0] = value;
            seen.add(weather.stage());
            if (weather.stage() == WeatherStage.STORM && weather.duration() > 100) {
                helper.assertTrue(value > 0.95F, "the storm did not reach full strength: " + value);
                manager.set(nether, WeatherZone.SOUL, WeatherStage.STORM, 60);
            } else if (weather.stage() == WeatherStage.WEAKENING && weather.duration() > 100) {
                manager.set(nether, WeatherZone.SOUL, WeatherStage.WEAKENING, 60);
            }
        });
        helper.succeedWhen(() -> {
            WeatherStage stage = manager.weather(WeatherZone.SOUL).stage();
            helper.assertTrue(seen.containsAll(EnumSet.of(WeatherStage.BUILDING, WeatherStage.STORM,
                    WeatherStage.WEAKENING)), "stages so far: " + seen);
            helper.assertTrue(stage == WeatherStage.CLEAR || stage == WeatherStage.LIGHT, "ended in " + stage);
        });
    }

    @GameTest(template = "empty", batch = "save")
    public static void weatherIsSavedAndZonesAreIndependent(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        NetherWeatherManager manager = NetherWeatherManager.get(nether);
        ZoneWeather crimson = manager.weather(WeatherZone.CRIMSON);
        manager.set(nether, WeatherZone.ASH, WeatherStage.STORM, 1234);
        helper.assertTrue(manager.weather(WeatherZone.CRIMSON).equals(crimson), "another zone changed too");
        helper.assertTrue(manager.isDirty(), "not marked for saving");
        CompoundTag saved = manager.save(new CompoundTag());
        SavedData reloaded = NetherWeatherManager.load(saved);
        helper.assertTrue(reloaded.save(new CompoundTag()).equals(saved), "data changed on reload");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "commands")
    public static void commandsControlTheWeather(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        var server = nether.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "netherweather set all storm 90");
        for (WeatherZone zone : WeatherZone.values()) {
            ZoneWeather weather = NetherWeatherManager.get(nether).weather(zone);
            helper.assertTrue(weather.stage() == WeatherStage.STORM && weather.duration() == 1800, zone.id());
            helper.assertTrue(CommonConfig.settings(zone).enabled().get(), zone.id() + " is off by default");
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "netherweather set ember clear");
        helper.assertTrue(NetherWeatherManager.get(nether).weather(WeatherZone.EMBER).stage() == WeatherStage.CLEAR,
                "ember is not clear");
        helper.succeed();
    }

    private static ServerLevel nether(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "no Nether");
        return nether;
    }
}
