package com.enderguardian.entity.brain;

import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.minigame.MiniGames;
import com.enderguardian.voice.Emotion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Comes to somebody she has not met and asks her question, and stays with everybody who talks to her. */
final class Converse implements Behaviour {
    private static final double DISTANCE = 8.6;
    private static final int ASK_AGAIN = 60;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer partner;
    @Nullable
    private Vec3 spot;

    Converse(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    private static boolean isStranger(ServerPlayer player) {
        PlayerRecord record = GuardianData.of(player);
        return !record.hasFlag(PlayerRecord.MET) && isInTheOpen(player)
                && player.onGround() && record.isReady("question", player.level().getGameTime());
    }

    /** The End has no sky light, so the height of the terrain has to answer this. */
    private static boolean isInTheOpen(ServerPlayer player) {
        return player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX(), player.getBlockZ()) <= player.getY() + 1.0;
    }

    @Override
    public boolean wantsToRun() {
        ServerPlayer talking = DialogueService.partnerOf(dragon);
        if (talking != null) {
            if (partner != talking) {
                partner = talking;
                spot = null;
            }
            return true;
        }
        if (partner != null && (!partner.isAlive() || partner.isRemoved() || partner.level() != dragon.level() || !isStranger(partner))) {
            partner = null;
        }
        if (partner == null && dragon.tickCount % 10 == 0) {
            partner = dragon.brain().nearby(110.0).stream().filter(Converse::isStranger).findFirst().orElse(null);
            spot = null;
        }
        return partner != null;
    }

    @Override
    public void tick() {
        ServerPlayer player = partner;
        if (player == null) {
            return;
        }
        boolean talking = DialogueService.isTalking(player);
        dragon.lookAt(player);
        double distance = dragon.position().subtract(player.position()).horizontalDistance();
        boolean near = distance > 5.0 && distance < 14.0 && Math.abs(dragon.getY() - player.getY()) < 6.0;
        if (spot == null || !talking && spot.distanceTo(player.position()) > 14.0 || talking && distance > 16.0) {
            // During the first meeting she lands where the player looks, otherwise she stays where she is.
            spot = talking && near ? dragon.position()
                    : Spots.beside(dragon, player, talking ? Spots.from(player, dragon) : player.getLookAngle(), DISTANCE);
        }
        boolean arrived = dragon.landAt(spot, 1.0);
        if (dragon.isGrounded() && MiniGames.isPlaying(player) && dragon.action() == DragonAction.NONE) {
            dragon.act(DragonAction.SIT, 100000);
        }
        if (!talking) {
            dragon.feel(Emotion.CURIOUS, 40);
            if (arrived && near) {
                GuardianData.of(player).startCooldown("question", player.level().getGameTime(), ASK_AGAIN);
                DialogueService.open(player, dragon);
            }
        }
    }

    @Override
    public void stop() {
        partner = null;
        spot = null;
    }
}
