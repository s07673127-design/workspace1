package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.Food;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Tasting;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Voice;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** She eats from the hand of a player, and reacts to every kind of food in another way. Now and then she asks for it. */
public final class Feeding implements Behaviour {
    /** From here her mouth reaches an outstretched hand. */
    private static final double DISTANCE = 8.2;
    private static final int APPROACH_LIMIT = 240;
    private static final int HUNGRY = 1800;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer friend;
    @Nullable
    private Vec3 spot;
    @Nullable
    private Food food;
    private ItemStack eaten = ItemStack.EMPTY;
    /** More was offered while she was still busy with the last bite. */
    private boolean another;
    private int waited;
    private int time;
    private int hungry;
    private int pause = 2400;

    Feeding(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** @return false if the player holds nothing she could eat, or if it is not the time for it */
    public boolean offer(ServerPlayer player) {
        if (!Food.isFood(player.getMainHandItem()) || player.isPassenger() || dragon.isVehicle() || dragon.brain().isSleeping()
                || GuardianData.get(player.server).mode() != WorldMode.PEACE || !GuardianData.of(player).hasFlag(PlayerRecord.MET)) {
            return false;
        }
        if (friend == null) {
            friend = player;
            spot = null;
            food = null;
            waited = time = 0;
        } else if (friend == player && food != null) {
            another = true;
        }
        return true;
    }

    /** For tests: the next request comes at once. */
    public void getHungry() {
        pause = 1;
    }

    private void ask() {
        int seconds = ServerConfig.FEED_PAUSE.get();
        if (hungry > 0) {
            hungry--;
        }
        if (seconds == 0 || --pause > 0) {
            return;
        }
        pause = 200;
        if (dragon.brain().isSleeping() || dragon.isVehicle()) {
            return;
        }
        for (ServerPlayer player : dragon.brain().nearby(28.0)) {
            PlayerRecord record = GuardianData.of(player);
            if (GuardianData.get(player.server).mode() == WorldMode.PEACE && record.level().atLeast(TrustLevel.ACQUAINTANCE)
                    && !DialogueService.isTalking(player) && !player.isPassenger() && !Voice.isSpeakingTo(player)) {
                hungry = HUNGRY;
                pause = seconds * 15 + dragon.getRandom().nextInt(seconds * 10 + 1);
                Voice.say(player, "ask_food");
                player.displayClientMessage(Component.translatable("message.enderguardian.feed"), true);
                if (!record.hasFlag(PlayerRecord.STAY)) {
                    dragon.brain().comeTo(player);
                }
                return;
            }
        }
    }

    @Override
    public boolean wantsToRun() {
        ask();
        ServerPlayer player = friend;
        if (player != null && (!player.isAlive() || player.isRemoved() || player.level() != dragon.level() || player.isPassenger()
                || player.distanceTo(dragon) > 40.0F || waited > APPROACH_LIMIT
                || GuardianData.get(player.server).mode() != WorldMode.PEACE)) {
            friend = null;
        }
        return friend != null;
    }

    @Override
    public void tick() {
        ServerPlayer player = friend;
        if (player == null) {
            return;
        }
        dragon.lookAtFor(player, 5);
        if (food != null) {
            react(player, food);
            return;
        }
        if (!Food.isFood(player.getMainHandItem())) {
            // The food is gone, or it was only a joke.
            finish();
            return;
        }
        if (spot == null || time == 0 && spot.distanceTo(player.position()) > DISTANCE + 1.0) {
            spot = Spots.beside(dragon, player, Spots.from(player, dragon), DISTANCE);
        }
        boolean standing = dragon.landAt(spot, 0.9);
        double distance = dragon.position().subtract(player.position()).horizontalDistance();
        if (time == 0) {
            waited++;
            if (!standing || !dragon.isGrounded() || distance > 11.5) {
                return;
            }
            if (Math.abs(distance - DISTANCE) > 0.4 && waited < APPROACH_LIMIT / 2) {
                step(player, distance);
                return;
            }
            dragon.act(DragonAction.FEED, Tasting.OFFER + 10);
        } else if (distance > 12.5) {
            dragon.act(DragonAction.NONE, 0);
            time = 0;
            spot = null;
            return;
        }
        if (++time == Tasting.BITE) {
            bite(player);
        }
    }

    /** The last small steps to the right distance. */
    private void step(ServerPlayer player, double distance) {
        Vec3 away = Spots.from(player, dragon).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        Vec3 next = dragon.position().add(away.scale(Math.max(-0.14, Math.min(0.14, DISTANCE - distance))));
        if (Math.abs(dragon.standingHeight(next.x, next.z) - dragon.getY()) < 2.5) {
            dragon.setPos(next);
        } else {
            waited = Math.max(waited, APPROACH_LIMIT / 2);
        }
    }

    private void bite(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        eaten = held.copyWithCount(1);
        food = Food.of(eaten);
        if (!player.getAbilities().instabuild) {
            ItemStack leftover = Food.leftover(eaten);
            held.shrink(1);
            if (!leftover.isEmpty()) {
                if (held.isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, leftover);
                } else if (!player.getInventory().add(leftover)) {
                    player.drop(leftover, false);
                }
            }
        }
        player.swing(InteractionHand.MAIN_HAND, true);
        crumbs(10);
        sound(SoundEvents.GENERIC_EAT, 0.6F);
        PlayerRecord record = GuardianData.of(player);
        if (food != Food.BAD && hungry > 0) {
            hungry = 0;
            Trust.change(player, food.trust + 1);
        } else if (food.trust > 0 && record.tryCooldown("feed", player.level().getGameTime(), 300)) {
            Trust.change(player, food.trust);
        }
        GuardianData.changed(player);
        // The next thing after closing her mouth.
        time = Tasting.BITE - Tasting.OFFER;
    }

    private void react(ServerPlayer player, Food kind) {
        time++;
        int length = Tasting.length(kind.reaction);
        if (time == 0) {
            dragon.act(kind.reaction, length);
            dragon.feelings().set(kind.mood, 2400);
            dragon.feel(kind.mood, length);
        }
        if (time == 12) {
            Voice.say(player, kind.topic());
        }
        ServerLevel level = player.serverLevel();
        Vec3 mouth = dragon.face();
        switch (kind) {
            case CHORUS -> {
                if (time > 0 && time % 12 == 0) {
                    chew(SoundEvents.GENERIC_EAT, 0.6F);
                    sparkle(level, ParticleTypes.HEART, mouth.add(0.0, 1.4, 0.0), 1);
                }
                if (time == 50) {
                    sound(SoundEvents.CHORUS_FRUIT_TELEPORT, 0.7F);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, dragon.getX(), dragon.getY() + 3.0, dragon.getZ(), 90, 2.2, 1.8, 2.2, 0.08);
                }
            }
            case GOLDEN -> {
                if (time > 0 && time % 10 == 0) {
                    chew(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F);
                    sparkle(level, ParticleTypes.END_ROD, mouth, 6);
                }
                if (time == 40) {
                    sound(SoundEvents.PLAYER_LEVELUP, 0.7F);
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, dragon.getX(), dragon.getY() + 4.0, dragon.getZ(), 60, 1.6, 1.6, 1.6, 0.25);
                }
            }
            case MEAT, FISH -> {
                if (time == 4 || time == 12) {
                    chew(kind == Food.MEAT ? SoundEvents.WOLF_SHAKE : SoundEvents.COD_FLOP, 0.6F);
                    sound(SoundEvents.GENERIC_EAT, 0.45F);
                }
                if (time == 24) {
                    sound(SoundEvents.GENERIC_DRINK, 0.45F);
                }
                if (kind == Food.MEAT && time == 46) {
                    sound(SoundEvents.PLAYER_BURP, 0.35F);
                }
                if (kind == Food.FISH && time < 20 && time % 4 == 0) {
                    sparkle(level, ParticleTypes.SPLASH, mouth, 10);
                }
            }
            case SWEET, SOUP -> {
                if (time > 0 && time % 16 == 0) {
                    sound(kind == Food.SOUP ? SoundEvents.GENERIC_DRINK : SoundEvents.HONEY_DRINK, 0.7F);
                    sparkle(level, kind == Food.SOUP ? ParticleTypes.CLOUD : ParticleTypes.HAPPY_VILLAGER, mouth, kind == Food.SOUP ? 2 : 5);
                }
            }
            case PLAIN -> {
                if (time > 0 && time % 14 == 0) {
                    chew(SoundEvents.GENERIC_EAT, 0.45F);
                }
            }
            case BAD -> {
                if (time == 8) {
                    sound(SoundEvents.LLAMA_SPIT, 0.6F);
                    crumbs(26);
                    sparkle(level, ParticleTypes.SNEEZE, mouth, 14);
                }
                if (time == 20 || time == 34) {
                    sparkle(level, ParticleTypes.ANGRY_VILLAGER, mouth.add(0.0, 1.4, 0.0), 1);
                }
            }
        }
        if (time > length) {
            finish();
            if (another) {
                another = false;
                offer(player);
            }
        }
    }

    private void chew(SoundEvent sound, float pitch) {
        sound(sound, pitch);
        crumbs(5);
    }

    private void sound(SoundEvent sound, float pitch) {
        dragon.level().playSound(null, dragon.blockPosition(), sound, dragon.getSoundSource(), 1.3F, pitch);
    }

    private void crumbs(int count) {
        Vec3 mouth = dragon.face();
        ((ServerLevel) dragon.level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eaten), mouth.x, mouth.y - 0.3, mouth.z, count, 0.25, 0.15, 0.25, 0.06);
    }

    private static void sparkle(ServerLevel level, ParticleOptions particle, Vec3 at, int count) {
        level.sendParticles(particle, at.x, at.y, at.z, count, 0.4, 0.3, 0.4, 0.03);
    }

    private void finish() {
        friend = null;
        if (dragon.action().isTasting()) {
            dragon.act(DragonAction.NONE, 0);
        }
    }

    @Override
    public void stop() {
        another = false;
        finish();
    }
}
