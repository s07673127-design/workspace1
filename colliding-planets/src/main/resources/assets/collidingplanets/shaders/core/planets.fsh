#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform sampler2D Sampler0; // blue world, alpha: how much the surface mirrors
uniform sampler2D Sampler1; // burning world, alpha: lava
uniform sampler2D Sampler2; // clouds of both, blue: fine detail

uniform vec3 DirA;
uniform vec3 DirB;
uniform vec2 Radius;       // sine of both apparent radii
uniform vec3 LightA;
uniform vec3 LightB;
uniform vec3 SkyColor;
uniform vec3 FogTint;
uniform float FogEnd;
uniform float Horizon;     // 1 where the dimension has a horizon
uniform vec4 Look;         // daylight, visibility by day, visibility, detail
uniform vec4 Air;          // atmosphere, halo, dot, brightness
uniform vec4 Act;          // lightning, eruptions, cracks of A, cracks of B
uniform vec4 Clash;        // overlap, contact heat, melting, dissolving
uniform vec4 Flare;        // direction of the flare on B, strength
uniform float FlareAge;
uniform float Time;
uniform float PixelSize;

in vec3 ray;
out vec4 fragColor;

const vec3 AIR_A = vec3(0.30, 0.62, 1.00);
const vec3 AIR_B = vec3(1.00, 0.30, 0.10);

/** The planet's own axes: it always turns a middle latitude towards the player, never a pole. */
vec3 bodyFrame(vec3 n, vec3 dir, float lean, float nod) {
    vec3 up = normalize(vec3(0.0, 1.0, 0.0) - dir * dir.y);
    vec3 side = normalize(cross(up, dir));
    vec3 axis = normalize((up * cos(lean) + side * sin(lean)) * cos(nod) - dir * sin(nod));
    vec3 x = normalize(cross(axis, dir));
    return vec3(dot(n, x), dot(n, axis), dot(n, cross(x, axis)));
}

mat3 tilt(float a, float b) {
    float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b);
    return mat3(ca, sa, 0.0, -sa, ca, 0.0, 0.0, 0.0, 1.0) * mat3(1.0, 0.0, 0.0, 0.0, cb, sb, 0.0, -sb, cb);
}

vec3 spin(vec3 p, float a) { return vec3(p.x * cos(a) - p.z * sin(a), p.y, p.x * sin(a) + p.z * cos(a)); }
vec2 atlas(vec3 l) { return vec2(atan(l.z, l.x) / (2.0 * PI) + 0.5, acos(clamp(l.y, -1.0, 1.0)) / PI); }

/** Glowing network of cracks. */
float cracks(vec3 l, float width) {
    float a = abs(fbm3(l * 3.1 + 4.0) - 0.48);
    float b = abs(fbm3(l * 6.3 + 19.0) - 0.48);
    return smoothstep(width, 0.0, a) + 0.6 * smoothstep(width, 0.0, b);
}

vec3 molten(float x) { return mix(vec3(0.9, 0.13, 0.02), vec3(1.0, 0.86, 0.48), clamp(x, 0.0, 1.0)); }

vec3 blueWorld(vec3 n, vec3 v, float lod) {
    vec3 l = spin(bodyFrame(n, DirA, 0.42, 0.22), Time * 0.012);
    vec2 uv = atlas(l);
    vec4 ground = textureLod(Sampler0, uv, lod);
    float fine = textureLod(Sampler2, uv * vec2(9.0, 7.0), lod + 3.0).b * 0.6 + textureLod(Sampler2, uv * vec2(27.0, 21.0), lod + 4.6).b * 0.4;
    vec3 base = ground.rgb * mix(1.0, 0.72 + 0.56 * fine, Look.w * (1.0 - ground.a * 0.6));
    // The map ends at a certain size; mountains, woods and coasts below that are drawn here.
    float close = smoothstep(0.45, 1.0, Look.w) * smoothstep(0.012, 0.003, PixelSize / Radius.x * 0.8);
    float hills = 0.5;
    if (close > 0.0) {
        vec3 w = l * 21.0 + 2.2 * (vec3(valueNoise(l * 13.0), valueNoise(l * 13.0 + 40.0), valueNoise(l * 13.0 + 80.0)) - 0.5);
        hills = fbm3(w);
        float ridge = 1.0 - abs(2.0 * fbmLight(w * 2.3 + 9.0) - 1.0);
        float slope = (hills - fbm3(w + LightA * 0.35)) * 3.0;
        base *= 1.0 + close * (1.0 - ground.a) * (clamp(slope, -0.45, 0.6) + (hills - 0.5) * 1.1);
        base = mix(base, base * vec3(1.45, 1.22, 0.92), close * (1.0 - ground.a) * smoothstep(0.72, 0.95, ridge) * 0.7);
        base *= 1.0 + close * ground.a * (hills - 0.5) * 0.5;
    }
    float sun = dot(n, LightA);
    float day = smoothstep(-0.16, 0.55, sun);
    vec3 half0 = normalize(LightA + v);
    float shine = pow(max(dot(n, half0), 0.0), 46.0) * ground.a * 0.8;
    // Two layers of cloud drift at their own pace, and their shadow falls away from the light.
    vec3 lc = spin(l, Time * 0.004);
    vec2 cuv = atlas(lc);
    float veil = textureLod(Sampler2, cuv, lod).r;
    float high = textureLod(Sampler2, vec2(cuv.x * 1.0 - Time * 0.0011, 1.0 - cuv.y), lod).g;
    float puffs = textureLod(Sampler2, cuv * vec2(8.0, 6.0) + high * 0.05, max(lod + 3.0, 0.0)).b * 0.6 + textureLod(Sampler2, cuv * vec2(23.0, 17.0), lod + 4.4).b * 0.4;
    float cloud = clamp(veil + high * 0.35, 0.0, 1.0);
    // Close up, the soft edges break into single clouds.
    cloud = mix(cloud, smoothstep(0.0, 0.55, cloud + (puffs - 0.52) * 1.7 - 0.10) * (0.25 + 0.75 * cloud), Look.w * 0.85);
    if (close > 0.0) {
        float billow = fbmLight(lc * 26.0 + 3.0 * vec3(high, veil, hills));
        cloud = mix(cloud, smoothstep(0.22, 0.80, cloud * 0.95 + (billow - 0.5) * 1.25 * (1.0 - abs(2.0 * cloud - 1.0) * 0.55)) * (0.72 + 0.42 * billow), close);
    }
    float shadow = textureLod(Sampler2, atlas(normalize(lc - spin(bodyFrame(LightA, DirA, 0.42, 0.22), Time * 0.016) * 0.02)), lod).r;
    base *= 1.0 - 0.45 * shadow;
    vec3 c = (base * (0.035 + 1.12 * day) + vec3(1.0, 0.93, 0.8) * shine * day * (1.0 - cloud));
    vec3 dusk = mix(vec3(1.0), vec3(1.0, 0.55, 0.34), smoothstep(0.35, 0.0, sun) * smoothstep(-0.25, 0.0, sun));
    c = mix(c, vec3(0.98, 0.99, 1.0) * (0.04 + 1.05 * day) * dusk, cloud * 0.93);
    // Thunderstorms inside the clouds.
    vec3 q = lc * 7.0;
    vec3 cell = floor(q);
    float slot = floor(Time * 1.7 + hash3(cell) * 9.0);
    float hit = step(0.965 - Act.x * 0.17, hash3(cell + slot * 1.7));
    float beat = fract(Time * 1.7 + hash3(cell) * 9.0);
    float bolt = hit * (exp(-beat * 9.0) + 0.7 * exp(-abs(beat - 0.32) * 22.0)) * smoothstep(0.5, 0.0, length(fract(q) - 0.5)) * exp(-2.2 * length(fract(q) - 0.5));
    c += vec3(0.62, 0.72, 1.0) * bolt * (0.35 + cloud) * smoothstep(0.15, 0.5, Look.w) * 1.7;
    return c;
}

vec3 burningWorld(vec3 n, vec3 v, float lod) {
    vec3 l = spin(bodyFrame(n, DirB, -0.30, -0.16), -Time * 0.009);
    vec2 uv = atlas(l);
    vec4 ground = textureLod(Sampler1, uv, lod);
    float fine = textureLod(Sampler2, uv * vec2(8.0, 6.0), lod + 3.0).b * 0.6 + textureLod(Sampler2, uv * vec2(25.0, 19.0), lod + 4.5).b * 0.4;
    vec3 base = ground.rgb * mix(1.15, 0.70 + 0.85 * fine, Look.w);
    float close = smoothstep(0.45, 1.0, Look.w) * smoothstep(0.012, 0.003, PixelSize / Radius.y * 0.8);
    float crust = 0.5;
    if (close > 0.0) {
        vec3 w = l * 19.0 + 2.6 * (vec3(valueNoise(l * 11.0), valueNoise(l * 11.0 + 40.0), valueNoise(l * 11.0 + 80.0)) - 0.5);
        crust = fbm3(w);
        base *= 1.0 + close * (clamp((crust - fbm3(w + LightB * 0.35)) * 3.4, -0.5, 0.8) + (crust - 0.5) * 1.3);
    }
    float day = smoothstep(-0.16, 0.6, dot(n, LightB));
    vec3 c = base * (0.05 + 1.45 * day);
    float smoke = textureLod(Sampler2, vec2(uv.x + Time * 0.0016, uv.y), lod).g;
    c = mix(c, vec3(0.42, 0.20, 0.13) * (0.05 + day), smoke * 0.42);
    float pulse = 0.72 + 0.28 * sin(Time * 0.7 + fine * 9.0 + l.x * 5.0);
    float lava = ground.a * pulse * (1.0 - smoke * 0.35);
    if (close > 0.0) {
        // Plates of dark crust swim on the lava, and thin rifts glow between the mountains.
        float plates = fbmLight(l * 44.0 + 5.0);
        lava *= mix(1.0, 0.35 + 1.25 * smoothstep(0.40, 0.56, plates), close);
        lava += close * smoothstep(0.055, 0.0, abs(crust - 0.47)) * smoothstep(0.50, 0.80, valueNoise(l * 5.0 + 3.0)) * 0.42;
    }
    c += molten(lava * 1.1 - 0.25) * lava * 1.55;
    // Volcanoes break out one after the other.
    for (int i = 0; i < 6; i++) {
        float slot = Time * 0.045 + float(i) * 0.37;
        float age = fract(slot);
        vec3 r = hash33(vec3(float(i) * 7.1, floor(slot), 3.0)) * 2.0 - 1.0;
        float away = acos(clamp(dot(l, normalize(r * vec3(1.0, 0.7, 1.0) + 0.001)), -1.0, 1.0));
        float size = 0.02 + 0.11 * (1.0 - exp(-age * 5.0)) * (0.6 + 0.4 * Act.y);
        float life = smoothstep(0.0, 0.04, age) * (1.0 - smoothstep(0.35, 0.95, age)) * (0.35 + 0.65 * Act.y);
        float plume = exp(-pow(away / size, 2.0)) * (0.55 + 0.8 * valueNoise(l * 34.0 + Time * 0.8));
        c += molten(plume * 1.5) * plume * life * 2.2 * smoothstep(0.1, 0.4, Look.w);
    }
    if (Flare.w > 0.0) {
        // The luminous wave of a giant flare runs around the whole planet.
        float away = acos(clamp(dot(n, Flare.xyz), -1.0, 1.0)) + 0.10 * (fbm3(l * 4.0) - 0.5);
        float front = FlareAge * 3.4;
        c += vec3(1.0, 0.62, 0.22) * Flare.w * (exp(-pow((away - front) / 0.10, 2.0)) * 1.3 + exp(-away * 3.0) * 1.6 * (1.0 - FlareAge * 0.5));
    }
    return c;
}

float near01(vec3 p, vec3 other, float otherR, float R) { return clamp((length(p - other) - otherR) / max(R, 0.01), 0.0, 1.0); }

/** One planet over what is behind it. */
void planet(vec3 d, vec3 dir, float R, vec3 other, float otherR, vec3 light, vec3 air, bool blue, float crackAmount, vec3 back, inout vec3 col, inout float alpha) {
    float along = dot(d, dir);
    vec3 perp = d * along - dir;
    float off = length(perp);
    if (along < 0.0) {
        return;
    }
    float shown = max(R, 0.8 * PixelSize);
    if (off - shown > R * 2.6 + PixelSize * 20.0 && !(Flare.w > 0.0 && !blue)) {
        return;
    }
    vec3 rim = off > 0.0 ? perp / off : vec3(0.0);
    float rimLit = smoothstep(-0.75, 0.65, dot(rim, light));
    float outside = off - shown;
    float visible = Look.z * mix(1.0, Look.y, Look.x);
    // Air around the planet, a wide halo, and the sparkle of the first days when the planet is only a dot.
    vec3 glow = air * exp(-max(outside, 0.0) / (R * 0.055 + PixelSize)) * (0.12 + 0.95 * rimLit) * Air.x;
    glow += air * exp(-max(outside, 0.0) / (R * 0.42 + PixelSize * 2.0)) * (0.10 + 0.24 * rimLit) * Air.y;
    glow += mix(air, vec3(1.0), 0.55) * Air.z * exp(-off / (PixelSize * 2.2)) * (0.85 + 0.15 * sin(Time * 4.0 + (blue ? 0.0 : 2.0)));
    float edge = clamp((shown - off) / PixelSize + 0.5, 0.0, 1.0);
    if (!blue && Flare.w > 0.0) {
        // Arcs of plasma rise over the limb.
        float side = acos(clamp(dot(rim, Flare.xyz), -1.0, 1.0));
        float flames = fbm3(rim * 5.0 + vec3(5.0, 0.0, 5.0 + max(outside, 0.0) / R * 3.0 - Time * 0.35));
        float reach = R * (0.10 + 0.55 * flames) * Flare.w * exp(-pow(side / 0.42, 2.0)) + 0.0001;
        float tongue = smoothstep(1.0, 0.0, max(outside, 0.0) / reach);
        glow += mix(vec3(1.0, 0.25, 0.04), vec3(1.0, 0.88, 0.55), tongue * tongue) * tongue * 1.7 * Flare.w;
        glow += vec3(1.0, 0.5, 0.2) * Flare.w * 0.35 * exp(-acos(clamp(dot(d, normalize(dir + Flare.xyz * R)), -1.0, 1.0)) / (R * 0.5));
    }
    glow *= visible * (1.0 - Clash.w * 0.7) * smoothstep(0.0, 0.55, along);
    if (edge > 0.0) {
        float deep = sqrt(max(shown * shown - off * off, 0.0));
        vec3 p = d * (along - deep);
        vec3 n = normalize(p - dir);
        float facing = clamp(dot(n, -d), 0.0, 1.0);
        float lod = max(0.0, log2(326.0 * PixelSize / shown) + 0.5 * log2(1.0 / max(facing, 0.12)));
        vec3 c = blue ? blueWorld(n, -d, lod) : burningWorld(n, -d, lod);
        float hot = 0.0;
        vec3 l = tilt(0.1, 0.2) * n;
        if (crackAmount > 0.0) {
            hot += cracks(l, 0.012 + 0.02 * crackAmount) * crackAmount * 0.8;
        }
        if (Clash.y > 0.0 || Clash.z > 0.0) {
            float near = max(length(p - other) - otherR, 0.0) / max(R, 0.01);
            float ragged = near + 0.22 * (fbm3(l * 5.0 + Time * 0.05) - 0.5);
            hot += Clash.y * (exp(-max(ragged, 0.0) / 0.10) * 1.5 + 0.35 * exp(-max(ragged, 0.0) / 0.45));
            hot += Clash.z * smoothstep(0.0, 0.2, Clash.z * 2.3 - near) * (cracks(l, 0.05) * 1.1 + 0.35 * fbm3(l * 8.0 - Time * 0.1) + Clash.z * 0.45);
        }
        c = mix(c, molten(hot - 0.35), clamp(hot, 0.0, 1.0));
        float lit = smoothstep(-0.35, 0.6, dot(n, light));
        c = mix(c, air * (0.06 + 1.0 * lit), pow(1.0 - facing, 2.6) * clamp(Air.x, 0.0, 1.0) * 0.85);
        c = c * Air.w + air * Clash.x * 0.16 * (1.0 - facing);
        float body = edge * visible;
        if (Clash.w > 0.0) {
            float left = fbm3(l * 4.5 + 7.0) * 1.25 + 0.25 * near01(p, other, otherR, R) - Clash.w * 1.45;
            body *= smoothstep(-0.02, 0.02, left);
            c += vec3(1.0, 0.72, 0.38) * exp(-max(left, 0.0) * 9.0) * 1.8;
        }
        // By day the air in front of the planet shines, exactly like the one in front of the moon.
        c = mix(c, screenBlend(c * 0.80, back * 0.72), Look.x);
        float haze = Horizon * exp(-max(d.y, 0.0) * 8.0) * 0.82;
        c = mix(c, back, haze);
        col = mix(col, c, body);
        alpha = mix(alpha, 1.0, body);
        glow *= 1.0 - body;
    }
    glow *= 1.0 - Horizon * exp(-max(d.y, 0.0) * 9.0) * 0.6;
    col = col + glow * (1.0 - 0.45 * Look.x) * (1.0 - 0.6 * alpha * (1.0 - edge));
}

float depthOf(vec3 d, vec3 dir, float R) {
    float along = dot(d, dir);
    float off = length(d * along - dir);
    return along > 0.0 && off < R ? along - sqrt(R * R - off * off) : 9.0;
}

/** Whether the planet or its halo is here; the same limit as in planet(). */
bool reaches(vec3 d, vec3 dir, float R) {
    float along = dot(d, dir);
    return along >= 0.0 && length(d * along - dir) - max(R, 0.8 * PixelSize) <= R * 2.6 + PixelSize * 20.0;
}

void main() {
    vec3 d = normalize(ray);
    if (Horizon > 0.5 && d.y < -0.06) {
        discard;
    }
    if (Flare.w <= 0.0 && !reaches(d, DirA, Radius.x) && !reaches(d, DirB, Radius.y)) {
        // Empty sky: nothing below would be seen.
        fragColor = vec4(0.0);
        return;
    }
    vec3 back = Horizon > 0.5 ? vanillaSky(d, SkyColor, FogTint, FogEnd) : SkyColor;
    vec3 col = vec3(0.0);
    float alpha = 0.0;
    // Where both planets reach into each other, the nearer surface wins for every pixel.
    bool aFirst = depthOf(d, DirA, Radius.x) > depthOf(d, DirB, Radius.y);
    for (int i = 0; i < 2; i++) {
        if (aFirst == (i == 0)) {
            planet(d, DirA, Radius.x, DirB, Radius.y, LightA, AIR_A, true, Act.z, back, col, alpha);
        } else {
            planet(d, DirB, Radius.y, DirA, Radius.x, LightB, AIR_B, false, Act.w, back, col, alpha);
        }
    }
    float ground = Horizon > 0.5 ? smoothstep(-0.055, 0.005, d.y) : 1.0;
    fragColor = vec4(clamp(col, 0.0, 1.0) * ground, alpha * ground);
}
