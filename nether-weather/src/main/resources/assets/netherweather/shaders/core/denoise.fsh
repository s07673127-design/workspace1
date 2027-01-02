#version 150

// Smooths the fog at its own, small resolution. Texels from another depth are ignored, which keeps silhouettes crisp.

uniform sampler2D DepthSampler;
uniform sampler2D FogSampler;
uniform vec2 FogSize;

in vec2 screenUv;

out vec4 fragColor;

float linearDepth(ivec2 texel) {
    return 0.05 / max(1.0 - textureLod(DepthSampler, (vec2(texel) + 0.5) / FogSize, 0.0).r, 0.00005);
}

void main() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    ivec2 last = ivec2(FogSize) - 1;
    float depth = linearDepth(here);
    vec4 sum = vec4(0.0);
    float total = 0.0;
    // The marching jitter repeats within a small window; averaging over its surroundings removes it.
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            ivec2 texel = clamp(here + ivec2(x, y), ivec2(0), last);
            float difference = abs(linearDepth(texel) - depth) / (depth * 0.08 + 0.25);
            float weight = exp(-0.3844 * float(x * x + y * y)) / (1.0 + difference * difference * 4.0);
            sum += texelFetch(FogSampler, texel, 0) * weight;
            total += weight;
        }
    }
    fragColor = sum / total;
}
