package com.enderguardian.entity.brain;

import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** She cannot stand still while a jukebox plays the Ender Song. */
final class Dance implements Behaviour {
    /** Length of a beat of the song. */
    private static final int BEAT = 10;
    private static final double HEARING = 40.0;
    private static final int CHUNKS = 2;

    private final GuardianDragon dragon;
    @Nullable
    private JukeboxBlockEntity jukebox;
    @Nullable
    private ServerPlayer friend;
    @Nullable
    private Vec3 stage;

    Dance(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    private static boolean plays(JukeboxBlockEntity box) {
        return !box.isRemoved() && box.isRecordPlaying() && box.getFirstItem().is(ModRegistry.ENDER_SONG.get());
    }

    @Override
    public boolean wantsToRun() {
        if (jukebox != null && (!plays(jukebox) || friend == null || !friend.isAlive() || friend.isRemoved() || friend.level() != dragon.level()
                || friend.distanceToSqr(Vec3.atCenterOf(jukebox.getBlockPos())) > HEARING * HEARING)) {
            jukebox = null;
        }
        if (jukebox == null && dragon.tickCount % 20 == 5) {
            for (ServerPlayer player : dragon.brain().nearby(96.0)) {
                jukebox = find(player);
                if (jukebox != null) {
                    friend = player;
                    break;
                }
            }
        }
        return jukebox != null;
    }

    @Nullable
    private static JukeboxBlockEntity find(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int x = SectionPos.blockToSectionCoord(player.getBlockX());
        int z = SectionPos.blockToSectionCoord(player.getBlockZ());
        for (int i = -CHUNKS; i <= CHUNKS; i++) {
            for (int j = -CHUNKS; j <= CHUNKS; j++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x + i, z + j);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity block : chunk.getBlockEntities().values()) {
                    if (block instanceof JukeboxBlockEntity box && plays(box)) {
                        return box;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public void start() {
        stage = null;
        if (friend != null) {
            Voice.remark(friend, "dance", 20);
        }
    }

    @Override
    public void tick() {
        ServerPlayer watching = friend;
        JukeboxBlockEntity box = jukebox;
        if (watching == null || box == null) {
            return;
        }
        dragon.lookAt(watching);
        if (stage == null) {
            stage = Spots.beside(dragon, watching, Spots.from(watching, dragon), 11.0);
        }
        dragon.landAt(stage, 1.0);
        if (!dragon.isGrounded()) {
            return;
        }
        // Always starts on a beat; clients count from there.
        if (dragon.action() != DragonAction.DANCE && (box.tickCount - box.recordStartedTick) % BEAT == 0) {
            dragon.act(DragonAction.DANCE, 4000);
        }
        if (dragon.action() == DragonAction.DANCE && dragon.tickCount % BEAT == 0) {
            dragon.feel(Emotion.HAPPY, 30);
            watching.serverLevel().sendParticles(ParticleTypes.NOTE, dragon.getX(), dragon.getY() + 7.5, dragon.getZ(), 2, 2.0, 0.8, 2.0, 1.0);
        }
    }

    @Override
    public void stop() {
        if (dragon.action() == DragonAction.DANCE) {
            dragon.act(DragonAction.NONE, 0);
            if (friend != null && friend.isAlive()) {
                Voice.remark(friend, "dance_done", 20);
            }
        }
        jukebox = null;
        friend = null;
    }
}
