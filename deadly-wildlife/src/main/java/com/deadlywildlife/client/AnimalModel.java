package com.deadlywildlife.client;

import com.deadlywildlife.Species;
import com.deadlywildlife.entity.DeadlyAnimal;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** One model class for all body plans: it moves whatever parts a model has, by their names. */
public final class AnimalModel extends HierarchicalModel<DeadlyAnimal> {
    private static final float PI = Mth.PI;
    private final ModelPart root;
    private final Species species;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final List<Leg> legs = new ArrayList<>();
    private final List<ModelPart> chain = new ArrayList<>();
    private final List<ModelPart> tail = new ArrayList<>();
    private final List<Limb> tentacles = new ArrayList<>();
    private final boolean snake;
    private final boolean fish;

    private record Leg(ModelPart part, ModelPart lower, boolean left, int row) {
    }

    private record Limb(ModelPart part, int index, int segment) {
    }

    public AnimalModel(ModelPart root, Species species) {
        super(species.clear ? RenderType::entityTranslucent : RenderType::entityCutoutNoCull);
        this.root = root;
        this.species = species;
        collect(root);
        snake = species.shape.equals("snake");
        fish = species.shape.equals("shark") || species.shape.equals("seal");
        for (int i = 9; i >= 0; i--) {
            add(chain, "front" + i);
        }
        add(chain, "mid");
        for (int i = 0; i < 12; i++) {
            add(chain, "back" + i);
            add(tail, "tail" + i);
        }
        parts.forEach((name, part) -> {
            if (name.startsWith("leg_") || name.startsWith("cleg_")) {
                String side = name.substring(name.indexOf('_') + 1);
                legs.add(new Leg(part, parts.get("shin_" + side), side.startsWith("l"), side.length() > 1 ? Integer.parseInt(side.substring(1)) : 0));
            } else if (name.matches("arm\\d+_\\d+")) {
                String[] numbers = name.substring(3).split("_");
                tentacles.add(new Limb(part, Integer.parseInt(numbers[0]), Integer.parseInt(numbers[1])));
            }
        });
    }

    private void add(List<ModelPart> list, String name) {
        if (parts.containsKey(name)) {
            list.add(parts.get(name));
        }
    }

    private void collect(ModelPart part) {
        // Names are unique within a model, but ModelPart does not tell the names of its children; the loader below remembers them.
        for (String name : names(species.id)) {
            ModelPart found = find(part, path(species.id, name));
            parts.put(name, found);
        }
    }

    private static ModelPart find(ModelPart from, List<String> path) {
        ModelPart part = from;
        for (String step : path) {
            part = part.getChild(step);
        }
        return part;
    }

    // Loading

    private static final Map<String, Map<String, String>> PARENTS = new HashMap<>();

    private static Iterable<String> names(String id) {
        return PARENTS.get(id).keySet();
    }

    private static List<String> path(String id, String name) {
        List<String> path = new ArrayList<>();
        for (String step = name; !step.isEmpty(); step = PARENTS.get(id).get(step)) {
            path.add(0, step);
        }
        return path;
    }

    public static LayerDefinition load(Species species) {
        JsonObject json;
        try (Reader reader = new InputStreamReader(AnimalModel.class.getResourceAsStream("/assets/deadlywildlife/models/entity/" + species.id + ".json"), StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException("The model of " + species.id + " cannot be read", e);
        }
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        Map<String, String> parents = new HashMap<>();
        made.put("", mesh.getRoot());
        for (JsonElement element : json.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            CubeListBuilder cubes = CubeListBuilder.create();
            for (JsonElement each : part.getAsJsonArray("cubes")) {
                JsonObject cube = each.getAsJsonObject();
                JsonArray uv = cube.getAsJsonArray("uv");
                cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(at(cube, "origin", 0), at(cube, "origin", 1), at(cube, "origin", 2),
                        at(cube, "size", 0), at(cube, "size", 1), at(cube, "size", 2), new CubeDeformation(cube.get("grow").getAsFloat()));
            }
            String name = part.get("name").getAsString();
            String parent = part.get("parent").getAsString();
            made.put(name, made.get(parent).addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(at(part, "pivot", 0), at(part, "pivot", 1), at(part, "pivot", 2),
                    at(part, "rotation", 0), at(part, "rotation", 1), at(part, "rotation", 2))));
            parents.put(name, parent);
        }
        synchronized (PARENTS) {
            PARENTS.put(species.id, parents);
        }
        JsonArray size = json.getAsJsonArray("texture");
        return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
    }

    private static float at(JsonObject object, String key, int index) {
        return object.getAsJsonArray(key).get(index).getAsFloat();
    }

    // Moving

    private ModelPart get(String name) {
        return parts.get(name);
    }

    private void turn(String name, float x, float y, float z) {
        ModelPart part = parts.get(name);
        if (part != null) {
            part.xRot += x;
            part.yRot += y;
            part.zRot += z;
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(DeadlyAnimal animal, float walk, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - animal.tickCount;
        float threat = animal.pose(DeadlyAnimal.THREAT, partial);
        float hidden = animal.pose(DeadlyAnimal.HIDDEN, partial);
        float hold = animal.pose(DeadlyAnimal.HOLD, partial);
        float sneak = animal.pose(DeadlyAnimal.SNEAK, partial);
        float charge = animal.pose(DeadlyAnimal.CHARGE, partial);
        float bite = Mth.sin(attackTime * PI);
        amount = Math.min(1, amount);
        float t = age + animal.getId() % 97 * 7;

        if (snake) {
            snake(t, walk, amount, threat, hidden, hold, bite, yaw, pitch);
            return;
        }
        turn("head", pitch * Mth.DEG_TO_RAD * .8F + charge * .55F + sneak * .1F, yaw * Mth.DEG_TO_RAD * .8F, 0);
        turn("jaw", bite * .7F + threat * (.35F + .08F * Mth.sin(t * .5F)) + hold * (.25F + .1F * Mth.sin(t * .9F)), 0, 0);
        turn("beak", bite * .3F, 0, 0);
        for (int i = 0; i < tail.size(); i++) {
            float wave = Mth.cos(t * .09F + walk * .4F - i * .5F) * (.05F + .14F * amount);
            tail.get(i).yRot += wave * (fish ? 1.6F : 1);
        }
        switch (species.shape) {
            case "arachnid" -> arachnid(t, walk, amount, threat, hidden, bite);
            case "insect", "centipede" -> insect(animal, t, walk, amount, threat, bite);
            case "frog" -> frog(animal, walk, amount, t);
            case "eagle" -> eagle(animal, t, walk, amount, bite);
            case "octopus", "squid", "man_o_war", "cone_snail" -> soft(t, amount, threat, bite);
            case "shark", "seal" -> swimmer(t, walk, amount, bite);
            default -> beast(t, walk, amount, threat, sneak, bite, hidden);
        }
        if (hold > 0 && species.has("death_roll") && animal.isInWater()) {
            root.zRot = t * .55F * hold;
            root.y = 20 - 20 * Mth.cos(root.zRot);
            root.x = 20 * Mth.sin(root.zRot);
        }
    }

    private void snake(float t, float walk, float amount, float threat, float hidden, float hold, float bite, float yaw, float pitch) {
        int n = chain.size();
        int front = 0;
        while (front < n && chain.get(front) != get("mid")) {
            front++;
        }
        float strength = .16F + .24F * amount;
        // Lying in wait or threatening it curls up, around a victim even tighter.
        float curl = Math.max(hidden * .55F, Math.max(threat * .4F, hold * .75F));
        for (int i = 0; i < n; i++) {
            int away = i - front;
            float wave = Mth.sin(walk * .9F + t * .03F - i * .95F) * strength * (1 - curl * .8F);
            chain.get(i).yRot += away == 0 ? wave * .4F : wave + (away < 0 ? -curl * .5F : curl);
        }
        float rear = species.has("raise") ? threat : threat * .35F;
        rear = Math.min(1.2F, rear + bite * .25F);
        if (rear > 0) {
            // Lifts the front third: first segment up, the next ones straighten again so that the head looks ahead.
            for (int i = front - 1; i >= 0; i--) {
                chain.get(i).xRot += i == front - 1 ? -rear * 1.05F : i == 0 ? rear * .55F : 0;
                chain.get(i).yRot *= 1 - rear * .7F;
            }
            turn("head", rear * .5F, 0, 0);
        }
        for (int i = 0; i < front; i++) {
            ModelPart hood = get("hood" + i);
            if (hood != null) {
                hood.xScale = .45F + .7F * Math.min(1, rear);
            }
        }
        turn("head", pitch * Mth.DEG_TO_RAD * .5F, Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD * .7F, 0);
        turn("jaw", bite * 1.1F + threat * .15F + hold * .5F, 0, 0);
        ModelPart tongue = get("tongue");
        if (tongue != null) {
            tongue.visible = Mth.sin(t * .11F) > .55F && bite < .1F;
            tongue.xRot += Mth.sin(t * 1.6F) * .35F;
        }
    }

    private void legs(float walk, float amount, float speed, float swing, float lift) {
        for (Leg leg : legs) {
            // Neighbouring legs and the two sides step in turn.
            float phase = walk * speed + ((leg.row + (leg.left ? 0 : 1)) % 2 == 0 ? 0 : PI) + leg.row * .35F;
            float side = leg.left ? 1 : -1;
            leg.part.yRot += Mth.cos(phase) * swing * amount;
            leg.part.zRot -= Math.max(0, Mth.sin(phase)) * lift * amount * side;
        }
    }

    private void arachnid(float t, float walk, float amount, float threat, float hidden, float bite) {
        legs(walk, amount, 1.6F, .5F, .45F);
        turn("abdomen", Mth.sin(t * .08F) * .02F, 0, 0);
        turn("fang_l", -bite * .8F - threat * .5F, 0, 0);
        turn("fang_r", -bite * .8F - threat * .5F, 0, 0);
        float palps = Mth.sin(t * .3F) * .08F;
        turn("palp_l", palps, 0, 0);
        turn("palp_r", -palps, 0, 0);
        boolean scorpion = !tail.isEmpty();
        turn("arm_l", 0, (threat * .5F + bite * .4F) * (scorpion ? 1 : 0), 0);
        turn("arm_r", 0, -(threat * .5F + bite * .4F) * (scorpion ? 1 : 0), 0);
        for (String side : new String[] {"l", "r"}) {
            turn("finger_" + side, 0, (side.equals("l") ? 1 : -1) * threat * (.3F + .2F * Mth.sin(t * .4F)), 0);
        }
        for (int i = 0; i < tail.size(); i++) {
            tail.get(i).xRot += (bite * .28F - threat * .06F) * (i > 0 ? 1 : .5F) + Mth.sin(t * .1F) * .01F;
        }
        if (!scorpion && threat > 0) {
            // Leans back and lifts the front legs, as wandering spiders and funnel-webs do.
            for (Leg leg : legs) {
                if (leg.row == 0) {
                    leg.part.zRot -= threat * 1.0F * (leg.left ? 1 : -1);
                }
            }
        }
        if (hidden > 0) {
            root.y = hidden * (species.has("buries") ? species.height * 9 / species.scale * .6F : 1);
        }
    }

    private void insect(DeadlyAnimal animal, float t, float walk, float amount, float threat, float bite) {
        if (species.flies() && animal.isFlying()) {
            for (Leg leg : legs) {
                leg.part.zRot += (leg.left ? 1 : -1) * .35F;
            }
        } else {
            legs(walk, amount, 1.8F, .45F, .3F);
        }
        for (String side : new String[] {"l", "r"}) {
            float s = side.equals("l") ? 1 : -1;
            for (int i = 0; i < 2; i++) {
                if (species.flies() && animal.isFlying()) {
                    turn("wing_" + side + i, 0, 0, s * Mth.sin(t * 2.4F + i * .4F) * .75F);
                }
            }
            turn("antenna_" + side, Mth.sin(t * .23F + s) * .15F, Mth.cos(t * .17F + s) * .15F, 0);
            turn("fang_" + side, 0, s * (bite * .5F + threat * .4F), 0);
            turn("cerci_" + side, Mth.sin(t * .1F) * .06F, 0, 0);
        }
        turn("abdomen", (species.flies() ? bite * -1.0F : 0) + Mth.sin(t * .2F) * .04F, 0, 0);
        for (int i = 0; i < chain.size(); i++) {
            chain.get(i).yRot += Mth.sin(walk * .8F - i * .7F) * (.05F + .15F * amount);
        }
    }

    private void frog(DeadlyAnimal animal, float walk, float amount, float t) {
        boolean air = !animal.onGround() && !animal.isInWater();
        for (String side : new String[] {"l", "r"}) {
            turn("thigh_" + side, air ? 1.0F : Mth.cos(walk) * .5F * amount, 0, 0);
            turn("shin_" + side, air ? .5F : 0, 0, 0);
            turn("arm_" + side, air ? -.7F : -Mth.cos(walk) * .5F * amount, 0, 0);
        }
        ModelPart body = get("body");
        if (body != null) {
            body.yScale = 1 + Math.max(0, Mth.sin(t * .35F)) * .025F;
        }
    }

    private void beast(float t, float walk, float amount, float threat, float sneak, float bite, float hidden) {
        boolean sprawled = species.shape.equals("lizard");
        for (Leg leg : legs) {
            boolean back = leg.row > 0;
            float phase = walk * .75F + (back == leg.left ? 0 : PI);
            if (sprawled) {
                leg.part.yRot += Mth.cos(phase) * .55F * amount;
            } else {
                leg.part.xRot += Mth.cos(phase) * 1.0F * amount;
                if (leg.lower != null) {
                    leg.lower.xRot += Math.max(0, Mth.sin(phase)) * .7F * amount * (back ? 1 : -1);
                }
            }
        }
        turn("neck", threat * -.08F, 0, 0);
        float ears = threat * .5F + sneak * .2F;
        turn("ear_l", -ears, 0, 0);
        turn("ear_r", -ears, 0, 0);
        turn("tongue", 0, 0, Mth.sin(t * .4F) * .2F);
        if (sprawled) {
            for (int i = 0; i < tail.size(); i++) {
                tail.get(i).yRot += bite * (species.has("tail_whip") ? .5F : 0);
            }
            root.y = hidden * 1.5F;
            return;
        }
        if (sneak > 0) {
            // Belly low, legs bent.
            root.y = sneak * 3;
            for (Leg leg : legs) {
                leg.part.xRot += sneak * (leg.row > 0 ? -.45F : .45F);
                leg.part.yScale = 1 - sneak * .22F;
            }
        }
        if (threat > 0 && species.has("stands")) {
            // The bear rears up on its hind legs.
            root.xRot = -threat * 1.05F;
            root.z = threat * 13;
            root.y = threat * 1.5F;
            turn("head", threat * .8F, 0, 0);
            turn("neck", threat * .3F, 0, 0);
            for (Leg leg : legs) {
                leg.part.xRot += leg.row > 0 ? threat * 1.05F : -threat * .35F + bite * -.8F;
            }
        } else {
            root.xRot = bite * -.06F;
        }
    }

    private void eagle(DeadlyAnimal animal, float t, float walk, float amount, float bite) {
        boolean flying = animal.isFlying();
        boolean dives = animal.getDeltaMovement().y < -.08;
        for (String side : new String[] {"l", "r"}) {
            float s = side.equals("l") ? 1 : -1;
            if (flying) {
                float beat = dives ? .25F : Mth.sin(t * .42F) * .65F;
                turn("wing_" + side, 0, dives ? s * -.5F : 0, -s * beat);
                turn("tip_" + side, 0, dives ? s * -.6F : 0, -s * (dives ? 0 : Mth.sin(t * .42F - .8F) * .5F));
                turn("thigh_" + side, dives || bite > 0 ? -.9F : .9F, 0, 0);
            } else {
                // Folded against the body.
                turn("wing_" + side, 0, -s * 1.35F, s * .25F);
                turn("tip_" + side, 0, -s * .15F, 0);
                turn("thigh_" + side, Mth.cos(walk * .9F + (s > 0 ? 0 : PI)) * .8F * amount, 0, 0);
            }
            turn("crest_" + side, bite * -.4F, 0, 0);
        }
    }

    private void soft(float t, float amount, float threat, float bite) {
        float pulse = Mth.sin(t * .16F);
        for (Limb limb : tentacles) {
            float wave = Mth.sin(t * .13F + limb.index * 1.3F - limb.segment * .8F);
            limb.part.xRot += wave * .1F + (limb.segment == 0 ? pulse * .1F * (1 + amount) : pulse * .08F) + bite * .15F;
            limb.part.zRot += Mth.cos(t * .11F + limb.index - limb.segment * .7F) * .07F + threat * .1F;
        }
        ModelPart mantle = get("mantle");
        if (mantle != null) {
            mantle.xScale = 1 + pulse * .04F;
            mantle.zScale = species.shape.equals("octopus") ? 1 + pulse * .04F : 1;
        }
        turn("fin_l", 0, 0, pulse * .3F);
        turn("fin_r", 0, 0, -pulse * .3F);
        turn("siphon", Mth.sin(t * .07F) * .15F - bite * .3F, Mth.cos(t * .05F) * .2F, 0);
        turn("feeler_l", 0, Mth.sin(t * .09F) * .15F, 0);
        turn("feeler_r", 0, -Mth.sin(t * .09F) * .15F, 0);
    }

    private void swimmer(float t, float walk, float amount, float bite) {
        float beat = Mth.sin(t * (.12F + .16F * amount)) * (.12F + .2F * amount);
        if (species.shape.equals("shark")) {
            turn("caudal", 0, beat * 1.4F, 0);
            turn("body", 0, -beat * .25F, 0);
        } else {
            turn("fluke_l", beat, 0, 0);
            turn("fluke_r", beat, 0, 0);
        }
        for (String side : new String[] {"l", "r"}) {
            float s = side.equals("l") ? 1 : -1;
            turn("flipper_" + side, 0, 0, s * Mth.sin(t * .1F) * .12F + s * amount * .1F);
            turn("fin_" + side, 0, 0, s * Mth.sin(t * .1F) * .06F);
        }
        turn("head", bite * -.3F, 0, 0);
    }
}
