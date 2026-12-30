#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform sampler2D Sampler0; // 4 x 5 maps: seventeen worlds and the moon
uniform vec2 Tile;
uniform vec3 Light;        // seen from the front: right, up, towards the viewer
uniform vec4 AirColor;     // colour and strength
uniform vec4 Ring;         // colour, 0 or 1
uniform vec4 Shade;        // centre of a shadow (right, up), size, strength
uniform vec4 View;         // daylight, visibility, spin, pixels of the radius
uniform vec3 Behind;       // colour of the sky
uniform float Horizon;

in vec2 uv;
in vec4 tint;
in float height;
out vec4 fragColor;

vec3 ringAt(vec2 p, out float cover) {
    vec2 q = mat2(0.94, 0.34, -0.34, 0.94) * p;
    q.y /= 0.27;
    float r = length(q);
    float bands = 0.55 + 0.45 * sin(r * 46.0) * sin(r * 17.0 + 1.0);
    cover = smoothstep(1.42, 1.48, r) * smoothstep(2.30, 2.22, r) * bands * smoothstep(0.02, 0.05, abs(r - 1.95)) * 0.85;
    return Ring.rgb * (0.75 + 0.3 * bands);
}

void main() {
    vec2 p = uv;
    float r = length(p);
    float pixel = 1.0 / max(View.w, 0.5);
    float body = clamp((1.0 - r) / pixel + 0.5, 0.0, 1.0);
    vec3 c = vec3(0.0);
    float alpha = 0.0;
    float lit = smoothstep(-0.7, 0.7, dot(vec3(p / max(r, 0.001), 0.0), Light));
    vec3 glow = AirColor.rgb * AirColor.a * (exp(-max(r - 1.0, 0.0) * 11.0) * 0.75 + exp(-max(r - 1.0, 0.0) * 3.0) * 0.16) * (0.25 + 0.75 * lit);
    if (body > 0.0) {
        vec3 n = vec3(p, sqrt(max(1.0 - r * r, 0.0)));
        vec3 l = vec3(n.x * 0.96 + n.y * 0.28, n.y * 0.96 - n.x * 0.28, n.z);
        float turned = View.z;
        l = vec3(l.x * cos(turned) + l.z * sin(turned), l.y, l.z * cos(turned) - l.x * sin(turned));
        vec2 m = vec2(atan(l.z, l.x) / (2.0 * PI) + 0.5, acos(clamp(l.y, -1.0, 1.0)) / PI);
        float lod = clamp(log2(81.5 * pixel), 0.0, 4.0);
        vec2 margin = vec2(0.5, 1.0) * exp2(lod) / 256.0;
        m = clamp(m, margin, 1.0 - margin);
        vec3 ground = textureLod(Sampler0, (Tile + m) / vec2(4.0, 5.0), lod).rgb;
        float sun = smoothstep(-0.10, 0.45, dot(n, Light));
        c = ground * (0.03 + 1.05 * sun);
        c = mix(c, AirColor.rgb * (0.05 + sun), pow(1.0 - n.z, 2.4) * AirColor.a);
        if (Shade.w > 0.0) {
            float away = length(p - Shade.xy);
            float dark = smoothstep(Shade.z + 0.22, Shade.z - 0.10, away) * Shade.w;
            // The shadow of a planet with air is not black but copper red.
            c = mix(c, ground * vec3(0.52, 0.13, 0.06) * (0.55 + 0.45 * smoothstep(0.0, Shade.z, away)), dark);
        }
        alpha = body;
        c *= body;
        glow *= 1.0 - body;
    }
    if (Ring.a > 0.0) {
        float cover;
        vec3 ring = ringAt(p, cover);
        vec2 q = mat2(0.94, 0.34, -0.34, 0.94) * p;
        cover *= q.y > 0.0 ? 1.0 - body : 1.0;
        c = mix(c, ring, cover);
        alpha = mix(alpha, 1.0, cover);
    }
    vec3 day = mix(c, screenBlend(c * 0.9, Behind * 0.80 * alpha), View.x);
    float show = View.y * (Horizon > 0.5 ? smoothstep(-0.03, 0.10, height) : 1.0);
    fragColor = vec4((day + glow * (1.0 - 0.6 * View.x)) * show * tint.rgb, alpha * show);
}
