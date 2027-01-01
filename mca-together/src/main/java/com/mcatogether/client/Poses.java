package com.mcatogether.client;

import com.mcatogether.Act;
import forge.net.conczin.mca.client.model.PlayerEntityExtendedModel;
import forge.net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import forge.net.conczin.mca.client.model.VillagerEntityModelMCA;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The poses. They are applied after everybody else has posed the figure, and only while a scene runs. Arms: x is forward when
 * negative, y turns inwards for the right arm when negative, z lifts the right arm outwards when positive; the left arm is its
 * mirror. Angles of elbows are negative, of knees positive.
 */
public final class Poses {
    private static final float SIT = 0.62F;

    private final HumanoidModel<?> model;
    private final float blend;
    private final float age;
    private float lean;

    private Poses(HumanoidModel<?> model, float blend, float age) {
        this.model = model;
        this.blend = blend;
        this.age = age;
    }

    static float drop(Stage.Role role, float partialTick) {
        Act act = role.act();
        if (act.sits(role.npc)) {
            return SIT;
        }
        if (act == Act.PEE || act == Act.POOP) {
            return switch (role.show.detail()) {
                case 0 -> 0;
                // On the heels: as far as the bent legs become shorter.
                case 1 -> (24 - reach(-1.72F, 2.02F, 0.3F)) / 16 * 0.9375F;
                // On the block, the shins hang down in front of it.
                default -> 0.66F;
            };
        }
        return 0;
    }

    /** Height of the foot below the neck, in pixels. */
    private static float reach(float hip, float knee, float lean) {
        return 12 * Mth.cos(lean) + 6 * Mth.cos(hip) + 6 * Mth.cos(hip + knee) + 2 * Mth.abs(Mth.sin(hip + knee));
    }

    public static void apply(HumanoidModel<?> model, LivingEntity entity, float partialTick) {
        Stage.Role role = Stage.of(entity);
        if (role == null) {
            // One model is used for everybody.
            for (ModelPart limb : new ModelPart[]{model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
                Joints.bend(limb, 0);
            }
            outer(model);
            return;
        }
        NpcLife.rest(model);
        float chestX = model.body.xRot;
        Poses poses = new Poses(model, role.blend(partialTick), role.age(partialTick));
        poses.pose(role, entity);
        if (role.act() == com.mcatogether.Act.MUSIC) {
            Playing.pose(model, entity);
        }
        chest(model, model.body.xRot - chestX);
        model.hat.copyFrom(model.head);
        outer(model);
    }

    private static void outer(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> player) {
            player.leftPants.copyFrom(player.leftLeg);
            player.rightPants.copyFrom(player.rightLeg);
            player.leftSleeve.copyFrom(player.leftArm);
            player.rightSleeve.copyFrom(player.rightArm);
            player.jacket.copyFrom(player.body);
            Joints.outer(player);
        } else if (model instanceof VillagerEntityModelMCA villager) {
            villager.leftLegwear.copyFrom(model.leftLeg);
            villager.rightLegwear.copyFrom(model.rightLeg);
            villager.leftArmwear.copyFrom(model.leftArm);
            villager.rightArmwear.copyFrom(model.rightArm);
            villager.bodyWear.copyFrom(model.body);
            Joints.bend(villager.leftLegwear, Joints.angle(model.leftLeg));
            Joints.bend(villager.rightLegwear, Joints.angle(model.rightLeg));
            Joints.bend(villager.leftArmwear, Joints.angle(model.leftArm));
            Joints.bend(villager.rightArmwear, Joints.angle(model.rightArm));
        }
    }

    /** MCA leaves the chest where it belongs on an upright body. */
    private static void chest(HumanoidModel<?> model, float leaned) {
        ModelPart[] parts = model instanceof VillagerEntityModelMCA villager ? new ModelPart[]{villager.breasts, villager.breastsWear}
                : model instanceof VillagerEntityBaseModelMCA base ? new ModelPart[]{base.breasts}
                : model instanceof PlayerEntityExtendedModel<?> player ? new ModelPart[]{player.breasts, player.breastsWear} : new ModelPart[0];
        float cos = Mth.cos(leaned);
        float sin = Mth.sin(leaned);
        for (ModelPart part : parts) {
            float y = part.y;
            float z = part.z;
            part.y = y * cos - z * sin;
            part.z = y * sin + z * cos;
            part.xRot += leaned;
        }
    }

    private void turn(ModelPart part, float x, float y, float z) {
        part.xRot = Mth.lerp(blend, part.xRot, x);
        part.yRot = Mth.lerp(blend, part.yRot, y);
        part.zRot = Mth.lerp(blend, part.zRot, z);
    }

    /** @param y inwards, @param z outwards, both for either arm */
    private void right(float x, float y, float z, float elbow) {
        turn(model.rightArm, x, -y, z);
        Joints.bend(model.rightArm, elbow * blend);
    }

    private void left(float x, float y, float z, float elbow) {
        turn(model.leftArm, x, y, -z);
        Joints.bend(model.leftArm, elbow * blend);
    }

    private void legs(float hip, float apart, float knee) {
        rightLeg(hip, apart, knee);
        leftLeg(hip, apart, knee);
    }

    private void rightLeg(float hip, float apart, float knee) {
        turn(model.rightLeg, hip, apart, 0.02F);
        Joints.bend(model.rightLeg, knee * blend);
    }

    private void leftLeg(float hip, float apart, float knee) {
        turn(model.leftLeg, hip, -apart, -0.02F);
        Joints.bend(model.leftLeg, knee * blend);
    }

    /** The body turns around the neck; to bend forward the hips have to go back. */
    private void lean(float angle) {
        lean = angle * blend;
        turn(model.body, angle, 0, 0);
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
            leg.y = Mth.lerp(blend, leg.y, 12 * Mth.cos(angle));
            leg.z = Mth.lerp(blend, leg.z, 12 * Mth.sin(angle));
        }
    }

    private void head(float x, float y, float z) {
        turn(model.head, x, y, z);
    }

    private float wave(float speed, float size) {
        return Mth.sin(age * speed) * size;
    }

    /** 0 before the first time, 1 from the second. */
    private float at(float from, float to) {
        float t = Mth.clamp((age - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void pose(Stage.Role role, LivingEntity entity) {
        boolean npc = role.npc;
        float breath = wave(0.09F, 0.025F);
        switch (role.act()) {
            case HOLD_HANDS -> {
                // The NPC walks at the right hand of the player; both hands swing together.
                float swing = Mth.sin((age) * 0.22F) * 0.25F * Math.min(1, entity.walkAnimation.speed() * 1.4F);
                if (npc) {
                    left(-0.12F + swing, 0, 0.16F, -0.18F);
                } else {
                    right(-0.12F + swing, 0, 0.16F, -0.18F);
                }
                model.head.yRot += (npc ? -1 : 1) * Math.max(0, wave(0.03F, 1)) * 0.35F * blend;
            }
            case SLEEP_HUG, LIE_HUG -> {
                if (entity.isSleeping()) {
                    // On the back, one arm around the partner at the right side.
                    right(-0.35F, -0.2F, 0.85F, -0.9F);
                    left(-0.75F + breath, 0.75F, 0, -0.75F);
                    head(0, 0.45F, 0.1F);
                    rightLeg(-0.05F, 0.1F, 0.1F);
                    leftLeg(-0.3F, 0.1F, 0.55F);
                    return;
                }
                // On the side, face to face: one arm below the head, the other one around the partner.
                if (npc) {
                    right(-1.25F + breath, 0.15F, 0.1F, -0.85F);
                    left(-2.3F, 0.2F, 0.1F, -1.5F);
                    rightLeg(-0.55F + breath, 0, 0.9F);
                    leftLeg(-0.15F, 0, 0.3F);
                } else {
                    left(-1.35F + breath, 0.15F, 0.1F, -0.75F);
                    right(-2.3F, 0.2F, 0.1F, -1.5F);
                    leftLeg(-0.35F + breath, 0, 0.6F);
                    rightLeg(-0.1F, 0, 0.2F);
                }
                head(0.16F + breath, 0, 0);
            }
            case STARGAZE -> {
                // One points at the stars from time to time.
                float show = npc ? Math.max(0, Mth.sin(age * 0.018F + 1) * 2 - 1) : Math.max(0, Mth.sin(age * 0.018F + 4) * 2 - 1);
                float up = show * show * (3 - 2 * show);
                head(-0.12F, (npc ? -1 : 1) * 0.25F * up, 0);
                if (npc) {
                    left(-3.3F, -1, -0.5F, -1.5F);
                    right(Mth.lerp(up, -3.3F, -1.6F + wave(0.15F, 0.12F)), Mth.lerp(up, -1, 0), Mth.lerp(up, -0.5F, 0.1F), Mth.lerp(up, -1.5F, -0.1F));
                } else {
                    right(-3.3F, -1, -0.5F, -1.5F);
                    left(Mth.lerp(up, -3.3F, -1.6F + wave(0.15F, 0.12F)), Mth.lerp(up, -1, 0), Mth.lerp(up, -0.5F, 0.1F), Mth.lerp(up, -1.5F, -0.1F));
                }
                rightLeg(0, 0.06F, 0.02F);
                leftLeg(-0.75F, 0.05F, 1.45F);
            }
            case LIFT -> {
                float high = at(12, 24) * (1 - at(88, 100));
                if (npc) {
                    // Hands on the shoulders of the player, feet up behind.
                    right(-1.25F + 0.45F * high, 0.1F, 0.12F, -0.35F);
                    left(-1.25F + 0.45F * high, 0.1F, 0.12F, -0.35F);
                    rightLeg(0.1F * high, 0.05F, 1.25F * high);
                    leftLeg(0.05F * high, 0.05F, 0.75F * high);
                    head(0.3F * high, 0, 0);
                } else {
                    float bend = at(4, 12) * (1 - at(12, 20));
                    right(-1.15F - 0.45F * high, 0.12F, 0.15F, -0.45F + 0.2F * high);
                    left(-1.15F - 0.45F * high, 0.12F, 0.15F, -0.45F + 0.2F * high);
                    legs(-0.25F * bend, 0.05F, 0.5F * bend);
                    head(-0.4F * high, 0, 0);
                }
            }
            case SLOW_DANCE -> {
                float step = Mth.sin(age * 0.157F);
                if (npc) {
                    left(-1.0F + breath, 0.35F, 0.25F, -0.7F);
                    right(-1.25F, -0.55F, 0.55F, -0.55F);
                    head(0.1F, 0.3F, 0.18F);
                } else {
                    right(-0.95F + breath, 0.5F, 0.2F, -0.75F);
                    left(-1.25F, -0.55F, 0.55F, -0.55F);
                    head(0.15F, -0.3F, 0.12F);
                }
                rightLeg(Math.max(0, step) * -0.3F, 0.03F, Math.max(0, step) * 0.55F);
                leftLeg(Math.max(0, -step) * -0.3F, 0.03F, Math.max(0, -step) * 0.55F);
                turn(model.body, 0.03F, 0, step * 0.035F);
            }
            case FOREHEAD_KISS -> {
                float near = at(16, 32) * (1 - at(48, 60));
                if (npc) {
                    right(-0.8F, 0.25F, 0.05F, -0.55F);
                    left(-0.8F, 0.25F, 0.05F, -0.55F);
                    head(0.1F + 0.38F * near, 0, 0.04F);
                } else {
                    right(-1.75F, 0.22F, 0.05F, -0.55F);
                    left(-1.75F, 0.22F, 0.05F, -0.55F);
                    head(0.12F + 0.2F * near, 0, 0);
                    // Leans to the partner from the feet up.
                    model.head.z -= 2.2F * near * blend;
                    model.body.z -= 1.6F * near * blend;
                    model.rightArm.z -= 1.6F * near * blend;
                    model.leftArm.z -= 1.6F * near * blend;
                    turn(model.body, -0.13F * near, 0, 0);
                }
            }
            case MASSAGE -> {
                if (npc) {
                    sit(breath);
                    right(-0.75F, 0.25F, 0, -0.55F);
                    left(-0.75F, 0.25F, 0, -0.55F);
                    head(0.35F + wave(0.07F, 0.06F), 0, wave(0.05F, 0.1F));
                } else {
                    lean(0.32F + wave(0.3F, 0.02F));
                    right(-0.95F + wave(0.3F, 0.12F), 0.1F, 0, -0.25F + wave(0.3F, 0.12F));
                    left(-0.95F - wave(0.3F, 0.12F), 0.1F, 0, -0.25F - wave(0.3F, 0.12F));
                    head(0.45F, 0, 0);
                }
            }
            case BACK_TO_BACK -> {
                turn(model.body, -0.06F, 0, 0);
                rightLeg(-1.15F, 0.12F, 1.1F);
                leftLeg(-1.45F, 0.15F, 0.35F);
                right(-0.95F + breath, 0.15F, 0.05F, -0.45F);
                left(-0.45F + breath, 0.1F, 0.12F, -0.3F);
                head(-0.16F + breath, wave(0.02F, 0.35F), npc ? 0.1F : -0.1F);
            }
            case ROCK_PAPER_SCISSORS -> {
                float beats = age < 42 && age > 5 ? Math.abs(Mth.sin((age - 5) / 10 * Mth.PI)) : 0;
                float out = at(42, 47);
                right(Mth.lerp(out, -0.95F - 0.5F * beats, -1.45F), 0.1F, 0.02F, Mth.lerp(out, -1.05F, -0.1F));
                left(-0.55F, 0.35F, 0.05F, -1.0F);
                head(0.15F, 0, 0);
            }
            case TOAST -> {
                float meet = at(8, 22) * (1 - at(30, 40));
                float drink = at(40, 48) * (1 - at(74, 84));
                right(-0.7F - 0.75F * meet - 1.1F * drink, 0.05F + 0.55F * drink, 0.05F, -0.75F + 0.6F * meet - 1.05F * drink);
                head(-0.32F * drink, 0, 0);
            }
            case MEAL, EAT -> {
                if (role.act() == Act.MEAL) {
                    sit(breath);
                    left(-0.55F, 0.35F, 0, -0.7F);
                }
                float bite = Math.max(0, Mth.sin(age * 0.196F));
                right(-1.0F - 0.55F * bite, 0.35F + 0.2F * bite, 0.02F, -1.15F - 0.55F * bite);
                head(0.12F + 0.06F * Mth.sin(age * 1.2F) * (1 - bite), 0, 0);
            }
            case PINKY_PROMISE -> {
                float shake = at(20, 26) * (1 - at(60, 66)) * Mth.sin(age * 0.55F) * 0.1F;
                right(-1.3F + shake, 0.28F, 0.02F, -0.22F);
                head(0.12F, 0, 0.06F * Mth.sin(age * 0.1F));
            }
            case HELP -> {
                lean(0.3F);
                right(-1.1F + wave(0.35F, 0.45F), 0.15F, 0.05F, -0.45F);
                left(-0.9F - wave(0.35F, 0.35F), 0.15F, 0.05F, -0.5F);
                head(0.35F, 0, 0);
            }
            case PEE, POOP -> toilet(role, breath);
            default -> {
            }
        }
    }

    /** Cross-legged on the ground. */
    private void sit(float breath) {
        lean(0.06F + breath * 0.5F);
        rightLeg(-1.5F, 0.55F, 1.35F);
        leftLeg(-1.42F, 0.55F, 1.45F);
    }

    /** The same poses as the player has in Realistic Life. */
    private void toilet(Stage.Role role, float breath) {
        float sway = wave(0.045F, 0.035F);
        float strain = role.act() == Act.POOP ? Math.max(0, Mth.sin(age * 0.045F) - 0.55F) * 0.3F : 0;
        switch (role.show.detail()) {
            case 0 -> {
                leftLeg(-0.34F, 0.28F, 0.52F);
                rightLeg(0, 0, 0);
                right(0.62F + breath, 1.15F, 0, -1.05F);
                left(0.62F - breath, 1.15F, 0, -1.05F);
                head(0.1F + breath, sway * 3, 0);
            }
            case 1 -> {
                lean(0.3F + breath + strain);
                legs(-1.72F, 0.5F, 2.02F);
                right(-0.8F + breath, 0.5F, 0, -1.45F);
                left(-0.8F + breath, 0.5F, 0, -1.45F);
                head(0.15F + strain, sway * 3, 0);
            }
            default -> {
                lean(0.36F + breath + strain);
                legs(-1.46F, 0.16F, 1.4F);
                right(-0.85F + breath, 0.1F, 0.05F, -0.55F);
                left(-0.85F + breath, 0.1F, 0.05F, -0.55F);
                head(0.15F + strain, sway * 3, 0);
            }
        }
    }
}
