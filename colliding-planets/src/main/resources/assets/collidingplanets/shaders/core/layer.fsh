#version 150

uniform sampler2D Sampler0;
uniform vec4 Part;         // from pixels to the painted corner of the texture; its last pixel

in vec3 ray;
out vec4 fragColor;

void main() {
    vec4 c = texture(Sampler0, min(gl_FragCoord.xy * Part.xy, Part.zw));
    // Less than one step of brightness, against rings in slow gradients.
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(c.rgb + grain / 255.0 * step(0.002, c.a), c.a);
}
