package com.civilizations.citizen;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.config.CommonConfig;
import com.civilizations.network.CivNetwork;
import com.civilizations.registry.ModRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** Gives every Piglin and Enderman an identity when it first enters the world. No entity is replaced or added. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class CitizenEvents {
    private static final UUID STRENGTH = UUID.fromString("4b1f0c3e-6d0a-4c53-9d53-6a1fd2c70a01");
    private static final UUID TIED = UUID.fromString("4b1f0c3e-6d0a-4c53-9d53-6a1fd2c70a02");

    private CitizenEvents() {
    }

    @SubscribeEvent
    public static void onAttach(AttachCapabilitiesEvent<Entity> event) {
        Civilization civilization = event.getObject() instanceof Mob ? CivilizationsApi.civilizationOf(event.getObject()) : null;
        if (civilization != null) {
            event.addCapability(Civilizations.id("citizen"), new CitizenProvider(civilization));
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        Citizen citizen = Citizen.get(mob);
        if (citizen != null && citizen.profession() == null && citizen.civilization().enabled().getAsBoolean()) {
            RandomSource random = mob.getRandom();
            Gender gender = random.nextFloat() < CommonConfig.FEMALE_SHARE.get() ? Gender.FEMALE : Gender.MALE;
            boolean captive = false;
            Profession profession = special(mob, random);
            if (profession == null) {
                profession = pick(citizen.civilization(), gender, random);
                captive = citizen.civilization() == BuiltinContent.PIGLIN && !mob.isBaby()
                        && random.nextFloat() < CommonConfig.CAPTIVE_CHANCE.get();
            }
            if (profession != null) {
                assign(mob, profession, gender, captive);
            }
        }
    }

    private static Profession special(Mob mob, RandomSource random) {
        if (mob.getType() == ModRegistry.ENDERMAN_ELDER.get()) {
            return BuiltinContent.ENDER_ELDER;
        }
        if (BuiltinContent.PIGLIN.members().test(mob) && !mob.isBaby()) {
            float roll = random.nextFloat();
            double elder = CommonConfig.PIGLIN_ELDER_CHANCE.get();
            if (roll < elder && CommonConfig.isEnabled(BuiltinContent.PIGLIN_ELDER)) {
                return BuiltinContent.PIGLIN_ELDER;
            }
            if (roll >= elder && roll < elder + CommonConfig.WARRIOR_CHANCE.get()
                    && CommonConfig.isEnabled(BuiltinContent.WARRIOR)) {
                return BuiltinContent.WARRIOR;
            }
        }
        return null;
    }

    private static Profession pick(Civilization civilization, Gender gender, RandomSource random) {
        List<Profession> professions = CivilizationsApi.professions(civilization).stream()
                .filter(CommonConfig::isEnabled).toList();
        int total = professions.stream().mapToInt(profession -> weight(profession, gender)).sum();
        int roll = total <= 0 ? 0 : random.nextInt(total);
        for (Profession profession : professions) {
            roll -= weight(profession, gender);
            if (roll < 0) {
                return profession;
            }
        }
        return null;
    }

    private static int weight(Profession profession, Gender gender) {
        return gender == Gender.FEMALE ? profession.femaleWeight() : profession.maleWeight();
    }

    /** Gives a citizen a new identity, including equipment, strength and the visible name of important individuals. */
    public static void assign(Mob mob, Profession profession, Gender gender, boolean captive) {
        Citizen citizen = Citizen.get(mob);
        if (citizen == null) {
            return;
        }
        RandomSource random = mob.getRandom();
        citizen.identify(profession, gender, Names.pick(citizen.civilization(), gender, random), random.nextLong(), captive);
        if (profession.important() && !mob.hasCustomName()) {
            mob.setCustomName(Component.literal(citizen.name()));
        }
        if (profession == BuiltinContent.WARRIOR) {
            strengthen(mob, 14.0, 0.0);
            equip(mob, Items.GOLDEN_SWORD, true);
            wear(mob, Items.GOLDEN_HELMET, EquipmentSlot.HEAD);
            wear(mob, Items.GOLDEN_CHESTPLATE, EquipmentSlot.CHEST);
        } else if (profession == BuiltinContent.GUARD) {
            strengthen(mob, 8.0, 0.0);
            equip(mob, Items.GOLDEN_SWORD, false);
            wear(mob, Items.GOLDEN_CHESTPLATE, EquipmentSlot.CHEST);
        } else if (profession == BuiltinContent.PIGLIN_ELDER) {
            strengthen(mob, 24.0, 0.0);
        } else if (profession == BuiltinContent.MINER && !mob.isBaby()) {
            equip(mob, Items.GOLDEN_PICKAXE, true);
        } else if (profession == BuiltinContent.HUNTER && !mob.isBaby()) {
            equip(mob, Items.CROSSBOW, true);
        } else if (profession == BuiltinContent.SENTINEL) {
            strengthen(mob, 10.0, 2.0);
        }
        setTied(mob, captive);
        CivNetwork.syncCitizen(mob, citizen);
    }

    /** Cuts the ropes of a captive. */
    public static void free(Mob mob, Citizen citizen) {
        citizen.setCaptive(false);
        setTied(mob, false);
        CivNetwork.syncCitizen(mob, citizen);
    }

    private static void setTied(Mob mob, boolean tied) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removePermanentModifier(TIED);
            if (tied) {
                speed.addPermanentModifier(new AttributeModifier(TIED, "Civilizations captive", -1.0,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
                mob.setPersistenceRequired();
            }
        }
    }

    private static void strengthen(Mob mob, double health, double damage) {
        modify(mob, Attributes.MAX_HEALTH, health);
        modify(mob, Attributes.ATTACK_DAMAGE, damage);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void modify(LivingEntity mob, Attribute attribute, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.removePermanentModifier(STRENGTH);
            if (amount != 0.0) {
                instance.addPermanentModifier(new AttributeModifier(STRENGTH, "Civilizations profession", amount,
                        AttributeModifier.Operation.ADDITION));
            }
        }
    }

    private static void equip(Mob mob, Item item, boolean always) {
        if (always || mob.getMainHandItem().isEmpty()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
        }
    }

    private static void wear(Mob mob, Item item, EquipmentSlot slot) {
        if (mob.getItemBySlot(slot).isEmpty()) {
            mob.setItemSlot(slot, new ItemStack(item));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        Citizen citizen = Citizen.get(event.getTarget());
        if (citizen != null && citizen.profession() != null && event.getEntity() instanceof ServerPlayer player) {
            CivNetwork.syncCitizenTo(player, event.getTarget(), citizen);
        }
    }

    @Mod.EventBusSubscriber(modid = Civilizations.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void onRegister(RegisterCapabilitiesEvent event) {
            event.register(Citizen.class);
        }
    }
}
