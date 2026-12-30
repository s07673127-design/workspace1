#version 150

in vec3 Position;

uniform mat4 InvViewProj;

out vec3 ray;

void main() {
    vec4 far = InvViewProj * vec4(Position.xy, 1.0, 1.0);
    vec4 near = InvViewProj * vec4(Position.xy, -1.0, 1.0);
    ray = far.xyz / far.w - near.xyz / near.w;
    gl_Position = vec4(Position.xy, 1.0, 1.0);
}
