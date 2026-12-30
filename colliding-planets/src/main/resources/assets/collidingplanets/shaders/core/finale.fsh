#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform vec3 Middle;       // where the planets touch
uniform vec3 Axis;         // from A to B, at right angles to Middle
uniform float Size;        // apparent radius of a planet
uniform vec4 Stage;        // glow, flash, wave (0 to 1), remnant
uniform vec4 Mood;         // turmoil, debris, daylight, visibility
uniform float Horizon;
uniform float Time;

in vec3 ray;
out vec4 fragColor;

void main() {
    vec3 d = normalize(ray);
    if (Horizon > 0.5 && d.y < -0.06) {
        discard;
    }
    float a = acos(clamp(dot(d, Middle), -1.0, 1.0));
    vec3 side = cross(Middle, Axis);
    vec2 flat0 = vec2(dot(d, Axis), dot(d, side));
    float len = max(length(flat0), 0.0001);
    vec2 u = flat0 / len;
    vec2 p = u * a;
    vec3 c = vec3(0.0);
    float cover = 0.0;
    if (Mood.x > 0.0) {
        // The colours of both atmospheres pour over the whole sky.
        float swirl = fbm3(vec3(p * 1.6, Time * 0.05) + fbm3(vec3(p * 2.7 - 3.0, Time * 0.07)) * 1.6);
        vec3 tone = mix(vec3(0.85, 0.20, 0.10), vec3(0.16, 0.34, 0.95), smoothstep(-0.35, 0.35, -p.x + swirl - 0.5));
        tone = mix(tone, vec3(0.75, 0.25, 0.85), smoothstep(0.42, 0.72, swirl) * 0.7);
        c += tone * smoothstep(0.25, 0.85, swirl) * Mood.x * 0.65;
    }
    if (Stage.x > 0.0) {
        // The light in the gap: a sheet at right angles to the line between the planets.
        float sheet = exp(-abs(p.x) / (Size * 0.10)) * exp(-abs(p.y) / (Size * 0.95));
        float flicker = 0.75 + 0.5 * fbm3(vec3(p.y * 7.0, p.x * 3.0, Time * 0.9));
        c += mix(vec3(1.0, 0.55, 0.22), vec3(1.0, 0.95, 0.85), sheet) * sheet * flicker * Stage.x * 2.0;
        c += vec3(1.0, 0.72, 0.45) * exp(-a / (Size * 0.60)) * Stage.x * 0.75;
    }
    if (Stage.z > 0.0 && Stage.z < 1.0) {
        float left = 1.0 - Stage.z;
        for (float i = 0.0; i < 4.0; i += 1.0) {
            float age = clamp(Stage.z * 1.45 - i * 0.13, 0.0, 1.0);
            float front = 2.9 * pow(age, 0.72);
            float rough = 0.10 * front * (fbm3(vec3(u * 2.5, i * 5.0 + Time * 0.04)) - 0.5);
            float x = a - front - rough;
            float thin = exp(-pow(x / (0.016 + 0.03 * age), 2.0));
            float wake = x < 0.0 ? exp(x / (0.16 + 0.35 * age)) : 0.0;
            float detail = 0.45 + fbm3(vec3(u * 9.0, a * 5.0 - Time * 0.3));
            vec3 tone = mix(vec3(0.55, 0.80, 1.0), vec3(1.0, 0.48, 0.20), fract(i * 0.5 + 0.15));
            c += tone * (thin * 1.1 + wake * 0.22 * detail) * smoothstep(0.0, 0.04, age) * (1.0 - age) * 1.25;
        }
        float rays = pow(valueNoise(vec3(u * 13.0, Time * 0.05)), 3.0) + 0.5 * pow(valueNoise(vec3(u * 31.0, 4.0 - Time * 0.05)), 4.0);
        c += vec3(1.0, 0.86, 0.66) * rays * exp(-a / (0.35 + 1.1 * Stage.z)) * left * left * 2.6;
        c += vec3(1.0, 0.90, 0.78) * exp(-a / (0.06 + Size * 0.34 * left)) * left * 1.3;
    }
    if (Mood.y > 0.0) {
        // Cosmic particles fly out in all directions.
        for (float i = 0.0; i < 4.0; i += 1.0) {
            float speed = 0.05 + 0.028 * i;
            float turnAngle = atan(u.y, u.x) / 6.28318;
            vec2 q = vec2(turnAngle * (90.0 + 40.0 * i), a * (5.0 + i) - Time * speed * 5.0);
            vec2 cell = floor(q);
            cell.x = mod(cell.x, 90.0 + 40.0 * i);
            float r = hash2(cell + i * 37.0);
            vec2 f = fract(q) - vec2(0.5, 0.5);
            f.x *= max(a, 0.05) * 1.4;
            float spark = exp(-dot(f * vec2(9.0, 3.2), f * vec2(9.0, 3.2)) * 3.0) * step(0.62, r);
            c += mix(vec3(1.0, 0.52, 0.18), vec3(0.65, 0.82, 1.0), fract(r * 17.0)) * spark * Mood.y * (0.6 + 0.8 * fract(r * 7.0 + Time * 0.6)) * exp(-a * 0.5);
        }
    }
    if (Stage.w > 0.0) {
        // The remnant: a double shell of glowing gas with a new star in its heart.
        float grown = 0.35 + 0.65 * Stage.w;
        vec2 q = p / (Size * 1.05 * grown);
        q.y *= 1.0 + 0.25 * abs(q.x);
        float r = length(q);
        float slow = Time * 0.012;
        vec2 e = mat2(cos(slow), sin(slow), -sin(slow), cos(slow)) * q;
        float n = fbm3(vec3(e * 2.1, slow * 2.0));
        float m = fbm3(vec3(e * 4.6 + n * 1.4, 7.0 - slow * 2.0));
        float shell = exp(-pow((r - 0.92 - (n - 0.5) * 0.55) / 0.17, 2.0));
        float inner = exp(-pow((r - 0.50 - (m - 0.5) * 0.45) / 0.15, 2.0));
        float fibre = pow(1.0 - abs(2.0 * fbm3(vec3(e * 6.0 + m, 2.0)) - 1.0), 5.0);
        vec3 warm = mix(vec3(0.95, 0.20, 0.10), vec3(1.0, 0.62, 0.25), m);
        vec3 cool = mix(vec3(0.12, 0.35, 0.95), vec3(0.35, 0.90, 0.95), m);
        vec3 gas = mix(cool, warm, smoothstep(-0.7, 0.7, q.x + (n - 0.5)));
        vec3 light = gas * (shell * (0.40 + 0.9 * fibre) + inner * (0.35 + 0.6 * fibre)) + mix(gas, vec3(0.70, 0.35, 0.95), 0.6) * exp(-r * 1.7) * (0.25 + 0.6 * m);
        light += gas * exp(-r * 1.1) * 0.16;
        float beat = 0.92 + 0.08 * sin(Time * 0.8);
        light += vec3(1.0, 0.95, 0.86) * beat * (exp(-r * 26.0) * 1.8 + exp(-r * 7.0) * 0.55);
        light += vec3(0.85, 0.90, 1.0) * beat * 0.45 * (exp(-abs(q.x) * 60.0) * exp(-abs(q.y) * 4.5) + exp(-abs(q.y) * 60.0) * exp(-abs(q.x) * 4.5));
        c += light * Stage.w * (1.0 - 0.35 * Mood.z);
    }
    if (Stage.y > 0.0) {
        float bright = Stage.y * (0.62 + 0.75 * exp(-a * 0.8));
        c += vec3(1.0, 0.96, 0.90) * bright;
        cover = clamp(bright, 0.0, 1.0);
    }
    float haze = Horizon > 0.5 ? smoothstep(-0.055, 0.12, d.y) : 1.0;
    float show = mix(Mood.w, 1.0, Stage.y * 0.7) * haze;
    c = clamp(c, 0.0, 1.0) * show;
    fragColor = vec4(c, max(cover * show, max(c.r, max(c.g, c.b)) * 0.40));
}
