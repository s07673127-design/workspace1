package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * The view of a player who does something together with somebody. First person: from the eyes of the figure, which sits, lies
 * and turns. Third person: from the side, so that neither hides the other. The mouse still turns the view.
 */
@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT)
public final class SceneCamera {
    private static final float EYES = 1.62F;
    private static final double AWAY = 3.6;
    /** Directions around the two that are tried, as seen from behind the player. */
    private static final float[] SIDES = {58, -58, 90, -90, 125, -125, 28, -28, 160, -160, 180, 0};

    @Nullable
    private static Stage.Role seen;
    /** Where the player looked when it began; what they turn since then is added. */
    private static float beganYaw;
    private static float beganPitch;
    private static float side;

    private SceneCamera() {
    }

    /** The scene that decides about the view, or null. */
    @Nullable
    private static Stage.Role mine() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Stage.Role role = player == null || minecraft.getCameraEntity() != player ? null : Stage.of(player);
        return role == null || role.npc || role.act().moves() || role.act() == Act.SLEEP_HUG || player.isSleeping() ? null : role;
    }

    /** Whether the player sees their own figure from inside, without the head. */
    static boolean isInside(Entity entity) {
        return entity == Minecraft.getInstance().player && mine() != null && Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    /** @param nowYaw and @param nowPitch what the game and all other mods want */
    public static void view(Camera camera, float nowYaw, float nowPitch) {
        Stage.Role role = mine();
        if (role == null) {
            seen = null;
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        float partialTick = Minecraft.getInstance().getFrameTime();
        CameraType type = Minecraft.getInstance().options.getCameraType();
        if (type == CameraType.THIRD_PERSON_BACK && role.isOver()) {
            return;
        }
        // Seen from the front the game turns the view around.
        float gameYaw = type.isMirrored() ? nowYaw - 180 : nowYaw;
        float gamePitch = type.isMirrored() ? -nowPitch : nowPitch;
        Vec3 partner = partner(role, partialTick);
        Vec3 me = Stage.place(role, partialTick);
        if (seen != role) {
            seen = role;
            beganYaw = gameYaw;
            beganPitch = gamePitch;
            side = side(role, player, me.add(partner).scale(0.5));
        }
        float byYaw = Mth.wrapDegrees(gameYaw - beganYaw);
        float byPitch = gamePitch - beganPitch;
        if (type.isFirstPerson()) {
            inside(camera, nowYaw, nowPitch, role, player, me, partner, byYaw, byPitch, partialTick);
        } else {
            float yaw = role.show.playerYaw() + side + byYaw + (type.isMirrored() ? 180 : 0);
            float pitch = Mth.clamp(tilt(role.act()) + byPitch, -60, 88);
            Vec3 middle = middle(role, me.add(partner).scale(0.5));
            Vec3 back = Vec3.directionFromRotation(pitch, yaw).scale(-1);
            camera.setRotation(yaw, pitch);
            move(camera, middle.add(back.scale(room(player, middle, back))));
        }
    }

    private static Vec3 partner(Stage.Role role, float partialTick) {
        Stage.Role other = Stage.byId(role.show.npc());
        return other == null ? role.show.npcAt() : Stage.place(other, partialTick);
    }

    // First person

    private static void inside(Camera camera, float nowYaw, float nowPitch, Stage.Role role, LocalPlayer player, Vec3 me, Vec3 partner,
                               float byYaw, float byPitch, float partialTick) {
        Act act = role.act();
        float scale = Stage.scale(player);
        float yaw = Stage.yaw(role, partialTick);
        float pitch = 6;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        Vec3 way = new Vec3(partner.x - me.x, 0, partner.z - me.z);
        double apart = way.length();
        way = apart < 0.01 ? ahead : way.scale(1 / apart);
        Vec3 eye;
        if (act.lies()) {
            // On the pillow, a little above it, so that the face next to them does not fill the view.
            eye = me.add(ahead.scale((0.9 - EYES) * scale)).add(0, 0.52 * scale, 0);
            if (act == Act.STARGAZE) {
                pitch = -62;
            } else {
                eye = eye.add(way.scale(-0.12));
                Vec3 to = partner.add(ahead.scale((0.9 - EYES + 0.28) * scale)).add(0, 0.3, 0).subtract(eye);
                yaw = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
                pitch = (float) -Math.toDegrees(Mth.atan2(to.y, to.horizontalDistance()));
            }
        } else {
            eye = me.add(0, EYES * scale - Poses.drop(role, partialTick) * scale, 0).add(ahead.scale(0.1));
            boolean faces = way.dot(ahead) > 0.7;
            if (faces && apart < 0.8) {
                // Over the shoulder of somebody who is this near; not on the side of an own raised arm.
                double near = 0.8 - apart;
                int to = act == Act.TWIRL ? -1 : 1;
                Vec3 right = Vec3.directionFromRotation(0, yaw + 90 * to);
                eye = eye.add(right.scale(0.12 + near * 0.75)).add(ahead.scale(-0.12 - near * 0.3)).add(0, 0.1, 0);
                yaw -= (float) (12 + near * 30) * to;
            }
            if (act == Act.LIFT) {
                pitch = -12;
            } else if (act == Act.MASSAGE) {
                pitch = 32;
            } else if (act.atTable() || act == Act.DINNER) {
                pitch = 14;
                eye = eye.add(0, 0.14, 0); // above the own arms
            } else if (!faces && apart > 0.1 && way.dot(ahead) > -0.5) {
                // Side by side: turned halfway to them.
                if (act == Act.HEART_HANDS) {
                    eye = eye.add(way.scale(-0.3)).add(ahead.scale(-0.45)); // both arms of the heart are seen
                    yaw += way.dot(Vec3.directionFromRotation(0, yaw + 90)) > 0 ? 18 : -18;
                } else {
                    yaw += way.dot(Vec3.directionFromRotation(0, yaw + 90)) > 0 ? 46 : -46;
                    if (apart < 0.7) {
                        eye = eye.add(way.scale((apart - 0.7) * 1.2)).add(ahead.scale(-0.1));
                    }
                }
            }
        }
        float blend = role.blend(partialTick);
        yaw += byYaw;
        pitch = Mth.clamp(pitch + byPitch, -89, 89);
        camera.setRotation(Mth.rotLerp(blend, nowYaw, yaw), Mth.lerp(blend, nowPitch, pitch));
        move(camera, camera.getPosition().lerp(eye, blend));
        if (blend > 0.5F) {
            camera.detached = true; // or the own arms would not be drawn
        }
    }

    // Third person

    private static Vec3 middle(Stage.Role role, Vec3 between) {
        Act act = role.act();
        if (act.lies()) {
            return between.add(0, 0.35, 0);
        }
        return between.add(0, act.sits(false) ? 0.75 : 1.15, 0);
    }

    private static float tilt(Act act) {
        return act.lies() ? 38 : act.bath() ? 30 : act.sits(false) ? 20 : 12;
    }

    /** The first side with enough room, otherwise that with the most. */
    private static float side(Stage.Role role, LocalPlayer player, Vec3 between) {
        Vec3 middle = middle(role, between);
        float best = 0;
        double most = 0;
        for (float each : SIDES) {
            double room = room(player, middle, Vec3.directionFromRotation(tilt(role.act()), role.show.playerYaw() + each).scale(-1));
            if (room > AWAY - 0.3) {
                return each;
            }
            if (room > most + 0.2) {
                most = room;
                best = each;
            }
        }
        return best;
    }

    /** How far the view can go back before there is a wall; also the corners of the picture need room. */
    private static double room(LocalPlayer player, Vec3 from, Vec3 back) {
        double room = AWAY;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = from.add((i & 1) * 0.2 - 0.1, (i >> 1 & 1) * 0.2 - 0.1, (i >> 2 & 1) * 0.2 - 0.1);
            HitResult hit = player.level().clip(new ClipContext(corner, corner.add(back.scale(AWAY)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                room = Math.min(room, Math.max(0.5, hit.getLocation().distanceTo(corner) - 0.1));
            }
        }
        return room;
    }

    private static void move(Camera camera, Vec3 to) {
        camera.setPosition(to.x, to.y, to.z);
    }

    // What is in the way

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (mine() != null) {
            event.setCanceled(true); // the arms of the figure are seen instead
        }
    }

    @SubscribeEvent
    public static void onName(RenderNameTagEvent event) {
        Stage.Role role = mine();
        if (role != null && event.getEntity() instanceof LivingEntity who && (who.getId() == role.show.npc() || who.getId() == role.show.player())) {
            event.setResult(Event.Result.DENY);
        }
    }
}
