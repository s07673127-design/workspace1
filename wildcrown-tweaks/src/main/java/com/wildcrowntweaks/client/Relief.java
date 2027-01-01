package com.wildcrowntweaks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Vector3f;

/**
 * A flat item with a real shape: thin at the rim, thick in the middle. The shape comes from the picture of the item, so it works for the items of
 * every mod that uses ordinary flat item models. Models that are already 3D stay as they are.
 */
public final class Relief extends BakedModelWrapper<BakedModel> {
    private static final Map<BakedModel, BakedModel> CACHE = new IdentityHashMap<>();
    private static final int MOST = 2000;
    private static final int LARGEST_PICTURE = 64;
    /** Half the thickness in pixels of a 16x16 picture: at the rim, one pixel further in, in the middle. */
    private static final float[] STEPS = {0.3F, 0.7F, 1.05F};

    private final List<BakedQuad> shape;

    private Relief(BakedModel flat, List<BakedQuad> shape) {
        super(flat);
        this.shape = shape;
    }

    /** Only the render thread calls this. */
    public static BakedModel of(BakedModel model) {
        if (model instanceof Relief || model.isGui3d() || model.isCustomRenderer()) {
            return model;
        }
        BakedModel known = CACHE.get(model);
        if (known == null) {
            if (CACHE.size() >= MOST) {
                CACHE.clear();
            }
            List<BakedQuad> shape = carve(model);
            known = shape == null ? model : new Relief(model, shape);
            CACHE.put(model, known);
        }
        return known;
    }

    public static void forget() {
        CACHE.clear();
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
        BakedModel model = originalModel.applyTransform(context, pose, left);
        return model == originalModel ? this : of(model);
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        List<BakedModel> passes = originalModel.getRenderPasses(stack, fabulous);
        if (passes.size() == 1 && passes.get(0) == originalModel) {
            return List.of(this);
        }
        return passes.stream().map(Relief::of).toList();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? shape : List.of();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        return side == null ? shape : List.of();
    }

    private record Layer(TextureAtlasSprite sprite, int tint, boolean shade, int light, float[][] corners) {}

    private static List<BakedQuad> carve(BakedModel model) {
        RandomSource random = RandomSource.create(42);
        List<BakedQuad> flat = new ArrayList<>(model.getQuads(null, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.values()) {
            flat.addAll(model.getQuads(null, side, random, ModelData.EMPTY, null));
        }
        Map<String, Layer> layers = new LinkedHashMap<>();
        for (BakedQuad quad : flat) {
            if (quad.getDirection() == Direction.SOUTH) {
                Layer layer = face(quad);
                if (layer == null) {
                    return null;
                }
                layers.putIfAbsent(quad.getSprite().contents().name() + "#" + quad.getTintIndex(), layer);
            } else if (quad.getDirection() == Direction.NORTH && face(quad) == null) {
                return null;
            }
        }
        if (layers.isEmpty()) {
            return null;
        }
        int size = 0;
        for (Layer layer : layers.values()) {
            int width = layer.sprite.contents().width();
            if (width != layer.sprite.contents().height() || width > LARGEST_PICTURE || size != 0 && width != size) {
                return null;
            }
            size = width;
        }
        boolean[][] solid = new boolean[size][size];
        for (Layer layer : layers.values()) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    solid[y][x] |= opaque(layer.sprite, x, y);
                }
            }
        }
        float[][] height = heights(solid, size);
        List<BakedQuad> out = new ArrayList<>();
        for (Layer layer : layers.values()) {
            build(layer, height, size, out);
        }
        return out.isEmpty() ? null : List.copyOf(out);
    }

    private static boolean opaque(TextureAtlasSprite sprite, int x, int y) {
        return !sprite.contents().isTransparent(0, x, y);
    }

    /** The front or the back of a flat item: one square that shows the whole picture. Returns the corners for the picture's (0,0), (1,0) and (0,1). */
    private static Layer face(BakedQuad quad) {
        TextureAtlasSprite sprite = quad.getSprite();
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        float[][] corners = new float[3][];
        float width = sprite.getU1() - sprite.getU0();
        float tall = sprite.getV1() - sprite.getV0();
        int seen = 0;
        for (int i = 0; i < 4; i++) {
            int at = i * stride;
            float u = (Float.intBitsToFloat(data[at + 4]) - sprite.getU0()) / width;
            float v = (Float.intBitsToFloat(data[at + 5]) - sprite.getV0()) / tall;
            boolean right = u > 0.5F;
            boolean low = v > 0.5F;
            if (Math.abs(u - (right ? 1 : 0)) > 0.06F || Math.abs(v - (low ? 1 : 0)) > 0.06F) {
                return null;
            }
            seen |= 1 << (right ? 1 : 0) + (low ? 2 : 0);
            int corner = right ? low ? -1 : 1 : low ? 2 : 0;
            if (corner >= 0) {
                corners[corner] = new float[] {Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2])};
            }
        }
        return seen == 15 ? new Layer(sprite, quad.getTintIndex(), quad.isShade(), data[6], corners) : null;
    }

    private static float[][] heights(boolean[][] solid, int size) {
        float[][] height = new float[size][size];
        float pixel = 16.0F / size;
        int reach = Math.max(1, Math.round(STEPS.length / pixel));
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (solid[y][x]) {
                    int inside = 1;
                    while (inside < reach && filled(solid, size, x, y, inside)) {
                        inside++;
                    }
                    int step = Math.min(STEPS.length - 1, (int) ((inside - 1) * pixel + 0.001F));
                    height[y][x] = STEPS[step] / 16;
                }
            }
        }
        return height;
    }

    private static boolean filled(boolean[][] solid, int size, int x, int y, int distance) {
        for (int d = -distance; d <= distance; d++) {
            int other = distance - Math.abs(d);
            if (!at(solid, size, x + d, y + other) || !at(solid, size, x + d, y - other)) {
                return false;
            }
        }
        return true;
    }

    private static boolean at(boolean[][] solid, int size, int x, int y) {
        return x >= 0 && y >= 0 && x < size && y < size && solid[y][x];
    }

    private static void build(Layer layer, float[][] height, int size, List<BakedQuad> out) {
        Vector3f origin = new Vector3f(layer.corners[0]);
        Vector3f across = new Vector3f(layer.corners[1]).sub(origin).div(size);
        Vector3f down = new Vector3f(layer.corners[2]).sub(origin).div(size);
        Vector3f front = new Vector3f(down).cross(across).normalize();
        // the middle of the item lies half a pixel behind its front
        origin.sub(new Vector3f(front).mul(0.5F / 16));
        Shape shape = new Shape(layer, size, origin, across, down, front, out);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; ) {
                int end = x + 1;
                if (opaque(layer.sprite, x, y)) {
                    while (end < size && opaque(layer.sprite, end, y) && height[y][end] == height[y][x]) {
                        end++;
                    }
                    float h = height[y][x];
                    shape.quad(x, y, h, x, y + 1, h, end, y + 1, h, end, y, h, x, y, end, y + 1, Direction.SOUTH);
                    shape.quad(end, y, -h, end, y + 1, -h, x, y + 1, -h, x, y, -h, end, y, x, y + 1, Direction.NORTH);
                }
                x = end;
            }
        }
        for (int line = 0; line < size; line++) {
            for (int side = 0; side < 4; side++) {
                walls(layer, height, size, line, side, shape);
            }
        }
    }

    /** The steps between two heights. Neighbours of the same kind become one long wall. */
    private static void walls(Layer layer, float[][] height, int size, int line, int side, Shape shape) {
        boolean upright = side >= 2;
        int away = side % 2 == 0 ? -1 : 1;
        for (int i = 0; i < size; ) {
            int x = upright ? line : i;
            int y = upright ? i : line;
            float low = neighbour(height, size, upright ? x + away : x, upright ? y : y + away);
            int end = i + 1;
            if (opaque(layer.sprite, x, y) && height[y][x] > low) {
                float high = height[y][x];
                while (end < size) {
                    int nx = upright ? line : end;
                    int ny = upright ? end : line;
                    if (!opaque(layer.sprite, nx, ny) || height[ny][nx] != high || neighbour(height, size, upright ? nx + away : nx, upright ? ny : ny + away) != low) {
                        break;
                    }
                    end++;
                }
                shape.wall(upright, away, line, i, end, low, high);
                if (low > 0) {
                    shape.wall(upright, away, line, i, end, -high, -low);
                }
            }
            i = end;
        }
    }

    private static float neighbour(float[][] height, int size, int x, int y) {
        return x < 0 || y < 0 || x >= size || y >= size ? 0 : height[y][x];
    }

    private record Shape(Layer layer, int size, Vector3f origin, Vector3f across, Vector3f down, Vector3f front, List<BakedQuad> out) {
        void wall(boolean upright, int away, int line, int from, int to, float low, float high) {
            float back = low == 0 ? -high : low;
            int edge = away > 0 ? line + 1 : line;
            if (upright) {
                if (away > 0) {
                    quad(edge, from, high, edge, to, high, edge, to, back, edge, from, back, line, from, line + 1, to, Direction.EAST);
                } else {
                    quad(edge, from, back, edge, to, back, edge, to, high, edge, from, high, line, from, line + 1, to, Direction.WEST);
                }
            } else if (away > 0) {
                quad(from, edge, high, from, edge, back, to, edge, back, to, edge, high, from, line, to, line + 1, Direction.DOWN);
            } else {
                quad(from, edge, back, from, edge, high, to, edge, high, to, edge, back, from, line, to, line + 1, Direction.UP);
            }
        }

        /** Four corners as picture x, picture y and height, then the part of the picture from (u0,v0) to (u1,v1). */
        void quad(float x0, float y0, float h0, float x1, float y1, float h1, float x2, float y2, float h2, float x3, float y3, float h3,
                  float u0, float v0, float u1, float v1, Direction side) {
            Vector3f[] p = {point(x0, y0, h0), point(x1, y1, h1), point(x2, y2, h2), point(x3, y3, h3)};
            Vector3f n = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[0])).normalize();
            int normal = (Math.round(n.x * 127) & 255) | (Math.round(n.y * 127) & 255) << 8 | (Math.round(n.z * 127) & 255) << 16;
            int[] data = new int[32];
            for (int i = 0; i < 4; i++) {
                float u = i < 2 ? u0 : u1;
                float v = i == 0 || i == 3 ? v0 : v1;
                // a hair inside the pixel, so that no neighbour shines through
                u += (u == Math.min(u0, u1) ? 1 : -1) * 0.02F;
                v += (v == Math.min(v0, v1) ? 1 : -1) * 0.02F;
                int at = i * 8;
                data[at] = Float.floatToRawIntBits(p[i].x);
                data[at + 1] = Float.floatToRawIntBits(p[i].y);
                data[at + 2] = Float.floatToRawIntBits(p[i].z);
                data[at + 3] = -1;
                data[at + 4] = Float.floatToRawIntBits(layer.sprite.getU(u * 16 / size));
                data[at + 5] = Float.floatToRawIntBits(layer.sprite.getV(v * 16 / size));
                data[at + 6] = layer.light;
                data[at + 7] = normal;
            }
            out.add(new BakedQuad(data, layer.tint, side, layer.sprite, layer.shade));
        }

        private Vector3f point(float x, float y, float h) {
            return new Vector3f(origin).add(new Vector3f(across).mul(x)).add(new Vector3f(down).mul(y)).add(new Vector3f(front).mul(h));
        }
    }
}
