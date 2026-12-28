#version 150

// Scales the fog up. Texels from another depth than the pixel are ignored, which keeps silhouettes crisp.

uniform sampler2D DepthSampler;
uniform sampler2D FogSampler;
uniform vec2 FogSize;

in vec2 screenUv;

out vec4 fragColor;

float linearDepth(vec2 uv) {
    return 0.05 / max(1.0 - textureLod(DepthSampler, uv, 0.0).r, 0.00005);
}

void main() {
    float depth = linearDepth(screenUv);
    vec2 base = floor(screenUv * FogSize - 0.5);
    vec2 f = screenUv * FogSize - 0.5 - base;
    vec4 sum = vec4(0.0);
    float total = 0.0;
    // The marching jitter repeats within a small window; averaging over 4x4 texels removes it.
    for (int y = -1; y <= 2; y++) {
        for (int x = -1; x <= 2; x++) {
            vec2 texel = clamp(base + vec2(x, y), vec2(0.0), FogSize - 1.0);
            vec2 d = (vec2(x, y) - f) * 0.62;
            float weight = exp(-dot(d, d));
            float difference = abs(linearDepth((texel + 0.5) / FogSize) - depth) / (depth * 0.08 + 0.25);
            weight *= 1.0 / (1.0 + difference * difference * 4.0) + 0.0001;
            sum += texelFetch(FogSampler, ivec2(texel), 0) * weight;
            total += weight;
        }
    }
    fragColor = sum / total;
}
