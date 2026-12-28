#version 150

// Premultiplied: RGB is added light, A the share of the background that is covered.

uniform sampler2D Sampler0;
uniform sampler2D DepthSampler;
uniform float SoftEdges;

in vec2 texCoord;
in vec4 vertexColor;
in vec4 clip;

out vec4 fragColor;

void main() {
    float shape = texture(Sampler0, texCoord).r;
    // Clouds (last row of the atlas) dissolve where they touch terrain instead of being cut off.
    if (SoftEdges > 0.5 && texCoord.y > 0.75) {
        float scene = 0.05 / max(1.0 - texture(DepthSampler, clip.xy / clip.w * 0.5 + 0.5).r, 0.00005);
        shape *= clamp((scene - clip.w) / 3.5, 0.0, 1.0);
    }
    fragColor = vertexColor * shape;
}
