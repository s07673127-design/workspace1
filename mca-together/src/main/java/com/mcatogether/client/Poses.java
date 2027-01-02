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
        if (act == Act.BATH_HAIR && role.npc) {
            return 0.35F; // on the knees
        }
        if (act.sits(role.npc)) {
            return SIT;
        }
        if (act.toilet()) {
            float blend = role.blend(partialTick);
            float age = role.age(partialTick);
            Legs legs = Legs.of(role.show.detail());
            return (24 - legs.reach(blend, toiletLean(role, legs, age) * blend)) / 16 * 0.9375F;
        }
        return 0;
    }

    /** Angles of thighs and knees in the poses of the toilet; the feet stay on the ground where these put them. */
    private record Legs(float rightHip, float rightKnee, float rightApart, float leftHip, float leftKnee, float leftApart, float lean) {
        private static final Legs[][] ALL = {
                // standing: one knee loose, legs apart, a little in the knees, legs apart and leaned back
                {new Legs(0, 0, 0, -0.34F, 0.52F, 0.28F, 0), both(0, 0, 0.3F, 0), both(-0.28F, 0.42F, 0.25F, 0.1F), new Legs(-0.3F, 0.46F, 0.25F, 0, 0, 0, -0.09F)},
                // hovering with hands on the knees, half down; deep: elbows on the knees, around the knees, chin in the hand, a hand on the ground
                {both(-1.12F, 1.42F, 0.22F, 0.62F), both(-1.45F, 1.8F, 0.3F, 0.4F), both(-1.72F, 2.02F, 0.5F, 0.3F), both(-1.95F, 2.2F, 0.12F, 0.34F),
                        new Legs(-1.72F, 2.02F, 0.42F, -1.72F, 2.02F, 0.42F, 0.36F), new Legs(-1.72F, 2.02F, 0.55F, -1.72F, 2.02F, 0.55F, 0.16F)},
                // on the toilet: hands beside the hips, chin in both hands, leaned back, hands on the belly
                {both(-0.95F, 1.0F, 0.16F, 0.32F), both(-0.95F, 1.0F, 0.3F, 0.58F), new Legs(-0.95F, 0.55F, 0.12F, -0.95F, 1.0F, 0.12F, -0.06F), both(-0.95F, 1.05F, -0.06F, 0.5F)}};

        private static Legs both(float hip, float knee, float apart, float lean) {
            return new Legs(hip, knee, apart, hip, knee, apart, lean);
        }

        static Legs of(int detail) {
            Legs[] some = ALL[com.mcatogether.Toilet.how(detail)];
            return some[Math.min(com.mcatogether.Toilet.pose(detail), some.length - 1)];
        }

        /** Height of the lower foot below the neck, in pixels. */
        float reach(float blend, float lean) {
            return 12 * Mth.cos(lean) + Math.max(length(rightHip * blend, rightKnee * blend), length(leftHip * blend, leftKnee * blend));
        }

        private static float length(float hip, float knee) {
            return 6 * Mth.cos(hip) + 6 * Mth.cos(hip + knee) + 2 * Mth.abs(Mth.sin(hip + knee));
        }
    }

    /** How far the body bends forward: a slow nod for each push. */
    private static float toiletLean(Stage.Role role, Legs legs, float age) {
        return legs.lean + (legs.lean == 0 ? 0 : Mth.sin(age * 0.09F) * 0.025F) + strain(role, age);
    }

    private static float strain(Stage.Role role, float age) {
        float strain = 0;
        if (role.act() == Act.POOP) {
            for (int push = 0; push < 3; push++) {
                float time = (age - com.mcatogether.Scene.push(push, role.show.ticks()) + 10) / 30;
                strain += time > 0 && time < 1 ? Mth.sin(time * Mth.PI) * 0.12F : 0;
            }
        }
        return strain;
    }

    /** The baby lies in both arms and is rocked a little. */
    private static void cradle(HumanoidModel<?> model, float time) {
        float rock = Mth.sin(time * 0.07F) * 0.05F;
        model.rightArm.xRot = -0.95F + rock;
        model.rightArm.yRot = -0.55F;
        model.rightArm.zRot = 0;
        model.leftArm.xRot = -0.95F + rock;
        model.leftArm.yRot = 0.55F;
        model.leftArm.zRot = 0;
    }

    public static void apply(HumanoidModel<?> model, LivingEntity entity, float partialTick) {
        Stage.Role role = Stage.of(entity);
        if (role == null) {
            // One model is used for everybody.
            for (ModelPart limb : new ModelPart[]{model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
                Joints.bend(limb, 0);
            }
            if (entity.getMainHandItem().getItem() instanceof forge.net.conczin.mca.item.BabyItem && !entity.isSleeping()) {
                cradle(model, entity.tickCount + partialTick);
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
            case BED_HANDS -> {
                // On their backs, hand in hand, looking at each other now and then.
                float look = Math.max(0, wave(0.03F, 1)) * 0.6F;
                if (npc) {
                    left(-0.08F + breath, 0, 0.3F, -0.2F);
                    right(-0.45F + breath, 0.6F, 0, -1.1F);
                    head(0.05F, look, 0);
                } else {
                    right(-0.08F + breath, 0, 0.3F, -0.2F);
                    left(-0.45F + breath, 0.6F, 0, -1.1F);
                    head(0.05F, -look, 0);
                }
                rightLeg(0, 0.05F, 0.05F);
                leftLeg(npc ? 0 : -0.5F, 0.05F, npc ? 0.05F : 0.95F);
            }
            case BED_SHOULDER -> {
                if (npc) {
                    // On the side with the head on the shoulder of the player.
                    right(-1.1F + breath, 0.3F, 0.05F, -0.7F);
                    left(-0.5F, 0.2F, 0.05F, -1.3F);
                    rightLeg(-0.45F, 0, 0.75F);
                    leftLeg(-0.1F, 0, 0.25F);
                    head(0.2F + breath, 0, 0.2F);
                } else {
                    right(-0.25F, -0.1F, 0.95F, -0.9F);
                    left(-0.6F + breath, 0.7F, 0, -0.8F);
                    rightLeg(0, 0.06F, 0.05F);
                    leftLeg(-0.3F, 0.06F, 0.55F);
                    head(0.08F, -0.35F, 0);
                }
            }
            case BED_BACK_HUG -> {
                if (npc) {
                    // Looks away and holds the arm that lies around them.
                    left(-0.9F + breath, 0.45F, 0.05F, -1.5F);
                    right(-2.2F, 0.3F, 0.05F, -1.6F);
                } else {
                    left(-1.3F + breath, 0.1F, 0.1F, -0.6F);
                    right(-2.3F, 0.2F, 0.1F, -1.5F);
                }
                legs(-0.35F, 0, 0.65F);
                head(0.1F + breath, 0, 0);
            }
            case BED_CUDDLE -> {
                if (npc) {
                    // The head on the chest of the player, one arm across.
                    right(-1.45F + breath, 0.1F, 0.1F, -0.35F);
                    left(-0.4F, 0.3F, 0.05F, -1.6F);
                    rightLeg(-0.3F, 0, 0.5F);
                    leftLeg(-0.1F, 0, 0.2F);
                    head(0.35F + breath, 0, 0.3F);
                } else {
                    // One arm around the partner, the other hand below the own head.
                    right(-0.3F, -0.15F, 0.95F, -1.1F);
                    left(-2.75F, 0.55F, 0.1F, -1.75F);
                    rightLeg(0, 0.06F, 0.05F);
                    leftLeg(-0.45F, 0.06F, 0.8F);
                    head(0.2F + breath, -0.25F, 0);
                }
            }
            case BED_READ -> {
                // The partner holds the book for both.
                float turnPage = Math.max(0, Mth.sin((age - 60) * Mth.TWO_PI / 160) - 0.9F) * 10;
                if (npc) {
                    right(-1.3F + breath, 0.35F, 0.03F, -0.6F);
                    left(-1.25F + breath, 0.35F - 0.3F * turnPage, 0.03F, -0.65F);
                    head(0.35F, 0.1F, 0.06F);
                } else {
                    right(-0.3F + breath, 0.5F, 0, -1.0F);
                    left(-0.3F + breath, 0.5F, 0, -1.0F);
                    head(0.35F, -0.4F, -0.12F);
                }
                leftLeg(-0.5F, 0.05F, 0.95F);
                rightLeg(0, 0.05F, 0.05F);
            }
            case BED_TALK -> {
                // Face to face, hands below the cheek.
                float talk = Math.max(0, wave(0.05F, npc ? 1 : -1));
                if (npc) {
                    left(-2.2F, 0.3F, 0.05F, -1.6F);
                    right(-0.7F - 0.35F * talk + wave(0.2F, 0.1F) * talk, 0.3F, 0, -1.0F);
                } else {
                    right(-2.2F, 0.3F, 0.05F, -1.6F);
                    left(-0.7F - 0.35F * talk + wave(0.2F, 0.1F) * talk, 0.3F, 0, -1.0F);
                }
                legs(-0.5F, 0, 0.9F);
                head(0.05F + wave(0.16F, 0.06F) * talk, 0, 0);
            }
            case FIX_HAIR -> {
                // First the player tidies the hair of the partner, then the other way round.
                boolean works = npc == age > 80;
                if (works) {
                    right(-2.15F + wave(0.22F, 0.16F), 0.2F, 0.05F, -0.55F);
                    left(-2.05F - wave(0.17F, 0.14F), 0.2F, 0.05F, -0.6F);
                    head(-0.05F + wave(0.1F, 0.04F), 0, 0.06F);
                } else {
                    right(0, 0, 0.06F, -0.15F);
                    left(0, 0, 0.06F, -0.15F);
                    head(0.22F, 0, wave(0.11F, 0.07F));
                }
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
            case COOK -> cook(role.show.detail(), breath);
            case DINE, TABLE_MEAL, TABLE_DINNER -> table(role, breath);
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
            case MEAL, EAT, PICNIC -> {
                if (role.act() != Act.EAT) {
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
            case TRY_ON -> {
                if (!npc) {
                    head(0.05F, 0, wave(0.05F, 0.04F));
                    return;
                }
                boolean liked = role.show.detail() == com.mcatogether.Outfits.LIKED;
                float take = at(4, 14) * (1 - at(20, 30));
                float on = at(20, 34) * (1 - at(50, 70));
                float look = at(74, 88) * (1 - at(122, 134));
                float off = liked ? 0 : at(140, 156) * (1 - at(176, 194));
                float fold = liked ? 0 : at(192, 204) * (1 - at(236, 242));
                float glad = liked ? at(136, 150) * (1 - at(212, 232)) : 0;
                float up = Math.max(on, off);
                float pull = wave(0.5F, 0.12F) * up;
                float press = fold * (1 - at(218, 226)) * wave(0.6F, 0.22F);
                right(-0.75F * take - 2.85F * up + pull - 0.9F * fold - 1.15F * glad - 0.25F * look + breath, -0.45F * fold - 0.55F * glad + press, 0.2F * up + 0.5F * look, -0.5F * take - 0.9F * up - 0.35F * fold - 1.1F * glad);
                left(-0.75F * take - 2.85F * up - pull - 0.9F * fold - 1.15F * glad - 0.25F * look + breath, 0.45F * fold + 0.55F * glad - press, -0.2F * up - 0.5F * look, -0.5F * take - 0.9F * up - 0.35F * fold - 1.1F * glad);
                head(0.3F * up + 0.5F * look + 0.35F * fold + 0.1F * glad, 0.45F * look * Mth.sin(age * 0.16F), 0.16F * glad);
                turn(model.body, 0, 0.18F * look * Mth.sin(age * 0.16F), 0);
            }
            case HUG, FAMILY -> {
                float near = at(4, 16);
                right(-1.2F * near + breath, 0.42F, npc ? 0.12F : 0.3F, -0.75F * near);
                left(-1.2F * near + breath, 0.42F, npc ? 0.12F : 0.3F, -0.75F * near);
                head(0.14F * near, (npc ? 0.35F : -0.35F) * near, 0.12F * near);
                turn(model.body, 0, 0, wave(0.06F, 0.025F));
            }
            case HAND_KISS -> {
                float bow = at(12, 32) * (1 - at(54, 70));
                if (npc) {
                    right(-1.25F, 0.15F, 0.02F, -0.15F);
                    left(0, 0, 0.08F, -0.15F);
                    head(0.25F, 0, 0.1F);
                } else {
                    lean(0.75F * bow);
                    right(-1.3F, 0.25F, 0.05F, -0.55F);
                    left(0.3F * bow, 0, 0.35F * bow, -0.5F * bow);
                    head(0.55F * bow, 0, 0);
                }
            }
            case FLOWERS -> {
                float show = at(6, 24);
                if (npc) {
                    right(-1.25F * show, 0.25F, 0.03F, -0.35F * show);
                    left(0.35F, 0.5F, 0, -0.5F);
                    head(0.12F, 0, 0.12F * show);
                } else {
                    float glad = at(36, 50);
                    right(-1.1F * glad, 0.3F, 0.05F, -0.9F * glad);
                    left(-1.1F * glad, 0.3F, 0.05F, -0.9F * glad);
                    head(0.15F, 0, 0.1F * glad);
                }
            }
            case SERENADE -> {
                if (npc) {
                    right(-0.85F, 0.55F, 0, -1.75F);
                    left(-0.85F, 0.55F, 0, -1.75F);
                    head(0.05F, 0, wave(0.1F, 0.14F));
                } else {
                    right(-0.75F + wave(0.52F, 0.16F), 0.6F, 0, -1.0F);
                    left(-1.0F, -0.35F, 0.2F, -1.0F);
                    head(-0.12F, 0, wave(0.1F, 0.1F));
                }
                turn(model.body, 0, 0, wave(0.1F, 0.03F));
            }
            case TWIRL -> {
                float up = at(4, 18) * (1 - at(72, 84));
                right(-2.9F * up, 0.15F, 0.05F, -0.2F);
                left(npc ? -0.2F : 0, 0, npc ? 0.75F * up : 0.1F, -0.2F);
                rightLeg(npc ? -0.35F * up : 0, 0, npc ? 0.6F * up : 0);
                head(npc ? 0 : -0.1F * up, 0, 0);
            }
            case SHOULDER_REST -> {
                sit(breath);
                right(-0.55F, npc ? 0.35F : 0.1F, 0.02F, -0.55F);
                left(-0.55F, npc ? 0.1F : 0.35F, 0.02F, -0.55F);
                head(0.05F + breath, 0, npc ? -0.38F : 0.3F);
                turn(model.body, model.body.xRot, 0, npc ? -0.08F : 0.08F);
            }
            case BATH_RELAX -> {
                // Leaning back, the outer arm along the rim, looking over now and then.
                sit(breath);
                float look = Math.max(0, wave(0.03F, 1)) * 0.5F;
                right(npc ? -0.95F : -0.45F, npc ? -0.12F : 0.3F, npc ? 0.22F : 0.05F, npc ? -0.35F : -0.7F);
                left(npc ? -0.45F : -0.95F, npc ? 0.3F : -0.12F, npc ? 0.05F : 0.22F, npc ? -0.7F : -0.35F);
                head(-0.18F + breath, (npc ? -1 : 1) * look, 0);
            }
            case BATH_SHOULDER -> {
                sit(breath);
                right(-0.6F, npc ? 0.35F : 0.1F, 0.02F, -0.6F);
                left(-0.6F, npc ? 0.1F : 0.35F, 0.02F, -0.6F);
                head(0.05F + breath, 0, npc ? -0.38F : 0.3F);
                turn(model.body, model.body.xRot, 0, npc ? -0.08F : 0.08F);
            }
            case BATH_HAIR -> {
                if (npc) {
                    legs(0, 0.05F, 1.57F);
                    right(-1.45F + wave(0.24F, 0.14F), 0.25F, 0.02F, -0.45F);
                    left(-1.45F - wave(0.21F, 0.14F), 0.25F, 0.02F, -0.45F);
                    head(0.25F, 0, wave(0.1F, 0.05F));
                } else {
                    sit(breath);
                    right(-0.55F, 0.35F, 0.02F, -0.6F);
                    left(-0.55F, 0.35F, 0.02F, -0.6F);
                    head(0.16F + wave(0.24F, 0.03F), 0, wave(0.12F, 0.06F));
                }
            }
            case BATH_SPLASH -> {
                // In turns: one splashes, the other one holds the hands in front of the face.
                sit(breath);
                float time = age % 48 / 24;
                boolean mine = npc == time < 1;
                float t = time % 1;
                float hit = Mth.sin(Mth.clamp((t - 0.15F) / 0.6F, 0, 1) * Mth.PI);
                if (mine) {
                    right(-0.5F - 0.9F * hit, 0.1F, 0.05F, -0.6F + 0.4F * hit);
                    left(-0.5F - 0.9F * hit, 0.1F, 0.05F, -0.6F + 0.4F * hit);
                    head(-0.05F, 0, 0.05F);
                } else {
                    right(-0.6F - 1.0F * hit, 0.35F, 0.02F, -0.7F - 0.7F * hit);
                    left(-0.6F - 1.0F * hit, 0.35F, 0.02F, -0.7F - 0.7F * hit);
                    head(0.1F, 0.35F * hit, 0);
                }
            }
            case DINNER -> {
                sit(breath);
                float bite = Math.max(0, Mth.sin(age * 0.196F)) * (1 - at(180, 195));
                float meet = at(205, 228) * (1 - at(248, 258));
                float drink = at(258, 268) * (1 - at(290, 302));
                left(-0.55F, 0.35F, 0, -0.7F);
                right(-1.0F - 0.55F * bite - 0.45F * meet - 0.8F * drink, 0.35F + 0.2F * bite, 0.02F, -1.15F - 0.55F * bite + 0.9F * meet - 0.6F * drink);
                head(0.08F - 0.3F * drink, 0, 0);
            }
            case FEED_CAKE -> {
                // First the partner feeds the player, then the other way round.
                boolean gives = npc == age < 78;
                float reach = gives ? npc ? at(15, 40) * (1 - at(58, 72)) : at(90, 115) * (1 - at(133, 148)) : 0;
                right(-0.7F - 0.75F * reach, 0.25F, 0.03F, -0.9F + 0.65F * reach);
                left(0, 0, 0.06F, -0.2F);
                float chew = gives ? 0 : npc ? at(122, 126) : at(47, 51) * (1 - at(72, 78));
                head(-0.06F + wave(1.1F, 0.05F) * chew, 0, 0.08F * reach);
            }
            case LOVE_LETTER -> {
                float show = at(8, 28);
                if (npc) {
                    right(-1.3F * show, 0.2F, 0.03F, -0.3F * show);
                    left(-0.9F * show, 0.6F, 0, -1.4F * show);
                    head(0.22F, 0, 0.1F * show);
                } else {
                    float takes = at(40, 54);
                    right(-1.15F * takes, 0.25F, 0.05F, -0.8F * takes);
                    left(-1.15F * takes, 0.25F, 0.05F, -0.8F * takes);
                    head(0.2F * takes, 0, 0);
                }
            }
            case RAIN_DANCE -> {
                float step = Mth.sin(age * 0.42F);
                right(-1.2F + 0.15F * step, -0.15F, 0.25F, -0.35F);
                left(-1.2F - 0.15F * step, -0.15F, 0.25F, -0.35F);
                rightLeg(Math.max(0, step) * -0.75F, 0.05F, Math.max(0, step) * 1.1F);
                leftLeg(Math.max(0, -step) * -0.75F, 0.05F, Math.max(0, -step) * 1.1F);
                turn(model.body, 0.03F, 0, step * 0.05F);
                head(-0.12F, 0, step * 0.1F);
            }
            case CAMPFIRE -> {
                // Both hold their hands to the fire and rub them from time to time.
                sit(breath);
                float rub = Math.max(0, wave(0.04F, 1)) * wave(0.9F, 0.1F);
                right(-1.15F + rub, 0.15F, 0.02F, -0.35F);
                left(-1.15F - rub, 0.15F, 0.02F, -0.35F);
                head(0.1F + breath, 0, npc ? -0.15F : 0.15F);
            }
            case UMBRELLA -> {
                // The partner holds the umbrella in the hand between the two.
                if (npc) {
                    left(-0.95F + breath, -0.1F, 0.1F, -1.35F);
                } else {
                    right(-0.6F + breath, 0.1F, 0.12F, -1.1F);
                }
            }
            case HEART_HANDS -> {
                // Each of the two makes one half of the heart with the arm between them.
                float up = at(6, 22) * (1 - at(74, 86));
                if (npc) {
                    left(-2.85F * up, 0, 0.55F * up, -0.95F * up);
                    right(0.1F, 0, 0.45F * up, -1.1F * up);
                } else {
                    right(-2.85F * up, 0, 0.55F * up, -0.95F * up);
                    left(0.1F, 0, 0.45F * up, -1.1F * up);
                }
                head(0, 0, (npc ? -0.15F : 0.15F) * up);
            }
            case SWEET_WORDS -> {
                if (npc) {
                    right(-0.9F, 0.35F, 0.02F, -0.6F);
                    left(-1.0F, 0.6F, 0, -1.5F);
                    head(0.08F, 0, 0.16F * at(25, 40));
                } else {
                    right(-0.9F, 0.35F, 0.02F, -0.6F);
                    left(-0.9F, 0.35F, 0.02F, -0.6F);
                    head(0.12F, 0, wave(0.1F, 0.06F));
                }
            }
            case RATE_OUTFIT -> {
                // First the player looks and judges, then the partner; the other one shows off.
                boolean judges = npc == age > 48;
                if (judges) {
                    right(-1.0F, 0.55F, 0, -2.0F);
                    left(-0.75F, 0.75F, 0, -1.2F);
                    head(0.15F + wave(0.16F, 0.16F), 0, 0.12F);
                } else {
                    right(0.05F, -0.2F, 0.55F, -1.25F);
                    left(0.05F, -0.2F, 0.55F, -1.25F);
                    turn(model.body, 0, wave(0.16F, 0.2F), 0);
                    head(-0.08F, wave(0.16F, 0.25F), 0);
                }
            }
            case HIGH_FIVE -> {
                float up = at(4, 16) * (1 - at(32, 44));
                float hit = at(16, 22) * (1 - at(23, 29));
                right(-2.75F * up + 0.55F * hit, 0.05F, 0.05F, -0.45F * up + 0.35F * hit);
                head(-0.12F * up, 0, 0);
            }
            case FIST_BUMP -> {
                float back = at(4, 14) * (1 - at(16, 22));
                float out = at(16, 22) * (1 - at(32, 44));
                right(-0.55F * back - 1.45F * out, 0.22F * out, 0.03F, -1.5F * back - 0.1F * out);
                head(0.06F, 0, 0);
            }
            case HANDSHAKE -> {
                float out = at(6, 20) * (1 - at(104, 116));
                float hit = Mth.sin(age * 0.314F);
                // Right, left, both, and a shake at the end.
                boolean second = age > 32 && age < 52;
                boolean both = age >= 52 && age < 76;
                float shake = age >= 76 ? wave(0.6F, 0.14F) : 0.2F * hit;
                right((second ? -0.6F : both ? -2.1F : -1.35F) * out + shake, 0.24F, 0.03F, (second ? -1.0F : -0.2F) * out);
                left((second ? -1.35F : both ? -2.1F : 0) * out + (second ? shake : 0), 0.24F, 0.03F, -0.2F * out);
                head(0.06F, 0, 0);
            }
            case JOKE -> {
                float laugh = at(48, 60) * (1 - at(98, 108));
                if (npc && laugh < 0.5F) {
                    right(-1.0F + wave(0.25F, 0.25F), -0.1F, 0.15F, -0.9F);
                    left(-0.8F - wave(0.25F, 0.25F), -0.1F, 0.15F, -0.9F);
                    head(wave(0.3F, 0.06F), 0, 0.08F);
                } else {
                    lean(0.22F * laugh + Math.abs(wave(0.5F, 0.1F)) * laugh);
                    right(-0.75F * laugh, 0.75F, 0, -1.1F * laugh);
                    left(-0.75F * laugh, 0.75F, 0, -1.1F * laugh);
                    head(-0.3F * laugh, 0, 0);
                }
            }
            case ARM_IN_ARM -> {
                float sway = wave(0.157F, 0.09F);
                if (npc) {
                    left(-0.25F, -0.1F, 1.35F, -0.35F);
                    right(-1.9F + wave(0.157F, 0.25F), 0, 0.35F, -0.4F);
                } else {
                    right(-0.25F, -0.1F, 1.35F, -0.35F);
                    left(-1.9F + wave(0.157F, 0.25F), 0, 0.35F, -0.4F);
                }
                head(-0.1F, 0, sway * 1.5F);
                turn(model.body, 0, 0, sway);
            }
            case HAGGLE -> {
                float deal = at(62, 74) * (1 - at(98, 108));
                float talk = (1 - at(56, 62)) * (npc == (age % 40 < 20) ? 1 : 0.2F);
                right(Mth.lerp(deal, -0.9F * talk + wave(0.3F, 0.2F) * talk, -1.25F + wave(0.6F, 0.1F)), Mth.lerp(deal, -0.1F, 0.26F), 0.05F, Mth.lerp(deal, -0.9F * talk, -0.2F));
                left(-0.5F * talk, 0.1F, 0.1F, -1.0F * talk);
                head(0.05F, (1 - deal) * wave(0.3F, 0.14F) * (npc ? 1 - talk : 0), 0);
            }
            case NEIGHBOUR -> {
                float hello = at(2, 10) * (1 - at(34, 44));
                right(-2.5F * hello, 0, 0.25F * hello + wave(0.5F, 0.25F) * hello, -0.5F * hello);
                float talk = at(44, 54) * (1 - at(98, 108));
                left((-0.7F + wave(0.2F, 0.2F)) * talk, 0, 0.1F, -0.8F * talk);
                head(0.05F, 0, wave(0.12F, 0.06F));
            }
            case PEE, POOP -> toilet(role, breath);
            default -> {
            }
        }
    }

    /** Cross-legged on the ground. */
    /** There and back again, with its top at that time. */
    private float peak(float time, float half) {
        float t = 1 - Math.abs(age - time) / half;
        return t <= 0 ? 0 : t * t * (3 - 2 * t);
    }

    /** Sets up, puts in, stirs or tosses, tastes, and takes everything away. */
    private void cook(int detail, float breath) {
        boolean pot = com.mcatogether.Kitchen.isPot(detail);
        float down = Math.max(peak(com.mcatogether.Kitchen.STOVE, 11), peak(com.mcatogether.Kitchen.STOVE_AWAY, 11));
        float set = pot ? Math.max(peak(com.mcatogether.Kitchen.POT, 9), peak(com.mcatogether.Kitchen.POT_AWAY, 9)) : 0;
        float add = Math.max(peak(com.mcatogether.Kitchen.FIRST, 9), pot ? peak(com.mcatogether.Kitchen.SECOND, 9) : 0);
        float works = at(com.mcatogether.Kitchen.STIR - 6, com.mcatogether.Kitchen.STIR + 4) * (1 - at(com.mcatogether.Kitchen.DONE - 8, com.mcatogether.Kitchen.DONE));
        float round = age * 0.28F;
        float toss = 0;
        if (!pot) {
            float t = (age - com.mcatogether.Kitchen.STIR - 14) % 40 / 12;
            toss = works * (t > 0 && t < 1 ? Mth.sin(t * Mth.PI) : 0);
        }
        // Tastes it in the middle of the work.
        float taste = pot ? peak(160, 16) : 0;
        float stir = works * (1 - taste);
        lean(0.06F + 0.55F * down + 0.14F * set + 0.1F * works);
        rightLeg(-0.45F * down, 0.05F, 0.75F * down);
        leftLeg(-0.25F * down, 0.05F, 0.5F * down);
        float both = Math.max(down, set);
        float rx = -0.55F - 0.35F * both - 0.5F * add - 0.5F * works;
        float elbow = -0.75F + 0.45F * both + 0.35F * add;
        if (pot) {
            right(rx - 0.15F * stir + 0.14F * stir * Mth.cos(round) - 0.35F * taste, 0.2F + 0.16F * stir * Mth.sin(round) + 0.2F * taste, 0.04F, elbow + 0.15F * stir - 0.95F * taste);
        } else {
            right(rx + 0.15F * works - 0.4F * toss, 0.12F, 0.04F, elbow + 0.3F * works - 0.25F * toss);
        }
        left(-0.35F - 0.55F * both - 0.25F * works, 0.25F, 0.05F, -0.6F + 0.3F * both - 0.3F * works);
        head(0.22F + 0.2F * down + 0.12F * works - 0.35F * taste - 0.2F * toss + breath, 0, 0.04F * Mth.sin(age * 0.05F));
    }

    /** On a chair: lays the plate, eats with the fork; two of them raise their glasses in the end. */
    private void table(Stage.Role role, float breath) {
        int eaten = com.mcatogether.Scene.eaten(role.act());
        boolean two = role.act().invites();
        lean(0.05F + breath * 0.5F);
        rightLeg(-1.5F, 0.1F, 1.45F);
        leftLeg(-1.46F, 0.1F, 1.5F);
        float lay = peak(18, 12);
        float eats = at(32, 40) * (1 - at(eaten - 4, eaten + 4));
        float bite = eats * Math.max(0, Mth.sin(age * 0.196F));
        float cut = eats * (1 - bite) * Mth.sin(age * 0.9F) * 0.05F;
        float meet = two ? at(eaten + 30, eaten + 50) * (1 - at(eaten + 58, eaten + 66)) : 0;
        float drink = two ? at(eaten + 66, eaten + 76) * (1 - at(eaten + 98, eaten + 108)) : 0;
        right(-0.75F - 0.25F * lay + cut - 0.8F * bite - 0.6F * meet - 1.05F * drink, 0.3F + 0.15F * bite + 0.1F * drink, 0.03F,
                -0.8F + 0.4F * lay - 0.95F * bite + 0.45F * meet - 0.85F * drink);
        // After the meal a hand on the full belly.
        float full = two ? 0 : at(eaten + 6, eaten + 16);
        left(-0.75F - 0.25F * lay - cut + 0.3F * full, 0.3F + 0.3F * full, 0.03F, -0.8F + 0.4F * lay - 0.5F * full);
        head(0.16F * eats * (1 - bite) + 0.03F - 0.3F * drink - 0.1F * full + 0.02F * Mth.sin(age * 1.2F) * eats, 0, two ? 0.05F * Mth.sin(age * 0.06F) * (1 - eats) : 0);
    }

    private void sit(float breath) {
        lean(0.06F + breath * 0.5F);
        rightLeg(-1.5F, 0.55F, 1.35F);
        leftLeg(-1.42F, 0.55F, 1.45F);
    }

    /** Standing, on the heels or on the toilet, each in several ways; with the pushes and glances of the player in Realistic Life. */
    private void toilet(Stage.Role role, float breath) {
        float sway = wave(0.045F, 0.035F);
        float glance = Mth.sin(age * 0.021F) * Math.max(0, Mth.sin(age * 0.05F)) * 0.45F;
        float strain = strain(role, age);
        int detail = role.show.detail();
        Legs legs = Legs.of(detail);
        lean(toiletLean(role, legs, age));
        rightLeg(legs.rightHip, legs.rightApart, legs.rightKnee);
        leftLeg(legs.leftHip, legs.leftApart, legs.leftKnee);
        switch (com.mcatogether.Toilet.how(detail) * 10 + com.mcatogether.Toilet.pose(detail)) {
            case 0 -> {
                // Hands on the hips.
                right(0.62F + breath, 1.15F - sway, 0, -1.05F);
                left(0.62F - breath, 1.15F + sway, 0, -1.05F);
                turn(model.body, 0, sway, 0);
                head(breath, glance, 0);
            }
            case 1 -> {
                // Legs apart, one hand on the hip, the other arm hangs down.
                turn(model.rightLeg, 0, 0.3F, 0.13F);
                turn(model.leftLeg, 0, -0.3F, -0.13F);
                right(0.04F + breath, 0, 0.14F, -0.16F);
                left(0.62F - breath, 1.15F, 0, -1.05F);
                head(-0.16F + breath, glance * 1.4F, 0.05F);
            }
            case 2 -> {
                // A little in the knees, arms crossed.
                right(-0.78F + breath, 0.55F, 0, -1.25F);
                left(-0.66F + breath, 0.5F, 0, -1.3F);
                head(0.16F + breath, glance * 1.3F, 0);
            }
            case 3 -> {
                // Leaned back with both hands at the small of the back.
                right(0.85F + breath, 0.75F, 0.1F, -0.85F);
                left(0.85F + breath, 0.75F, 0.1F, -0.85F);
                head(-0.4F + breath, glance * 0.5F, 0);
            }
            case 10 -> {
                // Hovers, hands on the knees.
                right(-0.72F + breath, 0.05F, 0.1F, -0.15F);
                left(-0.72F + breath, 0.05F, 0.1F, -0.15F);
                head(-0.3F + breath, glance, 0);
            }
            case 11 -> {
                // Half down, hands folded before the chest.
                right(-0.95F + breath, 0.6F, 0, -1.2F);
                left(-0.95F + breath, 0.6F, 0, -1.2F);
                head(0.05F + breath, glance, 0);
            }
            case 12 -> {
                // Elbows on the knees.
                right(-0.8F + breath, 0.5F, 0, -1.45F);
                left(-0.8F + breath, 0.5F, 0, -1.45F);
                head(0.1F + breath + strain, glance, 0);
            }
            case 13 -> {
                // Arms around the knees, head down.
                right(-1.15F + breath, 0.3F, 0, -0.75F);
                left(-1.1F + breath, 0.35F, 0, -0.8F);
                head(0.38F + breath + strain, glance * 0.4F, 0);
            }
            case 14 -> {
                // Chin in one hand, the other arm across the knees.
                right(-1.3F + breath, 0.35F, 0, -2.0F);
                left(-0.95F + breath, 0.75F, 0, -0.7F);
                head(0.22F + breath + strain, 0.12F + glance * 0.5F, 0.14F);
            }
            case 15 -> {
                // One hand on the ground behind, the other on the knee.
                right(0.55F, -0.1F, 0.38F, -0.05F);
                left(-0.85F + breath, 0.2F, 0.05F, -0.6F);
                head(-0.05F + breath + strain, glance, -0.06F);
            }
            case 20 -> {
                right(0.3F + breath, 0.1F, 0.14F, -0.6F);
                left(0.3F - breath, 0.1F, 0.14F, -0.6F);
                head(0.1F + breath + strain, glance, 0);
            }
            case 21 -> {
                // Chin in both hands.
                right(-1.25F + breath, 0.3F, 0, -2.05F);
                left(-1.25F + breath, 0.3F, 0, -2.05F);
                head(0.12F + breath + strain, glance * 0.3F, 0);
            }
            case 22 -> {
                // Leaned back, arms crossed, one leg stretched.
                right(-0.75F + breath, 0.55F, 0, -1.25F);
                left(-0.64F + breath, 0.5F, 0, -1.3F);
                head(-0.08F + breath + strain, glance * 1.4F, 0);
            }
            default -> {
                // Bent over, both hands on the belly.
                right(-0.35F + breath, 0.6F, 0, -1.25F);
                left(-0.35F + breath, 0.6F, 0, -1.25F);
                head(0.35F + breath + strain, glance * 0.4F, 0);
            }
        }
    }
}
