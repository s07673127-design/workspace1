#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform vec4 Disc;         // centre of the dark body, its radius, strength
uniform float Covered;     // part of the sun that is hidden
uniform vec3 Behind;
uniform float Time;

in vec2 uv;
in vec4 tint;
in float height;
out vec4 fragColor;

void main() {
    // One unit is the radius of the sun.
    vec2 p = uv - Disc.xy;
    float r = length(p) / Disc.z;
    float turned = atan(p.y, p.x);
    vec2 u = vec2(cos(turned), sin(turned));
    float total = smoothstep(0.55, 0.98, Covered);
    // The glare of the uncovered sun shrinks to a ring of light and long silver streamers.
    float streamers = 0.35 + 1.3 * pow(fbm3(vec3(u * 3.0, Time * 0.03)), 2.0) + 0.5 * pow(valueNoise(vec3(u * 12.0, 3.0)), 3.0);
    vec3 corona = vec3(0.86, 0.92, 1.0) * exp(-max(r - 1.0, 0.0) * 2.4) * streamers * total * 1.15;
    corona += vec3(1.0, 0.97, 0.90) * exp(-max(r - 1.0, 0.0) * 22.0) * total;
    corona += vec3(1.0, 0.28, 0.25) * exp(-max(r - 1.0, 0.0) * 30.0) * total * step(0.62, valueNoise(vec3(u * 5.0, 9.0))) * 0.9;
    // The diamond: the last point of the sun beside the disc.
    float bead = smoothstep(0.80, 0.93, Covered) * (1.0 - smoothstep(0.975, 1.0, Covered));
    vec2 last = length(Disc.xy) > 0.001 ? -normalize(Disc.xy) * Disc.z : vec2(0.0);
    corona += vec3(1.0) * bead * exp(-length(p - last) * 3.6) * 1.6;
    float edge = smoothstep(1.03, 0.97, r);
    // Around the disc the square glow of the vanilla sun is dimmed together with the sky.
    float dim = smoothstep(4.6, 1.0, r) * total * 0.75;
    vec3 c = mix(corona, Behind * 0.10, edge);
    float alpha = max(edge, dim) * Disc.w;
    float show = smoothstep(-0.03, 0.10, height);
    fragColor = vec4(c * Disc.w * show, alpha * show);
}
