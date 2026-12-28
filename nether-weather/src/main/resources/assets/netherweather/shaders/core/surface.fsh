#version 150

// Mode 0: ash, spores or soul frost settling on surfaces. Mode 1: storm darkness, colour tint and flash light,
// written as half of a multiplier for the colour below.

uniform sampler2D DepthSampler;
uniform sampler2D NoiseSampler;
uniform sampler2D ZoneSampler;
uniform sampler2D InfoSampler;
uniform sampler2D CoverSampler;

uniform mat4 InvViewProj;
uniform vec2 MapOrigin;
uniform float MapSize;
uniform float Time;
uniform float MaxDistance;
uniform float Shelter;
uniform float Mode;
uniform vec3 PatternOrigin;
uniform vec4 Flash0;
uniform vec4 Flash1;
uniform vec3 FlashColor0;
uniform vec3 FlashColor1;

in vec2 screenUv;

out vec4 fragColor;

vec3 positionAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 flashLight(vec4 flash, vec3 color, vec3 p, vec3 normal) {
    if (flash.w <= 0.0) {
        return vec3(0.0);
    }
    vec3 d = flash.xyz - p;
    float facing = 0.35 + 0.65 * max(dot(normal, normalize(d)), 0.0);
    return color * flash.w * facing * (2.2 / (1.0 + dot(d, d) * 0.0030));
}

void main() {
    float depth = textureLod(DepthSampler, screenUv, 0.0).r;
    vec3 p = positionAt(screenUv, depth);
    vec3 normal = normalize(cross(dFdx(p), dFdy(p)));
    normal *= dot(normal, p) > 0.0 ? -1.0 : 1.0;
    float range = length(p);
    vec2 uv = (p.xz - MapOrigin) / MapSize;
    vec4 info = textureLod(InfoSampler, uv, 0.0);
    float exposed = mix(1.0, smoothstep(6.0, 16.0, range), Shelter);

    if (Mode < 0.5) {
        if (depth >= 1.0 || info.r < 0.01) {
            discard;
        }
        // Snapped to the 16x16 pixel grid of block textures so that it looks like part of them.
        vec3 world = floor((PatternOrigin + p + normal * 0.01) * 16.0) / 16.0;
        vec2 plane = world.xz + world.y * vec2(0.37, 0.61);
        float patches = textureLod(NoiseSampler, plane * 0.25 / 2.0 + 0.5 / 256.0, 0.0).b;
        float grain = textureLod(NoiseSampler, floor(plane * 16.0 + 0.5) / 256.0 + 0.5 / 256.0, 0.0).r;
        float up = smoothstep(0.35, 0.9, normal.y) + 0.16 * step(-0.5, normal.y) * step(normal.y, 0.35);
        float amount = info.r * up * exposed;
        float covered = smoothstep(1.0 - amount * 1.15, 1.25 - amount * 1.05, patches * 0.6 + grain * 0.4);
        float fade = 1.0 - smoothstep(40.0, 80.0, range);
        vec3 color = textureLod(CoverSampler, uv, 0.0).rgb * (0.72 + 0.5 * grain);
        fragColor = vec4(color, covered * fade * 0.72);
    } else {
        vec3 tint = textureLod(ZoneSampler, uv, 0.0).rgb;
        tint /= max(max(tint.r, tint.g), max(tint.b, 0.001));
        vec3 factor = mix(vec3(1.0), tint * 1.1, 0.26 * info.b * exposed) * (1.0 - info.g * exposed);
        if (depth < 1.0) {
            factor += (flashLight(Flash0, FlashColor0, p, normal) + flashLight(Flash1, FlashColor1, p, normal)) * exposed;
        }
        fragColor = vec4(min(factor, 2.0) * 0.5, 1.0);
    }
}
