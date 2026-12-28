package com.civilizations.citizen;

import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.config.CommonConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The personal side of a vanilla mob: who it is, what it does for a living and whom it remembers. */
public final class Citizen {
    public static final Capability<Citizen> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });
    private static final int REMEMBERED_PLAYERS = 16;

    private final Civilization civilization;
    @Nullable
    private Profession profession;
    private Gender gender = Gender.NONE;
    private String name = "";
    private boolean captive;
    private long tradeSeed;
    private long restockTime;
    private final Map<String, Integer> tradeUses = new HashMap<>();
    private final Map<UUID, Set<Memory>> memories = new LinkedHashMap<>();
    /** The player this citizen currently trades with; not saved. */
    @Nullable
    private Player customer;

    public Citizen(Civilization civilization) {
        this.civilization = civilization;
    }

    @Nullable
    public static Citizen get(Entity entity) {
        return entity.getCapability(CAPABILITY).orElse(null);
    }

    /** Null for citizens without an identity and while their civilization is turned off. */
    @Nullable
    public static Citizen active(Entity entity) {
        Citizen citizen = get(entity);
        return citizen != null && citizen.profession != null && citizen.civilization.enabled().getAsBoolean()
                ? citizen : null;
    }

    public Civilization civilization() {
        return civilization;
    }

    @Nullable
    public Profession profession() {
        return profession;
    }

    public boolean is(Profession other) {
        return other.equals(profession);
    }

    public boolean isImportant() {
        return profession != null && profession.important();
    }

    /** Respects the configuration, so that turning genders off also works in existing worlds. */
    public Gender gender() {
        return CommonConfig.GENDERS.get() ? gender : Gender.NONE;
    }

    /** On clients: the gender as sent by the server. */
    public Gender storedGender() {
        return gender;
    }

    public String name() {
        return name;
    }

    public Component title() {
        Component job = profession == null ? civilization.displayName() : profession.displayName();
        return gender() == Gender.NONE ? job
                : Component.translatable("gender.civilizations." + gender().id(), job);
    }

    public boolean isCaptive() {
        return captive;
    }

    public long tradeSeed() {
        return tradeSeed;
    }

    public void identify(Profession newProfession, Gender newGender, String newName, long seed, boolean isCaptive) {
        profession = newProfession;
        gender = newGender;
        name = newName;
        tradeSeed = seed;
        captive = isCaptive;
    }

    void setCaptive(boolean captive) {
        this.captive = captive;
    }

    // ---- memory ----------------------------------------------------------------------------------------------------

    /** Everybody remembers an attacker, only important citizens remember the rest. The oldest player is forgotten first. */
    public void remember(UUID player, Memory memory) {
        if (!isImportant() && memory != Memory.ATTACKED && memory != Memory.FREED_CAPTIVE) {
            return;
        }
        memories.computeIfAbsent(player, id -> EnumSet.noneOf(Memory.class)).add(memory);
        if (memories.size() > REMEMBERED_PLAYERS) {
            memories.remove(memories.keySet().iterator().next());
        }
    }

    public boolean remembers(UUID player, Memory memory) {
        return memories.getOrDefault(player, Set.of()).contains(memory);
    }

    // ---- trading ---------------------------------------------------------------------------------------------------

    @Nullable
    public Player customer() {
        return customer;
    }

    public void setCustomer(@Nullable Player customer) {
        this.customer = customer;
    }

    public int uses(String offer) {
        return tradeUses.getOrDefault(offer, 0);
    }

    public void use(String offer) {
        tradeUses.merge(offer, 1, Integer::sum);
    }

    public void restock(long gameTime) {
        if (gameTime >= restockTime) {
            tradeUses.clear();
            restockTime = gameTime + CommonConfig.RESTOCK_MINUTES.get() * 1200L;
        }
    }

    // ---- data ------------------------------------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (profession == null) {
            return tag;
        }
        tag.putString("Profession", profession.id().toString());
        tag.putString("Gender", gender.id());
        tag.putString("Name", name);
        tag.putBoolean("Captive", captive);
        tag.putLong("TradeSeed", tradeSeed);
        tag.putLong("Restock", restockTime);
        CompoundTag uses = new CompoundTag();
        tradeUses.forEach(uses::putInt);
        tag.put("Uses", uses);
        ListTag list = new ListTag();
        memories.forEach((player, set) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", player);
            int bits = 0;
            for (Memory memory : set) {
                bits |= 1 << memory.ordinal();
            }
            entry.putInt("Events", bits);
            list.add(entry);
        });
        tag.put("Memories", list);
        return tag;
    }

    public void load(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Profession"));
        profession = id == null ? null : CivilizationsApi.profession(id);
        gender = Gender.byId(tag.getString("Gender"));
        name = tag.getString("Name");
        captive = tag.getBoolean("Captive");
        tradeSeed = tag.getLong("TradeSeed");
        restockTime = tag.getLong("Restock");
        tradeUses.clear();
        CompoundTag uses = tag.getCompound("Uses");
        uses.getAllKeys().forEach(key -> tradeUses.put(key, uses.getInt(key)));
        memories.clear();
        for (Tag element : tag.getList("Memories", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            Set<Memory> set = EnumSet.noneOf(Memory.class);
            for (Memory memory : Memory.values()) {
                if ((entry.getInt("Events") & 1 << memory.ordinal()) != 0) {
                    set.add(memory);
                }
            }
            memories.put(entry.getUUID("Player"), set);
        }
    }
}
