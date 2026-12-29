package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.server.level.ServerPlayer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Her mood. It lasts for minutes, shows on her face whenever she feels nothing stronger, and changes what she says. Games, hugs and
 * blows change it at once; otherwise it follows from how tired she is and how long nobody has played with her.
 */
public final class Feelings {
    private static final int LONG_AGO = 6000;

    private final GuardianDragon dragon;
    private int left = 400;
    private int sincePlay;

    public Feelings(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    public void set(Emotion mood, int ticks) {
        dragon.setMood(mood);
        left = ticks;
    }

    /** Somebody has played with her. */
    public void played() {
        sincePlay = 0;
        set(dragon.getRandom().nextInt(3) == 0 ? Emotion.EXCITED : Emotion.HAPPY, 3000);
    }

    /** She does not want to play, and nobody should ask why. */
    public boolean isGrumpy() {
        Emotion mood = dragon.mood();
        return mood == Emotion.ANGRY || mood == Emotion.ANNOYED || mood == Emotion.TIRED;
    }

    public boolean isCheerful() {
        return dragon.mood() == Emotion.HAPPY || dragon.mood() == Emotion.EXCITED;
    }

    /** Topic of what she says about her mood, or an empty text. */
    public String topic() {
        return switch (dragon.mood()) {
            case HAPPY -> "mood_happy";
            case BORED -> "mood_bored";
            case CURIOUS -> "mood_curious";
            case ANNOYED, ANGRY -> "mood_annoyed";
            case TIRED -> "mood_tired";
            case EXCITED -> "mood_excited";
            default -> "";
        };
    }

    public void tick() {
        sincePlay++;
        if (--left > 0) {
            return;
        }
        List<ServerPlayer> near = dragon.brain().nearby(40.0);
        ServerPlayer friend = near.isEmpty() ? null : near.get(0);
        change(friend);
        if (friend != null && GuardianData.of(friend).level().atLeast(TrustLevel.ACQUAINTANCE) && !dragon.brain().isSleeping()
                && !DialogueService.isTalking(friend) && !topic().isEmpty()) {
            Voice.remark(friend, topic(), 120);
        }
    }

    private void change(ServerPlayer friend) {
        PlayerRecord record = friend == null ? null : GuardianData.of(friend);
        int flight = ServerConfig.RIDE_MINUTES.get() * 1200;
        boolean worn = record != null && flight > 0 && record.flown() > flight / 2;
        Map<Emotion, Integer> weights = new EnumMap<>(Emotion.class);
        weights.put(Emotion.NEUTRAL, 2);
        weights.put(Emotion.HAPPY, sincePlay < LONG_AGO ? 4 : 2);
        weights.put(Emotion.CURIOUS, 3);
        weights.put(Emotion.EXCITED, sincePlay < LONG_AGO ? 2 : 1);
        weights.put(Emotion.BORED, sincePlay < LONG_AGO ? 1 : 5);
        weights.put(Emotion.TIRED, worn ? 8 : 1);
        weights.put(Emotion.ANNOYED, record != null && record.hasFlag(PlayerRecord.GRUDGE) ? 4 : 0);
        // Never the same mood twice.
        weights.remove(dragon.mood());
        int choice = dragon.getRandom().nextInt(weights.values().stream().mapToInt(Integer::intValue).sum());
        for (Map.Entry<Emotion, Integer> entry : weights.entrySet()) {
            choice -= entry.getValue();
            if (choice < 0) {
                set(entry.getKey(), 2400 + dragon.getRandom().nextInt(3600));
                return;
            }
        }
    }
}
