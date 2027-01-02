package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** What the client knows of the running interactions: who stands where, and how they are turned and laid down. */
public final class Stage {
    private static final float FADE = 8;
    private static final Map<Integer, Role> ROLES = new HashMap<>();
    @Nullable
    private static CameraType camera;

    private Stage() {
    }

    public static final class Role {
        public final Net.Show show;
        public final boolean npc;
        private final long begin;
        private long end = Long.MAX_VALUE;

        Role(Net.Show show, boolean npc, long begin) {
            this.show = show;
            this.npc = npc;
            this.begin = begin;
        }

        public Act act() {
            return show.act();
        }

        public float age(float partialTick) {
            return now() + partialTick - begin;
        }

        boolean isOver() {
            return end != Long.MAX_VALUE;
        }

        /** 0 is the usual pose of the figure, 1 that of the scene. */
        public float blend(float partialTick) {
            float in = age(partialTick) / FADE;
            float length = show.ticks() > 0 ? show.ticks() - age(partialTick) : FADE;
            float out = Math.min(length, end == Long.MAX_VALUE ? FADE : end - now() - partialTick) / FADE;
            float t = Mth.clamp(Math.min(in, out), 0, 1);
            return t * t * (3 - 2 * t);
        }
    }

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    public static void begin(Net.Show show) {
        long begin = now() - show.age();
        ROLES.put(show.npc(), new Role(show, true, begin));
        if (show.player() < 0) {
            return;
        }
        ROLES.put(show.player(), new Role(show, false, begin));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getId() == show.player() && !show.act().moves() && show.act() != Act.SLEEP_HUG && camera == null) {
            camera = minecraft.options.getCameraType();
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    public static void end(Net.Over over) {
        for (int id : new int[]{over.player(), over.npc()}) {
            Role role = ROLES.get(id);
            if (role != null) {
                role.end = now() + (long) FADE;
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getId() == over.player()) {
            restoreCamera();
        }
    }

    private static void restoreCamera() {
        if (camera != null) {
            Minecraft.getInstance().options.setCameraType(camera);
            camera = null;
        }
    }

    public static void tick() {
        if (Minecraft.getInstance().level == null) {
            ROLES.clear();
            NeedSigns.clear();
            Belly.clear();
            Worn.clear();
            restoreCamera();
            return;
        }
        long now = now();
        // The server always says when it is over; this is for a message that got lost.
        ROLES.values().removeIf(role -> role.end <= now || role.show.ticks() > 0 && role.age(0) > role.show.ticks() + 40);
    }

    @Nullable
    public static Role of(Entity entity) {
        return ROLES.isEmpty() ? null : ROLES.get(entity.getId());
    }

    @Nullable
    static Role byId(int id) {
        return ROLES.get(id);
    }

    public static boolean stays(Entity entity) {
        Role role = of(entity);
        return role != null && (!role.act().moves() || role.act().walks());
    }

    static java.util.Collection<Role> all() {
        return ROLES.values();
    }

    static boolean isPeeing() {
        for (Role role : ROLES.values()) {
            if (role.act() == Act.PEE) {
                return true;
            }
        }
        return false;
    }

    public static boolean isMine() {
        var player = Minecraft.getInstance().player;
        Role role = player == null ? null : of(player);
        return role != null && role.end == Long.MAX_VALUE;
    }

    /** Size compared to a normal player; people of MCA can be taller or shorter. */
    static float scale(LivingEntity entity) {
        if (entity instanceof VillagerLike<?> villager) {
            return villager.getRawScaleFactor();
        }
        return entity instanceof Player ? MCAClient.getGeneticsPlayerData(entity.getUUID()).map(VillagerLike::getRawScaleFactor).orElse(1.0F) : 1;
    }

    // Where the figure is

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** How far the couple has turned around, in degrees. */
    private static float turned(Role role, float age) {
        return switch (role.act()) {
            case LIFT -> 720 * smooth((age - 24) / 62);
            case TWIRL -> role.npc ? 720 * smooth((age - 18) / 52) : 0;
            case SLOW_DANCE -> Math.max(0, age - 10) * 1.3F + 6 * Mth.sin(age * 0.105F);
            default -> 0;
        };
    }

    static float yaw(Role role, float partialTick) {
        return (role.npc ? role.show.npcYaw() : role.show.playerYaw()) + turned(role, role.age(partialTick));
    }

    private static Vec3 turn(Vec3 what, float degrees) {
        return what.yRot((float) Math.toRadians(-degrees));
    }

    static Vec3 place(Role role, float partialTick) {
        float age = role.age(partialTick);
        Vec3 player = role.show.playerAt();
        Vec3 npc = role.show.npcAt();
        float turned = turned(role, age);
        if (role.act() == Act.LIFT && role.npc) {
            float high = 0.55F * smooth((age - 12) / 12) * smooth((100 - age) / 12);
            return player.add(turn(npc.subtract(player), turned)).add(0, high, 0);
        }
        if (role.act() == Act.SLOW_DANCE) {
            Vec3 middle = player.add(npc).scale(0.5);
            return middle.add(turn((role.npc ? npc : player).subtract(middle), turned));
        }
        return role.npc ? npc : player;
    }

    /** Moves the whole figure; to be called before it is drawn. */
    static void transform(Role role, LivingEntity entity, PoseStack pose, float partialTick) {
        if (role.act().moves() || entity.isSleeping()) {
            return;
        }
        float blend = role.blend(partialTick);
        float scale = scale(entity);
        float yaw = yaw(role, partialTick);
        if (role.act() == Act.LIFT || role.act() == Act.SLOW_DANCE) {
            Vec3 now = new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()), Mth.lerp(partialTick, entity.yOld, entity.getY()), Mth.lerp(partialTick, entity.zOld, entity.getZ()));
            Vec3 by = place(role, partialTick).subtract(now).scale(blend);
            pose.translate(by.x, by.y, by.z);
        }
        // On the toilet and on the heels the figure sinks exactly as far as the legs are bent at this moment.
        float drop = Poses.drop(role, partialTick) * scale * (role.act().toilet() ? 1 : blend);
        pose.translate(0, -drop, 0);
        if (role.act().lies()) {
            float roll = switch (role.act()) {
                case STARGAZE, BED_HANDS -> 0;
                case BED_READ -> 12;
                case BED_BACK_HUG -> role.npc ? -68 : 68; // both look the same way
                case BED_CUDDLE -> role.npc ? 72 : 0;
                case BED_SHOULDER -> role.npc ? 55 : 0;
                default -> 68;
            };
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.translate(0, (0.13 + 0.13 * Math.abs(roll) / 68) * scale * blend, -0.9 * scale * blend);
            pose.mulPose(Axis.XP.rotationDegrees(90 * blend));
            // The two turn to each other.
            pose.mulPose(Axis.YP.rotationDegrees((role.npc ? roll : -roll) * blend));
            pose.mulPose(Axis.YP.rotationDegrees(yaw - 180));
        }
    }
}
