package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** About half of the animals that were bred carry their young for two days. */
public final class Expecting {
    public static final String DATA = "WildcrownExpecting";

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(WildcrownTweaks.MOD_ID, "expecting"),
            () -> VERSION, NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));
    /** On the client: how far each mother is, 0 to 100. */
    private static final Map<Integer, Integer> SEEN = new ConcurrentHashMap<>();

    /** @param progress 0 to 100, -1 when the young is there */
    public record Message(int mother, int progress) {
        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(mother).writeByte(progress);
        }

        private static Message read(FriendlyByteBuf buffer) {
            return new Message(buffer.readVarInt(), buffer.readByte());
        }
    }

    private Expecting() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, Message.class, Message::write, Message::read, (message, context) -> {
            context.get().enqueueWork(() -> {
                if (message.progress < 0) {
                    SEEN.remove(message.mother);
                } else {
                    SEEN.put(message.mother, message.progress);
                }
            });
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        MinecraftForge.EVENT_BUS.register(Expecting.class);
    }

    /** On the client: -1 for animals that are not expecting. */
    public static int seen(Entity animal) {
        return SEEN.getOrDefault(animal.getId(), -1);
    }

    /** Ids are given anew in every world and for every animal that comes back. */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) {
            SEEN.remove(event.getEntity().getId());
        }
    }

    /** The young that would be there now is kept as it is, so colours and kinds stay right. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreed(BabyEntitySpawnEvent event) {
        AgeableMob child = event.getChild();
        if (child == null || !(event.getParentA() instanceof Animal one) || !(event.getParentB() instanceof Animal other) || one.level().isClientSide
                || one.getRandom().nextDouble() >= Config.ANIMALS_EXPECT.get()) {
            return;
        }
        Animal mother = one.getRandom().nextBoolean() ? one : other;
        if (mother.getPersistentData().contains(DATA)) {
            return;
        }
        child.setBaby(true);
        child.setPersistenceRequired();
        CompoundTag young = new CompoundTag();
        if (!child.saveAsPassenger(young)) {
            return;
        }
        if (child instanceof Fox) {
            trust(young, one, other);
        }
        ServerLevel level = (ServerLevel) mother.level();
        long time = Config.ANIMALS_EXPECT_DAYS.get() * 24000L;
        CompoundTag data = new CompoundTag();
        data.put("Young", young);
        data.putLong("Until", level.getDayTime() + time);
        data.putLong("UntilTicks", level.getGameTime() + time);
        mother.getPersistentData().put(DATA, data);
        // Otherwise mods that let wild animals come and go take the mother away.
        mother.setPersistenceRequired();
        // Experience, statistics and the advancement come now as ever.
        one.finalizeSpawnChildFromBreeding(level, other, child);
        event.setCanceled(true);
        tell(mother, 0);
        Player player = event.getCausedByPlayer();
        if (player != null) {
            int days = Config.ANIMALS_EXPECT_DAYS.get();
            player.displayClientMessage(Component.translatable("message.wildcrowntweaks.expecting" + (days == 1 ? ".one" : ""), mother.getDisplayName(), days), true);
        }
    }

    /** A young fox trusts those who fed its parents. */
    private static void trust(CompoundTag young, Animal one, Animal other) {
        ListTag trusted = new ListTag();
        Stream.of(one, other).map(Animal::getLoveCause).filter(Objects::nonNull).map(Entity::getUUID).distinct().forEach(id -> trusted.add(NbtUtils.createUUID(id)));
        if (!trusted.isEmpty()) {
            young.put("Trusted", trusted);
        }
    }

    /** 0 to 100. */
    private static int progress(ServerLevel level, CompoundTag data) {
        double time = Math.max(1, Config.ANIMALS_EXPECT_DAYS.get() * 24000.0);
        return Mth.clamp((int) (100 - 100 * left(level, data) / time), 0, 100);
    }

    /** Sleeping makes it shorter. If the clock was set back or stands still, the ticks of the game count. */
    private static long left(ServerLevel level, CompoundTag data) {
        return Math.min(data.getLong("Until") - level.getDayTime(), data.getLong("UntilTicks") - level.getGameTime());
    }

    private static void tell(Animal mother, int progress) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> mother), new Message(mother.getId(), progress));
    }

    @SubscribeEvent
    public static void onSeen(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Animal mother && event.getEntity() instanceof ServerPlayer player && mother.getPersistentData().contains(DATA)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Message(mother.getId(), progress(player.serverLevel(), mother.getPersistentData().getCompound(DATA))));
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().tickCount % 60 != 0 || !(event.getEntity() instanceof Animal mother) || !(mother.level() instanceof ServerLevel level)
                || !mother.getPersistentData().contains(DATA)) {
            return;
        }
        CompoundTag data = mother.getPersistentData().getCompound(DATA);
        if (!data.contains("UntilTicks")) {
            // From before this was counted.
            data.putLong("UntilTicks", level.getGameTime() + Config.ANIMALS_EXPECT_DAYS.get() * 24000L);
        }
        if (left(level, data) > 0) {
            int step = progress(level, data) / 10 * 10;
            if (step != data.getInt("Shown")) {
                data.putInt("Shown", step);
                tell(mother, step);
            }
            // No second young meanwhile.
            mother.setAge(Math.max(mother.getAge(), 200));
            mother.resetLove();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mother.getX(), mother.getY(0.6), mother.getZ(), 1, 0.3, 0.1, 0.3, 0);
            return;
        }
        mother.getPersistentData().remove(DATA);
        tell(mother, -1);
        EntityType.create(data.getCompound("Young"), level).ifPresent(young -> {
            young.moveTo(mother.getX(), mother.getY(), mother.getZ(), mother.getYRot(), 0);
            if (young instanceof AgeableMob child) {
                child.setBaby(true);
            }
            level.addFreshEntityWithPassengers(young);
            level.sendParticles(ParticleTypes.HEART, mother.getX(), mother.getY(1), mother.getZ(), 6, 0.4, 0.3, 0.4, 0);
        });
    }
}
