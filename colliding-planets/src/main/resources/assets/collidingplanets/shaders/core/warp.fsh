#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform sampler2D Sampler0; // the sky as it was drawn so far
uniform mat4 ViewProj;
uniform vec3 DirA;
uniform vec3 DirB;
uniform vec2 Radius;
uniform vec4 Bend;        // lens, distortion, radiation waves, shimmer of heat after the collision
uniform float Time;

in vec3 ray;
out vec4 fragColor;

/** Light that passes the planet at angle x came from x - e*e/x: stars behind the planet appear as arcs around it. */
vec3 lens(vec3 d, vec3 dir, float R, float amount) {
    float x = acos(clamp(dot(d, dir), -1.0, 1.0));
    float e = R * 1.12 * amount;
    if (x < 0.001 || x > R * 3.2) {
        return d;
    }
    float source = x - e * e / x * (1.0 - smoothstep(R * 1.6, R * 3.2, x));
    vec3 side = normalize(d - dir * dot(d, dir));
    return normalize(dir * cos(source) + side * sin(source));
}

void main() {
    vec3 d = normalize(ray);
    vec3 s = d;
    if (Bend.x > 0.0) {
        s = lens(s, DirA, asin(Radius.x), Bend.x);
        s = lens(s, DirB, asin(Radius.y), Bend.x);
    }
    if (Bend.y > 0.0) {
        float turnAngle = atan(d.z, d.x);
        float low = exp(-abs(d.y) * 5.0);
        float wave = sin(turnAngle * 11.0 + Time * 0.8) + 0.6 * sin(turnAngle * 23.0 - Time * 1.3) + 0.5 * sin(d.y * 60.0 - Time * 2.0);
        s.y += Bend.y * low * 0.050 * wave;
        vec3 q = d * 26.0 + vec3(0.0, Time * 1.4, 0.0);
        s += Bend.y * 0.034 * (vec3(valueNoise(q), valueNoise(q + 31.0), valueNoise(q + 57.0)) - 0.5);
    }
    if (Bend.z > 0.0) {
        vec3 middle = normalize(DirA + DirB);
        float a = acos(clamp(dot(d, middle), -1.0, 1.0));
        s += normalize(d - middle * dot(d, middle) + 0.0001) * Bend.z * 0.016 * cos(a * 9.0 - Time * 0.9);
    }
    vec4 p = ViewProj * vec4(normalize(s), 1.0);
    vec2 uv = p.xy / p.w * 0.5 + 0.5;
    vec4 here = ViewProj * vec4(d, 1.0);
    vec2 own = here.xy / here.w * 0.5 + 0.5;
    // Close to the edge of the picture there is nothing to fetch from outside.
    float inside = p.w > 0.0 ? 1.0 : 0.0;
    vec2 border = smoothstep(vec2(0.0), vec2(0.04), uv) * smoothstep(vec2(1.0), vec2(0.96), uv);
    vec3 c = mix(texture(Sampler0, own).rgb, texture(Sampler0, clamp(uv, 0.001, 0.999)).rgb, inside * border.x * border.y);
    if (Bend.y > 0.0) {
        // Colours part a little, and bands of hot air rise from the horizon.
        vec2 apart = (uv - own) * 0.35 * inside * border.x * border.y;
        c.r = mix(c.r, texture(Sampler0, clamp(uv + apart, 0.001, 0.999)).r, Bend.y);
        c.b = mix(c.b, texture(Sampler0, clamp(uv - apart, 0.001, 0.999)).b, Bend.y);
        float turnAngle = atan(d.z, d.x);
        float band = sin(d.y * 85.0 + 1.6 * sin(turnAngle * 7.0 + Time * 0.5) + 0.8 * sin(turnAngle * 17.0 - Time * 0.9) - Time * 1.1);
        c *= 1.0 + Bend.y * exp(-abs(d.y) * 7.0) * 0.30 * band;
        c += vec3(0.045, 0.050, 0.075) * Bend.y * exp(-abs(d.y) * 7.0) * (0.5 + 0.5 * band);
    }
    if (Bend.x > 0.0) {
        float a = acos(clamp(dot(d, DirA), -1.0, 1.0)) - asin(Radius.x);
        float b = acos(clamp(dot(d, DirB), -1.0, 1.0)) - asin(Radius.y);
        c += vec3(0.62, 0.72, 1.0) * Bend.x * 0.16 * (exp(-pow((a - Radius.x * 0.12) / (Radius.x * 0.09), 2.0)) + exp(-pow((b - Radius.y * 0.12) / (Radius.y * 0.09), 2.0)));
    }
    fragColor = vec4(c, 1.0);
}
