#version 150

// Marches through the weather in front of each pixel. Output is premultiplied: RGB in-scattered light, A opacity.

uniform sampler2D DepthSampler;
uniform sampler2D NoiseSampler;
uniform sampler2D ZoneSampler;
uniform sampler2D InfoSampler;

uniform mat4 InvViewProj;
uniform vec2 MapOrigin;
uniform float MapSize;
uniform float Time;
uniform float MaxDistance;
uniform float MaxDensity;
uniform float Shelter;
uniform float Steps;
uniform vec3 NoiseOrigin;
uniform vec4 Flash0;
uniform vec4 Flash1;
uniform vec3 FlashColor0;
uniform vec3 FlashColor1;
uniform vec4 Vortex0;
uniform vec4 Vortex1;

in vec2 screenUv;

out vec4 fragColor;

// 3D value noise from one 2D texture whose G channel is R shifted by one slice.
float noise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv = cell.xy + vec2(37.0, 17.0) * cell.z + f.xy;
    vec2 pair = textureLod(NoiseSampler, (uv + 0.5) / 256.0, 0.0).rg;
    return mix(pair.x, pair.y, f.z);
}

// Swirling wall of a vortex, with arms winding around the axis.
float vortex(vec4 v, vec3 p) {
    if (v.z <= 0.0) {
        return 0.0;
    }
    vec2 d = p.xz - v.xy;
    float r = length(d);
    if (r > 26.0) {
        return 0.0;
    }
    float radius = 7.0 + 1.5 * sin(p.y * 0.12 + Time * 0.03);
    float wall = exp(-pow((r - radius) / 3.6, 2.0));
    float arms = 0.5 + 0.5 * sin(atan(d.y, d.x) * 3.0 * v.w + r * 0.55 + p.y * 0.22 - Time * 0.16);
    float skirt = exp(-r * 0.12) * 0.35 * arms;
    return v.z * (wall * (0.35 + 0.95 * arms) + skirt);
}

vec3 flashLight(vec4 flash, vec3 color, vec3 p) {
    if (flash.w <= 0.0) {
        return vec3(0.0);
    }
    vec3 d = p - flash.xyz;
    return color * flash.w * (1.9 / (1.0 + dot(d, d) * 0.0045));
}

void main() {
    float depth = textureLod(DepthSampler, screenUv, 0.0).r;
    vec4 point = InvViewProj * vec4(vec3(screenUv, depth) * 2.0 - 1.0, 1.0);
    vec3 end = point.xyz / point.w;
    float hit = length(end);
    vec3 direction = end / hit;
    float limit = min(hit, MaxDistance);

    // Interleaved gradient noise hides the slices.
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float transmittance = 1.0;
    vec3 light = vec3(0.0);
    float previous = 0.0;
    // A wall close by leaves little air in front of it, which needs fewer slices for the same distance between them.
    float steps = clamp(ceil(Steps * sqrt(limit / MaxDistance)), min(5.0, Steps), Steps);
    for (float i = 0.0; i < steps; i += 1.0) {
        // Short steps near the viewer, long ones in the distance.
        float t = limit * pow((i + 1.0) / steps, 1.5);
        float at = mix(previous, t, jitter);
        float span = t - previous;
        previous = t;
        vec3 p = direction * at;

        vec2 uv = (p.xz - MapOrigin) / MapSize;
        vec4 zone = textureLod(ZoneSampler, uv, 0.0);
        if (zone.a < 0.004) {
            continue;
        }
        float storm = textureLod(InfoSampler, uv, 0.0).b;

        vec3 q = (NoiseOrigin + p) / 12.0;
        q.y *= 1.5;
        float large = noise(q);
        // Each octave is displaced by the one before, which curls the clouds instead of leaving straight edges.
        float medium = noise(q * 2.0 + vec3(large * 1.4, Time * 0.004 - large, 7.0 + large));
        float small = noise(q * 4.7 + vec3(3.0 - medium * 1.6, medium * 1.2 - Time * 0.007, medium));
        float shape = large * 0.42 + medium * 0.34 + small * 0.24;
        // Storms tear the haze into distinct clouds with clearer gaps between them.
        float cloud = mix(0.55 + 0.6 * shape, 2.9 * smoothstep(0.38, 0.72, shape) + 0.20, storm);
        cloud += 2.4 * storm * (vortex(Vortex0, p) + vortex(Vortex1, p));

        float density = zone.a * MaxDensity * cloud;
        density *= mix(1.0, smoothstep(5.0, 18.0, at), Shelter);
        density *= smoothstep(0.0, 3.0, at);

        if (density * span < 0.0015) {
            // Invisible: the light in it does not have to be worked out.
            continue;
        }

        // The upper side of a cloud catches more of the ambient glow than its core.
        float above = noise(q + vec3(0.35, 0.55, 0.2));
        float shade = clamp(0.78 + (large - above) * 1.3 + (small - 0.5) * 0.35, 0.35, 1.45);
        vec3 color = zone.rgb * shade * (0.72 + 0.5 * shape);
        color += flashLight(Flash0, FlashColor0, p) * (0.35 + shape) + flashLight(Flash1, FlashColor1, p) * (0.35 + shape);

        float absorbed = 1.0 - exp(-density * span);
        light += transmittance * absorbed * color;
        transmittance *= 1.0 - absorbed;
        if (transmittance < 0.02) {
            break;
        }
    }
    // Dither against banding in the dark gradients.
    float dither = (jitter - 0.5) / 255.0;
    fragColor = vec4(light + dither, 1.0 - transmittance);
}
