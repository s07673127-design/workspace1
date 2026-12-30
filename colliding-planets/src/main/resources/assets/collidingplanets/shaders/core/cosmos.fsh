#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform vec3 DirA;
uniform vec3 DirB;
uniform vec2 Radius;
uniform vec4 Aurora;      // storm, solar wind, colour, number of layers
uniform vec4 Extra;       // glare, radiation waves, dust, daylight
uniform float Horizon;
uniform float Time;

in vec3 ray;
out vec4 fragColor;

float tri(float x) { return clamp(abs(fract(x) - 0.5), 0.01, 0.49); }
vec2 tri2(vec2 p) { return vec2(tri(p.x) + tri(p.y), tri(p.y + tri(p.x))); }
mat2 turn(float a) { float c = cos(a), s = sin(a); return mat2(c, s, -s, c); }

/** Folded curtains, looked at from below. */
float curtain(vec2 p, float speed) {
    float z = 1.8;
    float z2 = 2.5;
    float r = 0.0;
    p *= turn(p.x * 0.06);
    vec2 bp = p;
    for (int i = 0; i < 5; i++) {
        vec2 dg = tri2(bp * 1.85) * 0.75;
        dg *= turn(Time * speed);
        p -= dg / z2;
        bp *= 1.3;
        z2 *= 0.45;
        z *= 0.42;
        p *= 1.21 + (r - 1.0) * 0.02;
        r += tri(p.x + tri(p.y)) * z;
        p *= -mat2(0.955, 0.296, -0.296, 0.955);
    }
    return clamp(1.0 / pow(r * 29.0, 1.3), 0.0, 0.55);
}

vec3 aurora(vec3 d, float layers, float shift, float speed, float scale) {
    vec3 sum = vec3(0.0);
    vec3 mean = vec3(0.0);
    float jitter = 0.006 * hash2(gl_FragCoord.xy);
    float gap = 28.0 / layers;
    for (float i = 0.0; i < layers; i += 1.0) {
        float k = i * gap;
        float t = (0.8 + pow(k, 1.4) * 0.0028) / (max(d.y, 0.0) * 2.0 + 0.4) - jitter * smoothstep(0.0, 9.0, k);
        vec2 p = d.xz * t * scale;
        float v = curtain(p.yx, speed);
        vec3 c = (sin(1.0 - vec3(2.15 - shift * 2.6, -0.5 + shift * 1.7, 1.2 - shift) + k * 0.075) * 0.5 + 0.5) * v;
        mean = mix(mean, c, 0.5);
        sum += mean * exp2(-k * 0.085 - 2.5) * smoothstep(0.0, 5.0, k + 1.0) * gap;
    }
    return sum * clamp(d.y * 15.0 + 0.2, 0.0, 1.0) * 2.0;
}

vec3 halo(vec3 d, vec3 dir, float R, vec3 color) {
    float a = acos(clamp(dot(d, dir), -1.0, 1.0));
    vec3 side = normalize(cross(dir, vec3(0.0, 1.0, 0.01)));
    vec3 up = cross(side, dir);
    float turnAngle = atan(dot(d, up), dot(d, side));
    float rays = 0.6 + 0.4 * valueNoise(vec3(cos(turnAngle), sin(turnAngle), 0.0) * 6.0 + Time * 0.12) * (0.7 + 0.6 * valueNoise(vec3(cos(turnAngle), sin(turnAngle), 2.0) * 17.0 - Time * 0.2));
    return color * exp(-max(a - R, 0.0) / (0.20 + R * 0.5)) * rays;
}

void main() {
    vec3 d = normalize(ray);
    if (Horizon > 0.5 && d.y < -0.02) {
        discard;
    }
    float night = 1.0 - 0.82 * Extra.w;
    vec3 c = vec3(0.0);
    if (Aurora.x > 0.0) {
        c += aurora(d, Aurora.w, Aurora.z, 0.06, 1.0) * Aurora.x * night * 1.15;
    }
    if (Aurora.y > 0.0) {
        // Solar wind: wide calm ribbons that slowly change through all colours, with streams of sparks along them.
        float hue = 0.5 + 0.5 * sin(Time * 0.05 + d.x * 1.5);
        vec2 p = d.xz / (max(d.y, 0.0) + 0.35);
        float flow = p.x * 1.4 + 0.6 * sin(p.y * 1.7 + Time * 0.07);
        float band = pow(valueNoise(vec3(flow * 1.3, p.y * 0.35 - Time * 0.10, Time * 0.03)), 2.0) * 1.6;
        vec3 color = 0.5 + 0.5 * cos(6.283 * (vec3(0.42, 0.10, 0.72) + hue * 0.55 + flow * 0.10));
        c += color * band * 0.62 * Aurora.y * night * smoothstep(-0.02, 0.25, d.y);
        vec2 q = vec2(flow * 26.0, p.y * 7.0 - Time * 1.6);
        vec2 cell = floor(q);
        float spark = step(0.90, hash2(cell)) * exp(-26.0 * pow(fract(q.x) - 0.5, 2.0)) * smoothstep(0.0, 0.5, fract(q.y)) * smoothstep(1.0, 0.7, fract(q.y));
        c += mix(color, vec3(1.0), 0.6) * spark * Aurora.y * night * 0.8 * smoothstep(0.03, 0.3, d.y);
    }
    if (Extra.x > 0.0) {
        c += (halo(d, DirA, asin(Radius.x), vec3(0.26, 0.55, 1.0)) + halo(d, DirB, asin(Radius.y), vec3(1.0, 0.36, 0.14))) * Extra.x * 0.8;
        vec3 plane = normalize(cross(DirA, DirB) + 0.0001);
        float bridge = exp(-pow(dot(d, plane) / 0.10, 2.0)) * smoothstep(-0.2, 0.6, dot(d, normalize(DirA + DirB)));
        c += mix(vec3(1.0, 0.45, 0.25), vec3(0.35, 0.6, 1.0), smoothstep(-0.6, 0.6, dot(d, DirA) - dot(d, DirB))) * bridge * Extra.x * 0.34;
    }
    if (Extra.y > 0.0) {
        float a = acos(clamp(dot(d, normalize(DirA + DirB)), -1.0, 1.0)) + 0.05 * fbm3(d * 5.0 + Time * 0.1);
        float w = pow(0.5 + 0.5 * sin(a * 9.0 - Time * 0.9), 7.0);
        vec3 color = 0.55 + 0.45 * cos(6.283 * (vec3(0.05, 0.38, 0.70) + floor((a * 9.0 - Time * 0.9) / 6.283) * 0.29));
        c += color * w * (0.5 + 0.6 * fbm3(d * 9.0)) * 0.55 * Extra.y * exp(-a * 0.35);
    }
    if (Extra.z > 0.0) {
        for (float i = 0.0; i < 3.0; i += 1.0) {
            vec3 q = d * (38.0 + i * 27.0) + vec3(Time * 0.16, -Time * 0.10, i * 9.0);
            vec3 cell = floor(q);
            vec3 r = hash33(cell);
            float dust = smoothstep(0.19, 0.0, length(fract(q) - 0.2 - r * 0.6)) * step(0.80, r.x) * (0.5 + 0.5 * sin(Time * 1.6 + r.y * 40.0));
            c += mix(vec3(1.0, 0.82, 0.55), vec3(0.6, 0.8, 1.0), r.z) * dust * 0.7 * Extra.z;
        }
        c += vec3(0.32, 0.25, 0.42) * pow(fbm3(d * 2.6 + Time * 0.02), 2.0) * 0.8 * Extra.z * night;
    }
    c = clamp(c, 0.0, 1.0);
    // Light adds to the sky; the little alpha keeps strong colours from turning white by day.
    fragColor = vec4(c, max(c.r, max(c.g, c.b)) * 0.45);
}
