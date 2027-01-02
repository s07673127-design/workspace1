package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.resources.ClothingList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The partner tries an outfit on over what they wear. They keep it, or take it off again and give it back. */
public final class Outfits {
    private static final Set<String> KINDS = Set.of("archer", "armorer", "baker", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher",
            "guard", "leatherworker", "librarian", "mason", "miner", "shepherd", "toolsmith", "weaponsmith");
    static final String WISH = "McaTogetherWish";
    public static final int LIKED = 1;

    private Outfits() {
    }

    /** From ".../normal/female/farmer/0.png". */
    private static String part(String clothes, int fromEnd) {
        String[] parts = clothes.split("/");
        return parts.length > fromEnd ? parts[parts.length - 1 - fromEnd] : "";
    }

    static String kind(String clothes) {
        return part(clothes, 1);
    }

    static boolean isFor(String clothes, boolean woman) {
        String who = part(clothes, 2);
        return who.equals("neutral") || who.equals(woman ? "female" : "male");
    }

    static List<String> some(RandomSource random, boolean woman, int count) {
        List<String> all = new ArrayList<>(ClothingList.getInstance().clothing.keySet().stream()
                .filter(each -> each.contains("/normal/") && KINDS.contains(kind(each)) && part(each, 2).equals(woman ? "female" : "male")).sorted().toList());
        List<String> some = new ArrayList<>();
        while (some.size() < count && !all.isEmpty()) {
            some.add(all.remove(random.nextInt(all.size())));
        }
        return some;
    }

    /** Everybody has their own taste, and it stays the same. What they wished for they always like. */
    public static boolean likes(VillagerEntityMCA npc, String clothes) {
        return npc.getPersistentData().getString(WISH).equals(clothes)
                || Math.floorMod((npc.getUUID().toString() + clothes).hashCode(), 100) < Config.LIKES.get();
    }

    /** @return true if this was about clothes, whatever became of it */
    static boolean give(ServerPlayer player, VillagerEntityMCA npc, ItemStack stack) {
        if (!(stack.getItem() instanceof OutfitItem) || !Mca.isPartner(npc, player)) {
            return false;
        }
        String clothes = OutfitItem.clothes(stack);
        npc.stopRiding(); // they get up from where they sit
        if (Scenes.of(npc) != null || Scenes.of(player) != null || !Mca.isFree(npc) || Family.carries(npc)) {
            Mca.say(npc, player, "outfit.later");
            return true;
        }
        if (clothes.isEmpty() || !isFor(clothes, npc.getGenetics().getGender() == Gender.FEMALE)) {
            Mca.say(npc, player, "outfit.size");
            return true;
        }
        if (clothes.equals(npc.getClothes())) {
            Mca.say(npc, player, "outfit.same");
            return true;
        }
        Scene scene = Scenes.place(player, npc, Act.TRY_ON, likes(npc, clothes) ? LIKED : 0);
        if (scene != null) {
            scene.outfit = stack.split(1);
            Scenes.start(scene);
            Net.around(npc, new Net.Dress(npc.getId(), clothes));
            Mca.say(npc, player, "outfit.try");
        }
        return true;
    }

    static void tick(Scene scene, ServerLevel level) {
        VillagerEntityMCA npc = scene.npc;
        boolean liked = scene.detail == LIKED;
        switch (scene.age) {
            case 24 -> scene.hold(ItemStack.EMPTY);
            case 36, 158 -> {
                if (scene.age == 36 || !liked) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 0.8F, 0.9F);
                }
            }
            case 130 -> Mca.say(npc, scene.player, (liked ? "outfit.like." : "outfit.dislike.") + (1 + npc.getRandom().nextInt(3)));
            case 138 -> {
                if (liked) {
                    npc.setClothes(OutfitItem.clothes(scene.outfit));
                    npc.setClothingLocked(true);
                    npc.getPersistentData().remove(WISH);
                    scene.outfit = ItemStack.EMPTY;
                    Mca.reward(npc, scene.player, 5);
                    level.sendParticles(ParticleTypes.HEART, npc.getX(), npc.getY() + 1.9, npc.getZ(), 5, 0.4, 0.2, 0.4, 0);
                }
            }
            case 198 -> {
                if (!liked) {
                    scene.hold(scene.outfit.copy());
                }
            }
            case 232 -> {
                if (!liked) {
                    back(scene);
                }
            }
            default -> {
            }
        }
    }

    /** Nothing gets lost, even if they are interrupted. */
    static void back(Scene scene) {
        if (!scene.outfit.isEmpty()) {
            ItemStack outfit = scene.outfit;
            scene.outfit = ItemStack.EMPTY;
            scene.hold(ItemStack.EMPTY);
            if (scene.player.hasDisconnected()) {
                scene.npc.spawnAtLocation(outfit);
            } else {
                Mca.give(scene.player, outfit);
            }
        }
    }
}
