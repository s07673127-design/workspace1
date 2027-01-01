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
 * A flat item with a real shape, built like a torch: straight bars with smooth sides. Tools are drawn across the corners of their picture, which makes
 * stairs of their edges; here they are read along their handle, so blades and handles become straight. The dark outline of the drawing stays on the front, but not on the sides. The shape comes from the picture of the item, so it works for the items of
 * every mod that uses ordinary flat item models. Models that are already 3D stay as they are.
 */
public final class Relief extends BakedModelWrapper<BakedModel> {
    private static final Map<BakedModel, BakedModel> CACHE = new IdentityHashMap<>();
    private static final int MOST = 2000;
    private static final int LARGEST_PICTURE = 64;
    private static final int LARGEST_TOOL = 32;
    /** Half the thickness in pixels of a 16x16 picture, from the rim to the middle. */
    private static final float[] ROUND = {0.55F, 1.0F, 1.4F, 1.7F};
    private static final float[] BLADE = {0.45F, 0.8F, 1.1F};
    /** Handles and other narrow parts are square bars, like a torch. */
    private static final float BAR = 0.95F;
    /** A rim that is darker than this part of the colour next to it is only the outline of the drawing. */
    private static final float OUTLINE = 0.72F;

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

    /** The corners (0,0), (1,0) and (0,1) of the picture on the front of a flat item. */
    private static final float[][] FULL = {{0, 1, 8.5F / 16}, {1, 1, 8.5F / 16}, {0, 0, 8.5F / 16}};

    private record Layer(TextureAtlasSprite sprite, int tint, boolean shade, int light, float[][] corners) {}

    /** One pixel of one of the pictures. */
    private record Texel(Layer layer, int x, int y) {
        int colour() {
            return layer.sprite.getPixelRGBA(0, x, y);
        }

        float brightness() {
            int c = colour();
            return 0.3F * (c & 255) + 0.59F * (c >> 8 & 255) + 0.11F * (c >> 16 & 255);
        }
    }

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
                        quad.isShade(), quad.getVertices()[6], FULL));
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
        boolean tool = size <= LARGEST_TOOL && isTool(model, picture, size);
        Texel[][] cells = tool ? straighten(picture, size) : picture;
        float cell = 16.0F / size * (tool ? (float) Math.sqrt(0.5) : 1);
        int[][] depth = depths(cells);
        float[][] height = heights(cells, depth, cell, tool);
        List<BakedQuad> out = new ArrayList<>();
        new Shape(layers.values().iterator().next(), cells, withoutOutline(cells, depth), height, size, tool, out).build();
        return out.isEmpty() ? null : List.copyOf(out);
    }

    /** Is the item drawn from the lower left to the upper right corner and held by its lower end? */
    private static boolean isTool(BakedModel model, Texel[][] picture, int size) {
        float turned = Math.abs(model.getTransforms().thirdPersonRightHand.rotation.z());
        double along = 0;
        double across = 0;
        double mean = 0;
        int count = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (picture[y][x] != null) {
                    mean += x - y;
                    count++;
                }
            }
        }
        if (count == 0) {
            return false;
        }
        mean /= count;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (picture[y][x] != null) {
                    along += (x - y - mean) * (x - y - mean);
                    across += (x + y - size + 1) * (x + y - size + 1);
                }
            }
        }
        return turned > 20 && turned < 70 || along > 3 * across;
    }

    /**
     * The picture turned by 45 degrees on a grid of half diagonals. Every second cell is a pixel of the picture; the cells between them take the
     * pixel before or after them along the handle, or else the one beside them.
     */
    private static Texel[][] straighten(Texel[][] picture, int size) {
        int wide = 2 * size - 1;
        Texel[][] cells = new Texel[wide][wide];
        for (int j = 0; j < wide; j++) {
            for (int i = 0; i < wide; i++) {
                if ((i + j + size) % 2 == 0) {
                    continue;
                }
                cells[j][i] = pixel(picture, size, i, j);
            }
        }
        for (int j = 0; j < wide; j++) {
            for (int i = 0; i < wide; i++) {
                if ((i + j + size) % 2 == 1) {
                    continue;
                }
                Texel before = pixel(picture, size, i, j + 1);
                Texel after = pixel(picture, size, i, j - 1);
                Texel left = pixel(picture, size, i - 1, j);
                Texel right = pixel(picture, size, i + 1, j);
                if (before != null && after != null) {
                    cells[j][i] = before;
                } else if (left != null && right != null) {
                    cells[j][i] = left;
                }
            }
        }
        return cells;
    }

    private static Texel pixel(Texel[][] picture, int size, int i, int j) {
        // i counts across the handle, j from the tip down to the grip
        int x2 = i - j + size - 1;
        int y2 = i + j - size + 1;
        if ((x2 & 1) != 0 || x2 < 0 || y2 < 0 || x2 >= 2 * size || y2 >= 2 * size) {
            return null;
        }
        return picture[y2 / 2][x2 / 2];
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

    /** How many cells away the nearest empty cell is. 0 is empty. */
    private static int[][] depths(Texel[][] cells) {
        int n = cells.length;
        int[][] depth = new int[n][n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (cells[y][x] != null) {
                    int inside = 1;
                    while (inside < 12 && filled(cells, x, y, inside)) {
                        inside++;
                    }
                    depth[y][x] = inside;
                }
            }
        }
        return depth;
    }

    private static boolean filled(Texel[][] cells, int x, int y, int distance) {
        for (int d = -distance; d <= distance; d++) {
            int other = distance - Math.abs(d);
            if (!at(cells, x + d, y + other) || !at(cells, x + d, y - other)) {
                return false;
            }
        }
        return true;
    }

    private static boolean at(Texel[][] cells, int x, int y) {
        return x >= 0 && y >= 0 && x < cells.length && y < cells.length && cells[y][x] != null;
    }

    private static float[][] heights(Texel[][] cells, int[][] depth, float cell, boolean tool) {
        int n = cells.length;
        float[][] height = new float[n][n];
        float[] steps = tool ? BLADE : ROUND;
        int reach = Math.round(2 / cell);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (depth[y][x] == 0) {
                    continue;
                }
                int deepest = 0;
                for (int j = Math.max(0, y - reach); j <= Math.min(n - 1, y + reach); j++) {
                    for (int i = Math.max(0, x - reach); i <= Math.min(n - 1, x + reach); i++) {
                        deepest = Math.max(deepest, depth[j][i]);
                    }
                }
                boolean narrow = tool && deepest * cell < 1.5F;
                height[y][x] = (narrow ? BAR : steps[Math.min(steps.length - 1, (int) ((depth[y][x] - 1) * cell + 0.01F))]) / 16;
            }
        }
        return height;
    }

    /** Cells of the dark outline take the colour of the brightest cell further inside. */
    private static Texel[][] withoutOutline(Texel[][] cells, int[][] depth) {
        int n = cells.length;
        Texel[][] out = new Texel[n][n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                Texel own = cells[y][x];
                out[y][x] = own;
                if (own == null || depth[y][x] > 2) {
                    continue;
                }
                Texel best = null;
                for (int j = Math.max(0, y - 2); j <= Math.min(n - 1, y + 2); j++) {
                    for (int i = Math.max(0, x - 2); i <= Math.min(n - 1, x + 2); i++) {
                        if (depth[j][i] > depth[y][x] && (best == null || cells[j][i].brightness() > best.brightness())) {
                            best = cells[j][i];
                        }
                    }
                }
                if (best != null && own.brightness() < OUTLINE * best.brightness()) {
                    out[y][x] = best;
                }
            }
        }
        return out;
    }

    private static final class Shape {
        private final Texel[][] cells;
        /** The colours of the sides: without the dark outline, which would look like a thick black edge. */
        private final Texel[][] sides;
        private final float[][] height;
        private final int n;
        private final int size;
        private final List<BakedQuad> out;
        private final Vector3f origin;
        private final Vector3f across;
        private final Vector3f down;
        private final Vector3f front;

        Shape(Layer base, Texel[][] cells, Texel[][] sides, float[][] height, int size, boolean tool, List<BakedQuad> out) {
            this.cells = cells;
            this.sides = sides;
            this.height = height;
            this.n = cells.length;
            this.size = size;
            this.out = out;
            Vector3f corner = new Vector3f(base.corners[0]);
            Vector3f right = new Vector3f(base.corners[1]).sub(corner).div(size);
            Vector3f low = new Vector3f(base.corners[2]).sub(corner).div(size);
            front = new Vector3f(low).cross(right).normalize();
            // the middle of the item lies half a pixel behind its front
            corner.sub(new Vector3f(front).mul(0.5F / 16));
            if (tool) {
                across = new Vector3f(right).add(low).mul(0.5F);
                down = new Vector3f(low).sub(right).mul(0.5F);
                // the middle of cell (0,0) is the picture's point ((size-1)/2, (1-size)/2) plus half a pixel
                origin = corner.add(new Vector3f(right).mul(size / 2.0F)).add(new Vector3f(low).mul(1 - size / 2.0F))
                        .sub(new Vector3f(across).mul(0.5F)).sub(new Vector3f(down).mul(0.5F));
            } else {
                across = right;
                down = low;
                origin = corner;
            }
        }

        void build() {
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; ) {
                    int end = x + 1;
                    Texel texel = cells[y][x];
                    if (texel != null) {
                        float h = height[y][x];
                        while (end < n && texel.equals(cells[y][end]) && height[y][end] == h) {
                            end++;
                        }
                        quad(texel, x, y, h, x, y + 1, h, end, y + 1, h, end, y, h, Direction.SOUTH);
                        quad(texel, end, y, -h, end, y + 1, -h, x, y + 1, -h, x, y, -h, Direction.NORTH);
                    }
                    x = end;
                }
            }
            for (int line = 0; line < n; line++) {
                for (int side = 0; side < 4; side++) {
                    walls(line, side);
                }
            }
        }

        /** The steps between two heights. Neighbours of the same kind and colour become one long wall. */
        private void walls(int line, int side) {
            boolean upright = side >= 2;
            int away = side % 2 == 0 ? -1 : 1;
            for (int i = 0; i < n; ) {
                Texel texel = upright ? sides[i][line] : sides[line][i];
                int end = i + 1;
                float high = height(upright, line, i);
                float low = height(upright, line + away, i);
                if (texel != null && high > low) {
                    while (end < n && texel.equals(upright ? sides[end][line] : sides[line][end]) && height(upright, line, end) == high
                            && height(upright, line + away, end) == low) {
                        end++;
                    }
                    if (low > 0) {
                        wall(texel, upright, away, line, i, end, low, high);
                        wall(texel, upright, away, line, i, end, -high, -low);
                    } else {
                        wall(texel, upright, away, line, i, end, -high, high);
                    }
                }
                i = end;
            }
        }

        private float height(boolean upright, int line, int i) {
            return line < 0 || line >= n ? 0 : upright ? height[i][line] : height[line][i];
        }

        private void wall(Texel texel, boolean upright, int away, int line, int from, int to, float back, float high) {
            int edge = away > 0 ? line + 1 : line;
            if (upright && away > 0) {
                quad(texel, edge, from, high, edge, to, high, edge, to, back, edge, from, back, Direction.EAST);
            } else if (upright) {
                quad(texel, edge, from, back, edge, to, back, edge, to, high, edge, from, high, Direction.WEST);
            } else if (away > 0) {
                quad(texel, from, edge, high, from, edge, back, to, edge, back, to, edge, high, Direction.DOWN);
            } else {
                quad(texel, from, edge, back, from, edge, high, to, edge, high, to, edge, back, Direction.UP);
            }
        }

        /** Four corners as cell x, cell y and height, all in the colour of one pixel. */
        private void quad(Texel texel, float x0, float y0, float h0, float x1, float y1, float h1, float x2, float y2, float h2, float x3, float y3, float h3,
                          Direction side) {
            Vector3f[] p = {point(x0, y0, h0), point(x1, y1, h1), point(x2, y2, h2), point(x3, y3, h3)};
            Vector3f n = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[0])).normalize();
            int normal = (Math.round(n.x * 127) & 255) | (Math.round(n.y * 127) & 255) << 8 | (Math.round(n.z * 127) & 255) << 16;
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
                data[at + 7] = normal;
            }
            out.add(new BakedQuad(data, texel.layer.tint, side, sprite, texel.layer.shade));
        }

        private Vector3f point(float x, float y, float h) {
            return new Vector3f(origin).add(new Vector3f(across).mul(x)).add(new Vector3f(down).mul(y)).add(new Vector3f(front).mul(h));
        }
    }
}
