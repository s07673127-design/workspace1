#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform float Time;
uniform float Horizon;

in vec2 uv;                // x: from the end of the tail (0) to the head (1); y: across, plus twice the kind
in vec4 tint;
in float height;
out vec4 fragColor;

void main() {
    float kind = floor(uv.y / 2.0);
    float y = (uv.y - kind * 2.0) * 2.0 - 1.0;
    float x = uv.x;
    vec3 c = vec3(0.0);
    if (kind < 0.5) {
        // Meteor: a needle of light with a white head.
        float width = 0.12 + 0.55 * pow(x, 2.5);
        float line = exp(-pow(y / width, 2.0) * 3.0) * pow(x, 1.7) * smoothstep(1.0, 0.985, x);
        float head = exp(-length(vec2((x - 0.965) * 26.0, y * 1.5)) * 2.6);
        c = tint.rgb * line * 0.9 + mix(tint.rgb, vec3(1.0), 0.75) * (head * 1.5 + line * pow(x, 9.0));
    } else if (kind < 1.5) {
        // Comet: a straight blue tail of gas and a wider, curved tail of dust.
        float open = 1.0 - x;
        float gas = exp(-pow((y + 0.10 * open) / (0.05 + 0.18 * open), 2.0)) * pow(x, 1.5);
        float curve = y - 0.55 * open * open;
        float dust = exp(-pow(curve / (0.06 + 0.42 * open), 2.0)) * pow(x, 2.2);
        float threads = 0.55 + 0.75 * valueNoise(vec3(x * 5.0 - Time * 0.35, y / (0.10 + open) * 7.0, 1.0));
        float fine = 0.7 + 0.6 * valueNoise(vec3(x * 26.0 - Time * 0.9, y * 30.0, 4.0));
        c = mix(tint.rgb, vec3(0.45, 0.75, 1.0), 0.65) * gas * threads * 0.85 + mix(tint.rgb, vec3(1.0, 0.93, 0.80), 0.35) * dust * fine * 0.62;
        vec2 g = vec2(x * 90.0 - Time * 2.0, y * 26.0);
        vec2 cell = floor(g);
        float spark = step(0.93, hash2(cell)) * smoothstep(0.5, 0.0, length(fract(g) - 0.5));
        c += vec3(1.0, 0.95, 0.85) * spark * (dust + gas) * 1.3;
        c *= smoothstep(0.0, 0.25, x) * smoothstep(1.0, 0.97, x);
    } else if (kind < 2.5) {
        // Round glow with a hard core.
        float r = length(vec2(x * 2.0 - 1.0, y));
        c = tint.rgb * (exp(-r * r * 9.0) * 0.6 + exp(-r * 4.0) * 0.35) + vec3(1.0) * exp(-r * r * 90.0);
        c *= smoothstep(1.0, 0.75, r);
    } else {
        // Broken rock with glowing edges. The colour's red channel is the shape, green the heat, blue the spin.
        vec2 p = vec2(x * 2.0 - 1.0, y);
        float a = Time * (tint.b - 0.5) * 1.6 + tint.r * 40.0;
        p = mat2(cos(a), sin(a), -sin(a), cos(a)) * p;
        float turned = atan(p.y, p.x);
        float r = length(p) * (1.5 + 0.55 * valueNoise(vec3(cos(turned) * 1.8, sin(turned) * 1.8, tint.r * 50.0)));
        float body = smoothstep(0.80, 0.74, r);
        float rough = fbm3(vec3(p * 4.0, tint.r * 30.0));
        float light = clamp(0.35 + 0.9 * (dot(p, vec2(-0.6, 0.7)) + rough - 0.4), 0.05, 1.0);
        float vein = smoothstep(0.07, 0.0, abs(rough - 0.47));
        vec3 hot = mix(vec3(1.0, 0.25, 0.04), vec3(1.0, 0.80, 0.42), tint.g);
        c = (vec3(0.30, 0.22, 0.19) * light + hot * (vein * 1.2 + smoothstep(0.50, 0.78, r)) * tint.g) * body;
        c += hot * exp(-r * 3.0) * 0.35 * tint.g * smoothstep(1.0, 0.7, length(vec2(x * 2.0 - 1.0, y)));
        float show = tint.a * (Horizon > 0.5 ? smoothstep(-0.02, 0.08, height) : 1.0);
        fragColor = vec4(c * show, body * show);
        return;
    }
    float show = tint.a * (Horizon > 0.5 ? smoothstep(-0.02, 0.08, height) : 1.0);
    fragColor = vec4(clamp(c, 0.0, 1.0) * show, 0.0);
}
