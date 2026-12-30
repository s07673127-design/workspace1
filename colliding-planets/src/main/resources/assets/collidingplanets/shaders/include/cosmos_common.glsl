#version 150

#define PI 3.14159265

float hash1(float n) { return fract(sin(n * 12.9898) * 43758.5453); }
float hash2(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float hash3(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
vec3 hash33(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.xxy + p.yxx) * p.zyx); }

float valueNoise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), f.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), f.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float fbm3(vec3 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        s += a * valueNoise(p);
        p = p * 2.03 + 11.7;
        a *= 0.5;
    }
    return s;
}

/** The same without the two finest layers. */
float fbmLight(vec3 p) {
    float s = 0.047;
    float a = 0.5;
    for (int i = 0; i < 3; i++) {
        s += a * valueNoise(p);
        p = p * 2.03 + 11.7;
        a *= 0.5;
    }
    return s;
}

vec3 screenBlend(vec3 a, vec3 b) { return 1.0 - (1.0 - clamp(a, 0.0, 1.0)) * (1.0 - clamp(b, 0.0, 1.0)); }

/** The colour of the vanilla sky in this direction: a flat sheet 16 blocks above that disappears in the fog. */
vec3 vanillaSky(vec3 d, vec3 sky, vec3 fog, float fogEnd) {
    float away = 16.0 * length(d.xz) / max(d.y, 0.001);
    return mix(sky, fog, smoothstep(0.0, fogEnd, away));
}
