package com.mcatogether;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Playing together with the instruments of Immersive Melodies. That mod keeps the song and its start in the data of the
 * instrument, so two instruments with the same data play the same song at the same time.
 */
final class Music {
    private static final String MOD = "immersive_melodies";
    private static final List<String> INSTRUMENTS = List.of("lute", "flute", "bagpipe", "didgeridoo", "piano", "triangle", "trumpet", "tiny_drum", "vielle");

    private Music() {
    }

    static boolean there() {
        return ModList.get().isLoaded(MOD);
    }

    static boolean isInstrument(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.getNamespace().equals(MOD) && !stack.isEmpty();
    }

    private static boolean plays(ItemStack stack) {
        return isInstrument(stack) && stack.getTag() != null && stack.getTag().getBoolean("playing");
    }

    static void begin(Scene scene) {
        ItemStack theirs = ItemStack.EMPTY;
        int start = scene.npc.getRandom().nextInt(INSTRUMENTS.size());
        for (int i = 0; i < INSTRUMENTS.size() && theirs.isEmpty(); i++) {
            ItemStack next = Scene.item(MOD + ":" + INSTRUMENTS.get((start + i) % INSTRUMENTS.size()));
            // Something else than the player has sounds better.
            if (!next.is(Items.AIR) && !next.is(scene.player.getMainHandItem().getItem())) {
                theirs = next;
            }
        }
        scene.hold(theirs);
        follow(scene);
    }

    /** Both play the song of the player, or the one that the NPC thinks of if the player has chosen none. */
    private static void follow(Scene scene) {
        ItemStack mine = scene.player.getMainHandItem();
        ItemStack theirs = scene.npc.getMainHandItem();
        if (!isInstrument(mine) || !isInstrument(theirs)) {
            return;
        }
        if (!plays(mine) && !scene.playing) {
            CompoundTag tag = mine.getOrCreateTag();
            if (tag.getString("melody").isEmpty()) {
                if (!plays(theirs)) {
                    return;
                }
                tag.putString("melody", theirs.getTag().getString("melody"));
                tag.putLong("start_time", theirs.getTag().getLong("start_time"));
            } else {
                tag.putLong("start_time", scene.npc.level().getGameTime());
            }
            tag.remove("paused_time");
            tag.putBoolean("playing", true);
        }
        if (plays(mine)) {
            scene.playing = true;
            CompoundTag song = mine.getTag();
            CompoundTag tag = theirs.getOrCreateTag();
            if (!plays(theirs) || tag.getLong("start_time") != song.getLong("start_time") || !tag.getString("melody").equals(song.getString("melody"))) {
                tag.putString("melody", song.getString("melody"));
                tag.putLong("start_time", song.getLong("start_time"));
                tag.putBoolean("playing", true);
            }
        }
    }

    static boolean goesOn(Scene scene) {
        if (!isInstrument(scene.player.getMainHandItem())) {
            return false;
        }
        follow(scene);
        // The player has put the song to an end.
        if (scene.playing && !plays(scene.player.getMainHandItem())) {
            return false;
        }
        if (scene.age % 30 == 0 && plays(scene.npc.getMainHandItem())) {
            Mca.level(scene.npc).sendParticles(ParticleTypes.NOTE, scene.npc.getX(), scene.npc.getY() + 2.2, scene.npc.getZ(), 1, 0.3, 0.1, 0.3, 1);
        }
        return true;
    }
}
