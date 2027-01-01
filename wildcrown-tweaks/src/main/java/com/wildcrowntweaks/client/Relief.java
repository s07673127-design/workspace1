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
 * The item exactly as it is drawn in the inventory: flat, one pixel thick, every pixel in its place and colour. Only the saw teeth of slanting edges are
 * cut: the edge runs through the middle of every step, so a blade drawn across the picture has one straight, smooth side. It works for the items of every
 * mod that uses ordinary flat item models. Models that are already 3D stay as they are.
 */
public final class Relief extends BakedModelWrapper<BakedModel> {
    private static final Map<BakedModel, BakedModel> CACHE = new IdentityHashMap<>();
    private static final int MOST = 2000;
    private static final int LARGEST_PICTURE = 64;
    /** Half the thickness: the same as that of every flat item of the game. */
    private static final float HALF = 0.5F / 16;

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

    private record Layer(TextureAtlasSprite sprite, int tint, boolean shade, int light) {}

    /** One pixel of one of the pictures. */
    private record Texel(Layer layer, int x, int y) {}

    private static List<BakedQuad> carve(BakedModel model) {
        RandomSource random = RandomSource.create(42);
        List<BakedQuad> flat = new ArrayList<>(model.getQuads(null, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.values()) {
            flat.addAll(model.getQuads(null, side, random, ModelData.EMPTY, null));
        }
        Map<String, Layer> layers = new LinkedHashMap<>();
        for (BakedQuad quad : flat) {
            if (quad.getDirection().getAxis() == Direction.Axis.Z) {
                if (!lies(quad)) {
                    return null;
                }
                layers.computeIfAbsent(quad.getSprite().contents().name() + "#" + quad.getTintIndex(), name -> new Layer(quad.getSprite(), quad.getTintIndex(),
                        quad.isShade(), quad.getVertices()[6]));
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
        Texel[][] picture = new Texel[size][size];
        for (Layer layer : layers.values()) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    if (!layer.sprite.contents().isTransparent(0, x, y)) {
                        picture[y][x] = new Texel(layer, x, y);
                    }
                }
            }
        }
        List<BakedQuad> out = new ArrayList<>();
        new Shape(picture, out).build();
        return out.isEmpty() ? null : List.copyOf(out);
    }

    /**
     * Is this a piece of an ordinary flat item, where every point shows the point of the picture at the same place? Some mods cut the faces into many
     * pieces, so only the places of the corners count.
     */
    private static boolean lies(BakedQuad quad) {
        TextureAtlasSprite sprite = quad.getSprite();
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        float width = sprite.getU1() - sprite.getU0();
        float tall = sprite.getV1() - sprite.getV0();
        for (int i = 0; i < 4; i++) {
            int at = i * stride;
            float u = (Float.intBitsToFloat(data[at + 4]) - sprite.getU0()) / width;
            float v = (Float.intBitsToFloat(data[at + 5]) - sprite.getV0()) / tall;
            float x = Float.intBitsToFloat(data[at]);
            float y = Float.intBitsToFloat(data[at + 1]);
            float z = Float.intBitsToFloat(data[at + 2]);
            if (Math.abs(u - x) > 0.07F || Math.abs(v - (1 - y)) > 0.07F || z < 7.3F / 16 || z > 8.7F / 16) {
                return false;
            }
        }
        return true;
    }

    /** All places are counted in pixels, from the upper left corner of the picture. */
    private static final class Shape {
        private final Texel[][] picture;
        private final int size;
        private final List<BakedQuad> out;

        Shape(Texel[][] picture, List<BakedQuad> out) {
            this.picture = picture;
            this.size = picture.length;
            this.out = out;
        }

        private Texel at(int x, int y) {
            return x < 0 || y < 0 || x >= size || y >= size ? null : picture[y][x];
        }

        void build() {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    if (picture[y][x] != null) {
                        pixel(picture[y][x], x, y);
                    }
                }
            }
            for (int y = 0; y <= size; y++) {
                for (int x = 0; x <= size; x++) {
                    corner(x, y);
                }
            }
        }

        /** A pixel without those of its corners that stick out. */
        private void pixel(Texel texel, int x, int y) {
            List<float[]> points = new ArrayList<>(8);
            point(points, x, y, -1, -1, x + 0.5F, y, x, y + 0.5F);
            point(points, x, y + 1, -1, 1, x, y + 0.5F, x + 0.5F, y + 1);
            point(points, x + 1, y + 1, 1, 1, x + 0.5F, y + 1, x + 1, y + 0.5F);
            point(points, x + 1, y, 1, -1, x + 1, y + 0.5F, x + 0.5F, y);
            faces(texel, points);
        }

        private void point(List<float[]> points, int x, int y, int right, int down, float x0, float y0, float x1, float y1) {
            int ownX = right > 0 ? x - 1 : x;
            int ownY = down > 0 ? y - 1 : y;
            boolean out = at(ownX + right, ownY) == null && at(ownX, ownY + down) == null && at(ownX + right, ownY + down) == null;
            if (out) {
                add(points, x0, y0);
                add(points, x1, y1);
            } else {
                add(points, x, y);
            }
        }

        private static void add(List<float[]> points, float x, float y) {
            for (float[] known : points) {
                if (known[0] == x && known[1] == y) {
                    return;
                }
            }
            points.add(new float[] {x, y});
        }

        /** The edge of the item and the filled notches around one corner of the grid. */
        private void corner(int x, int y) {
            Texel[] around = {at(x - 1, y - 1), at(x, y - 1), at(x, y), at(x - 1, y)};
            // the middle of the line between each of them and the next one
            float[][] middle = {{x, y - 0.5F}, {x + 0.5F, y}, {x, y + 0.5F}, {x - 0.5F, y}};
            float[][] centre = {{x - 0.5F, y - 0.5F}, {x + 0.5F, y - 0.5F}, {x + 0.5F, y + 0.5F}, {x - 0.5F, y + 0.5F}};
            float[] here = {x, y};
            for (int i = 0; i < 4; i++) {
                int next = (i + 1) % 4;
                int last = (i + 3) % 4;
                Texel own = around[i];
                if (own == null) {
                    if (around[next] != null && around[last] != null) {
                        List<float[]> notch = new ArrayList<>(List.of(here, middle[last], middle[i]));
                        faces(around[next], notch);
                        wall(around[next], middle[last], middle[i], centre[i]);
                    }
                } else if (around[next] == null && around[last] == null && around[(i + 2) % 4] == null) {
                    wall(own, middle[last], middle[i], here);
                } else if (around[next] == null && around[last] != null && around[(i + 2) % 4] == null) {
                    wall(own, middle[i], here, centre[next]);
                } else if (around[last] == null && around[next] != null && around[(i + 2) % 4] == null) {
                    wall(own, middle[last], here, centre[last]);
                }
            }
        }

        /** Front and back of a convex piece. */
        private void faces(Texel texel, List<float[]> points) {
            float[] a = points.get(0);
            for (int i = 1; i + 1 < points.size(); i += 2) {
                float[] b = points.get(i);
                float[] c = points.get(i + 1);
                float[] d = i + 2 < points.size() ? points.get(i + 2) : c;
                quad(texel, new Vector3f(0, 0, 1), Direction.SOUTH, place(a, HALF), place(b, HALF), place(c, HALF), place(d, HALF));
                quad(texel, new Vector3f(0, 0, -1), Direction.NORTH, place(a, -HALF), place(b, -HALF), place(c, -HALF), place(d, -HALF));
            }
        }

        /** A piece of the side between two points. {@code outside} is any point in front of it. */
        private void wall(Texel texel, float[] from, float[] to, float[] outside) {
            Vector3f normal = new Vector3f(to[1] - from[1], to[0] - from[0], 0).normalize();
            Vector3f away = place(outside, 0).sub(place(from, 0));
            if (normal.dot(away) < 0) {
                normal.negate();
            }
            Direction side = Direction.getNearest(normal.x, normal.y, normal.z);
            quad(texel, normal, side, place(from, HALF), place(from, -HALF), place(to, -HALF), place(to, HALF));
        }

        /** Four corners in the colour of one pixel, turned so that they are seen from where the normal points. */
        private void quad(Texel texel, Vector3f normal, Direction side, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
            boolean turned = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).dot(normal) < 0;
            Vector3f[] p = turned ? new Vector3f[] {d, c, b, a} : new Vector3f[] {a, b, c, d};
            int packed = (Math.round(normal.x * 127) & 255) | (Math.round(normal.y * 127) & 255) << 8 | (Math.round(normal.z * 127) & 255) << 16;
            TextureAtlasSprite sprite = texel.layer.sprite;
            int[] data = new int[32];
            for (int i = 0; i < 4; i++) {
                // well inside the pixel, so that no neighbour shines through
                float u = texel.x + (i < 2 ? 0.25F : 0.75F);
                float v = texel.y + (i == 0 || i == 3 ? 0.25F : 0.75F);
                int at = i * 8;
                data[at] = Float.floatToRawIntBits(p[i].x);
                data[at + 1] = Float.floatToRawIntBits(p[i].y);
                data[at + 2] = Float.floatToRawIntBits(p[i].z);
                data[at + 3] = -1;
                data[at + 4] = Float.floatToRawIntBits(sprite.getU(u * 16 / size));
                data[at + 5] = Float.floatToRawIntBits(sprite.getV(v * 16 / size));
                data[at + 6] = texel.layer.light;
                data[at + 7] = packed;
            }
            out.add(new BakedQuad(data, texel.layer.tint, side, sprite, texel.layer.shade));
        }

        private Vector3f place(float[] point, float height) {
            return new Vector3f(point[0] / size, 1 - point[1] / size, 0.5F + height);
        }
    }
}
