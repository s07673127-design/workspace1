package com.modpackoptimizer.fix;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Draws its cubes one by one. Oculus and Embeddium replace the drawing of an ordinary part by a fast one that knows a
 * cube only by its size, so that the sides which a resource pack leaves out or paints differently come out wrong.
 */
public final class PlainPart extends ModelPart {
    PlainPart(List<Cube> cubes, Map<String, ModelPart> children) {
        super(cubes, children);
    }

    static PlainPart empty() {
        return new PlainPart(List.of(), Map.of());
    }

    static PlainPart copy(ModelPart part) {
        Map<String, ModelPart> children = new HashMap<>();
        part.children.forEach((name, child) -> children.put(name, copy(child)));
        PlainPart copy = new PlainPart(part.cubes, children);
        copy.setInitialPose(part.getInitialPose());
        copy.resetPose();
        copy.xScale = part.xScale;
        copy.yScale = part.yScale;
        copy.zScale = part.zScale;
        copy.visible = part.visible;
        copy.skipDraw = part.skipDraw;
        return copy;
    }

    @Override
    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        if (!visible || cubes.isEmpty() && children.isEmpty()) {
            return;
        }
        stack.pushPose();
        translateAndRotate(stack);
        if (!skipDraw) {
            for (Cube cube : cubes) {
                cube.compile(stack.last(), buffer, light, overlay, red, green, blue, alpha);
            }
        }
        for (ModelPart child : children.values()) {
            child.render(stack, buffer, light, overlay, red, green, blue, alpha);
        }
        stack.popPose();
    }
}
