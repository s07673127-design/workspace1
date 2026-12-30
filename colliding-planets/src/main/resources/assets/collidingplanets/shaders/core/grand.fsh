#version 150

#moj_import <collidingplanets:cosmos_common.glsl>

uniform vec3 Middle;
uniform vec3 SideX;
uniform vec3 SideY;
uniform vec4 Scene;        // kind of event, progress, seed; size of the moon in radians
uniform vec4 Look;         // daylight, visibility
uniform float Horizon;
uniform float Time;

in vec3 ray;
out vec4 fragColor;

const float BURST = 0.38;
const float HIT = 0.34;
const float CRASH = 0.50;

mat2 turn(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }

/** The surface of the red giant: bubbles as large as worlds. */
vec4 giant(vec2 p, vec2 u, float a, float t) {
    float grown = smoothstep(0.0, 0.22, t);
    float fall = smoothstep(0.335, 0.378, t);
    float unrest = smoothstep(0.20, 0.34, t);
    float size = mix(0.010, 0.17, grown * grown) * (1.0 + 0.035 * sin(Time * 1.3) * grown + 0.05 * unrest * sin(Time * 5.0)) * mix(1.0, 0.07, fall * fall);
    float r = a / size;
    vec3 c = vec3(0.0);
    float cover = 0.0;
    float hot = max(fall, 0.35 * unrest);
    if (r < 1.0) {
        float z = sqrt(1.0 - r * r);
        vec3 n = vec3(p / size, z);
        n.xz = turn(Time * 0.03) * n.xz;
        float bubbles = fbm3(n * 3.2 + vec3(0.0, Time * 0.05, Scene.z) + 1.2 * fbm3(n * 5.0 - Time * 0.04));
        float cells = fbm3(n * 11.0 + Time * 0.09);
        float heat = clamp(bubbles * 1.25 + cells * 0.45 - 0.35 + hot, 0.0, 1.4);
        c = mix(vec3(0.42, 0.045, 0.01), vec3(1.0, 0.36, 0.07), smoothstep(0.15, 0.55, heat));
        c = mix(c, vec3(1.0, 0.86, 0.50), smoothstep(0.55, 1.0, heat));
        c = mix(c, vec3(0.88, 0.95, 1.0), fall);
        c *= 0.45 + 0.75 * pow(z, 0.55);
        cover = smoothstep(1.0, 1.0 - 0.012 / max(size, 0.012), r);
        c *= cover;
    }
    float out0 = max(r - 1.0, 0.0);
    float flames = fbm3(vec3(u * 4.0, out0 * 2.5 - Time * 0.22));
    float reach = 1.7 - 0.7 * unrest;
    vec3 tone = mix(vec3(1.0, 0.34, 0.09), vec3(0.70, 0.86, 1.0), fall);
    c += tone * (exp(-out0 * 5.5 * reach) * (0.45 + 1.1 * flames) + exp(-out0 * 1.25) * 0.20) * (1.0 - cover) * (0.25 + 0.75 * grown + fall);
    float cross0 = exp(-abs(p.x) * 220.0) * exp(-abs(p.y) * 9.0) + exp(-abs(p.y) * 220.0) * exp(-abs(p.x) * 9.0);
    c += tone * cross0 * (0.6 * (1.0 - grown) + 1.2 * fall) * (1.0 - cover);
    return vec4(c, cover);
}

vec3 nova(vec2 p, vec2 u, float a, float t) {
    float k = (t - BURST) / (1.0 - BURST);
    float left = 1.0 - k;
    vec3 c = vec3(0.0);
    for (float i = 0.0; i < 3.0; i += 1.0) {
        float age = clamp(k * 1.7 - i * 0.10, 0.0, 1.0);
        float front = 2.7 * pow(age, 0.62);
        float x = a - front - 0.09 * front * (fbm3(vec3(u * 2.8, i * 4.0 + Time * 0.03)) - 0.5);
        float ring = exp(-pow(x / (0.012 + 0.035 * age), 2.0));
        float wake = x < 0.0 ? exp(x / (0.12 + 0.30 * age)) * (0.4 + fbm3(vec3(u * 8.0, a * 6.0 - Time * 0.2))) : 0.0;
        vec3 tone = mix(vec3(0.50, 0.85, 1.0), vec3(0.95, 0.45, 1.0), fract(i * 0.5));
        c += tone * (ring + wake * 0.22) * smoothstep(0.0, 0.03, age) * pow(1.0 - age, 1.3) * 1.3;
    }
    float rays = pow(valueNoise(vec3(u * 15.0, Time * 0.04)), 3.0) + 0.6 * pow(valueNoise(vec3(u * 37.0, 3.0)), 4.0);
    c += vec3(0.80, 0.92, 1.0) * rays * exp(-a / (0.25 + 1.2 * k)) * pow(left, 5.0) * 2.4;
    c += vec3(0.95, 0.98, 1.0) * exp(-a / (0.05 + 0.26 * pow(left, 4.0))) * pow(left, 3.0) * 1.7;
    // The gas of the star: threads of hydrogen and oxygen around a blue heart.
    float size = 0.10 + 0.46 * (1.0 - exp(-k * 3.4));
    vec2 q = p / size;
    q.x *= 0.82;
    float r = length(q);
    if (r < 2.2) {
        vec3 w = vec3(q * 1.9, Scene.z + Time * 0.006);
        float n = fbm3(w);
        float m = fbm3(w * 2.3 + 2.2 * n);
        float threads = pow(1.0 - abs(2.0 * fbm3(w * 2.9 + 1.8 * m) - 1.0), 7.0);
        float fine = pow(1.0 - abs(2.0 * fbm3(w * 6.5 + m) - 1.0), 6.0);
        float edge = 0.95 + (n - 0.5) * 0.75;
        float inside = smoothstep(edge + 0.10, edge - 0.25, r);
        float shell = exp(-pow((r - edge + 0.06) / 0.15, 2.0));
        vec3 red = vec3(1.0, 0.26, 0.16);
        vec3 green = vec3(0.22, 0.95, 0.72);
        vec3 gold = vec3(1.0, 0.74, 0.32);
        vec3 gas = mix(mix(red, gold, smoothstep(0.40, 0.62, m)), green, smoothstep(0.46, 0.66, n) * 0.8);
        vec3 light = gas * (threads * 1.15 + fine * 0.55) * inside + gas * shell * (0.22 + 0.8 * threads);
        light += mix(vec3(0.16, 0.30, 0.95), vec3(0.45, 0.28, 0.95), m) * inside * exp(-r * 1.3) * (0.30 + 0.75 * m);
        c += light * smoothstep(0.03, 0.30, k);
    }
    // What is left of the star: a lighthouse that turns twice in three seconds.
    float pulsar = smoothstep(0.25, 0.45, k);
    if (pulsar > 0.0) {
        float bearing = Time * 2.1;
        vec2 axis = vec2(cos(bearing), sin(bearing) * 0.45);
        axis /= length(axis);
        float along = abs(dot(p, axis));
        float across = abs(p.x * axis.y - p.y * axis.x);
        c += vec3(0.62, 0.82, 1.0) * exp(-across / (0.004 + along * 0.055)) * exp(-along * 5.0) * 0.75 * pulsar;
        c += vec3(1.0) * exp(-a * 95.0) * 1.6 * pulsar * (0.8 + 0.2 * sin(Time * 8.4));
    }
    return c;
}

/** One spiral galaxy with its arms, dust and young stars. */
vec3 galaxy(vec2 p, float lean, float squash, float spin, float size, vec3 core, vec3 arms, float tide, vec2 other, float birth, float seed) {
    // The neighbour pulls the near side towards it and leaves the far side behind.
    float pull = dot(p, other) / size;
    p -= other * tide * pull * abs(pull) * size * 0.22;
    vec2 q = turn(lean) * p / size;
    q.y /= squash;
    float r = length(q);
    if (r > 2.6) {
        return vec3(0.0);
    }
    float wind = log(r + 0.06) * (2.7 - 0.7 * tide);
    float arm = 0.5 + 0.5 * cos(2.0 * (atan(q.y, q.x) - wind - spin));
    vec2 s = turn(-spin - log(r + 0.25) * 1.6) * q;
    float n = fbm3(vec3(s * 4.0, seed));
    float m = fbm3(vec3(s * 10.0, seed + 5.0));
    arm = pow(arm, 1.8) * (0.35 + 1.3 * n);
    float fall = exp(-r * 1.9) * smoothstep(2.6, 1.6, r);
    float dust = smoothstep(0.50, 0.68, fbm3(vec3(s * 6.0 + 4.0, seed + 9.0))) * smoothstep(0.08, 0.30, r);
    vec3 c = core * (exp(-r * 13.0) * 1.7 + exp(-r * 4.2) * 0.65);
    c += arms * (arm * 1.9 + 0.16) * fall * smoothstep(0.02, 0.22, r);
    c += vec3(1.0, 0.36, 0.62) * smoothstep(0.55, 0.78, m) * arm * fall * (0.9 + 2.6 * birth);
    c *= 1.0 - 0.60 * dust;
    vec2 grid = s * 46.0;
    vec2 cell = floor(grid);
    float star = step(0.80, hash2(cell + seed)) * smoothstep(0.42, 0.0, length(fract(grid) - 0.5));
    c += mix(vec3(0.70, 0.85, 1.0), vec3(1.0, 0.85, 0.65), hash2(cell + 7.0)) * star * fall * (0.35 + arm) * 1.3;
    return c;
}

vec3 galaxies(vec2 p, float t) {
    float apart = mix(0.92, 0.15, smoothstep(0.0, 0.42, t));
    apart = mix(apart, 0.36, smoothstep(0.42, 0.56, t));
    apart = mix(apart, 0.0, smoothstep(0.56, 0.73, t));
    float bearing = 0.35 + 2.7 * smoothstep(0.25, 0.73, t);
    vec2 way = vec2(cos(bearing), sin(bearing));
    float tide = smoothstep(0.24, 0.46, t);
    float one = smoothstep(0.64, 0.80, t);
    float birth = exp(-pow((t - 0.44) / 0.07, 2.0)) + exp(-pow((t - 0.73) / 0.07, 2.0));
    vec3 c = vec3(0.0);
    if (one < 1.0) {
        c += galaxy(p + way * apart * 0.52, 0.5, 0.52, -Time * 0.022, 0.36, vec3(1.0, 0.86, 0.60), vec3(0.38, 0.58, 1.0), tide, way, birth, Scene.z) * (1.0 - one);
        c += galaxy(p - way * apart * 0.48, -0.9, 0.70, Time * 0.026, 0.29, vec3(1.0, 0.72, 0.48), vec3(0.72, 0.48, 1.0), tide, -way, birth, Scene.z + 20.0) * (1.0 - one);
    }
    if (tide > 0.0) {
        // Two streams of stars are thrown out in wide arcs, and a bridge of light joins the hearts.
        float r = length(p);
        float at = atan(p.y, p.x);
        for (float i = 0.0; i < 2.0; i += 1.0) {
            float turned = mod(at - bearing + PI * i + 0.55, 2.0 * PI);
            float path = 0.24 + 0.17 * turned * (0.55 + 0.45 * tide) + 0.03 * sin(turned * 3.0 + i * 2.0);
            float wide = 0.026 + 0.026 * turned;
            float stream = exp(-pow((r - path) / wide, 2.0)) * smoothstep(0.0, 0.7, turned) * smoothstep(3.7, 1.4, turned);
            float grain = 0.35 + 1.1 * fbm3(vec3(p * 17.0, 3.0 + i));
            c += mix(vec3(0.42, 0.62, 1.0), vec3(0.85, 0.55, 1.0), i) * stream * grain * tide * (1.0 - 0.45 * smoothstep(0.80, 1.0, t)) * 0.85;
        }
        float along = dot(p, way);
        float across = dot(p, vec2(-way.y, way.x));
        c += vec3(1.0, 0.62, 0.78) * exp(-pow(across / 0.035, 2.0)) * smoothstep(apart * 0.55 + 0.03, apart * 0.35, abs(along)) * tide * (1.0 - one) * (0.25 + 0.7 * fbm3(vec3(p * 13.0, 6.0)));
    }
    if (one > 0.0) {
        // One new galaxy: a golden heart, shells of old stars and a ring of newborn ones.
        vec2 q = turn(0.35) * p;
        q.y /= 0.72;
        float r = length(q) / 0.40;
        vec2 s = turn(Time * 0.02 - log(r + 0.2) * 1.9) * q;
        float n = fbm3(vec3(s * 9.0, 2.0));
        vec3 light = vec3(1.0, 0.84, 0.58) * (exp(-r * 10.0) * 1.8 + exp(-r * 3.0) * 0.85);
        light += vec3(0.95, 0.70, 0.60) * exp(-r * 1.6) * (0.10 + 0.40 * n) * (0.75 + 0.25 * sin(r * 21.0));
        float ring = exp(-pow((r - 0.62 - (n - 0.5) * 0.30) / 0.13, 2.0));
        light += mix(vec3(0.42, 0.66, 1.0), vec3(1.0, 0.42, 0.70), smoothstep(0.42, 0.62, n)) * ring * (0.35 + 1.5 * n) * 0.95;
        vec2 grid = s * 95.0;
        light += vec3(0.80, 0.90, 1.0) * step(0.80, hash2(floor(grid))) * smoothstep(0.42, 0.0, length(fract(grid) - 0.5)) * exp(-r * 1.5) * 1.1;
        c += light * one;
    }
    float middle = length(p);
    c += mix(vec3(1.0, 0.72, 0.86), vec3(1.0, 0.94, 0.84), birth) * birth * (exp(-middle * 13.0) * 1.1 + exp(-middle * 3.6) * 0.38);
    return c;
}

/** Fire on the face of the moon and dust around it. The moon itself and the pieces are drawn separately. */
vec3 struck(vec2 p, float t) {
    float k = (t - HIT) / (1.0 - HIT);
    float heal = 1.0 - smoothstep(0.70, 0.93, k);
    vec2 q = p / Scene.w;
    float r = length(q);
    vec2 h = q - vec2(-0.34, 0.26);
    float away = length(h);
    vec3 c = vec3(0.0);
    float rim = 1.0 - smoothstep(0.985, 1.005, r);
    if (rim > 0.0) {
        float z = sqrt(max(1.0 - r * r, 0.0));
        // Bent by the ball, so that nothing looks painted on a plate.
        vec3 n = vec3(q, z);
        float open = 1.9 * (1.0 - exp(-k * 9.0));
        float rough = fbm3(n * 4.0 + Scene.z);
        float crack = pow(1.0 - abs(2.0 * fbm3(n * 2.6 + 1.3 * rough + Scene.z) - 1.0), 22.0);
        crack += 0.6 * pow(1.0 - abs(2.0 * fbm3(n * 6.0 + rough) - 1.0), 20.0);
        float beat = 0.8 + 0.2 * sin(Time * 1.7 + rough * 9.0);
        float reached = smoothstep(open, open - 0.5, away + rough * 0.5);
        c += mix(vec3(1.0, 0.24, 0.04), vec3(1.0, 0.78, 0.36), crack) * min(crack, 1.2) * reached * beat * 1.5;
        float lake = smoothstep(0.36, 0.20, away + (rough - 0.5) * 0.22);
        float crust = smoothstep(0.42, 0.62, fbm3(n * 13.0 + Time * 0.05));
        c += mix(vec3(1.0, 0.82, 0.42), vec3(0.85, 0.16, 0.03), crust) * lake * (1.0 - 0.35 * smoothstep(0.2, 0.7, k)) * 1.2;
        c += vec3(1.0, 0.40, 0.12) * exp(-away * 3.0) * 0.45;
        float front = away - k * 15.0;
        c += vec3(1.0, 0.80, 0.55) * exp(-pow(front / 0.09, 2.0)) * smoothstep(0.20, 0.05, k) * 1.3;
        c *= rim;
    }
    // Vaporised rock shoots into space on the side of the impact.
    vec2 up = normalize(vec2(-0.34, 0.26));
    float forward = dot(h, up);
    float side = abs(dot(h, vec2(-up.y, up.x)));
    float far = 5.0 * (1.0 - exp(-k * 7.0));
    float plume = exp(-pow(side / (0.10 + 0.42 * max(forward, 0.0)), 2.0)) * smoothstep(-0.05, 0.25, forward) * smoothstep(far, far * 0.35, forward);
    float smoke = fbm3(vec3(h * 2.4 - up * k * 11.0, 4.0));
    c += mix(vec3(1.0, 0.36, 0.12), vec3(1.0, 0.82, 0.60), smoke) * plume * smoke * exp(-k * 5.5) * 1.6;
    float ringFront = r - 1.0 - k * 22.0;
    c += vec3(0.72, 0.85, 1.0) * exp(-pow(ringFront / (0.08 + k * 1.3), 2.0)) * smoothstep(0.30, 0.0, k) * 0.75;
    // Dust gathers in a ring, in the same plane as the pieces.
    vec2 e = turn(-0.32) * q;
    e.y /= 0.24;
    float disc = length(e);
    float hidden = e.y > 0.0 ? 1.0 - rim : 1.0;
    float bands = 0.55 + 0.45 * sin(disc * 19.0) * sin(disc * 7.0 + 2.0);
    float dusty = smoothstep(1.35, 1.65, disc) * smoothstep(3.0, 2.3, disc) * bands * (0.5 + 0.9 * fbm3(vec3(turn(Time * 0.05 / max(disc, 1.0)) * e * 2.5, 1.0)));
    c += mix(vec3(0.95, 0.52, 0.28), vec3(0.72, 0.70, 0.76), smoothstep(0.25, 0.65, k)) * dusty * hidden * smoothstep(0.12, 0.40, k) * 0.70;
    c += vec3(1.0, 0.50, 0.22) * exp(-max(r - 1.0, 0.0) * 2.6) * exp(-k * 2.2) * 0.55 * (1.0 - rim);
    return c * heal;
}

/** A small sun: colour of its valleys and of its peaks. */
vec3 sun(vec2 p, float size, vec3 low, vec3 high, float seed, inout float cover) {
    float r = length(p) / size;
    vec3 c = vec3(0.0);
    float body = 0.0;
    if (r < 1.0) {
        float z = sqrt(1.0 - r * r);
        vec3 n = vec3(p / size, z);
        n.xz = turn(Time * 0.10) * n.xz;
        float heat = fbm3(n * 4.0 + vec3(seed, Time * 0.12, 0.0) + fbm3(n * 7.0 - Time * 0.09));
        c = mix(low, high, smoothstep(0.35, 0.95, heat)) * (0.55 + 0.65 * pow(z, 0.5));
        body = smoothstep(1.0, 0.95, r);
        c *= body;
    }
    float away = max(r - 1.0, 0.0);
    vec2 u = p / max(length(p), 0.0001);
    c += mix(low, high, 0.45) * (1.0 - body) * (exp(-away * 4.5) * (0.35 + 1.1 * fbmLight(vec3(u * 4.0, seed + away * 2.0 - Time * 0.4))) + exp(-away * 1.1) * 0.22);
    cover = max(cover, body);
    return c;
}

/** Two suns on their last orbits. */
vec4 dance(vec2 p, float t) {
    float s = t / CRASH;
    float apart = mix(0.62, 0.15, pow(s, 1.5));
    float bearing = 0.5 + 3.5 * s + 13.0 * pow(s, 6.0);
    vec2 way = vec2(cos(bearing), sin(bearing) * 0.62);
    // The nearer sun hides the farther one.
    float cover = 0.0;
    float other = 0.0;
    float beat = 1.0 + 0.05 * s * sin(Time * 6.0);
    vec3 blue = sun(p - way * apart * 0.42, 0.080 * beat, vec3(0.16, 0.38, 1.0), vec3(0.90, 0.97, 1.0), 3.0, cover);
    vec3 gold = sun(p + way * apart * 0.58, 0.115 * beat, vec3(1.0, 0.30, 0.05), vec3(1.0, 0.88, 0.48), 11.0, other);
    vec3 c = way.y < 0.0 ? blue + gold * (1.0 - cover) : gold + blue * (1.0 - other);
    // Fire flows from one to the other and is thrown out in a spiral.
    vec2 dir = normalize(way);
    float along = dot(p, dir) + apart * 0.08;
    float across = dot(p, vec2(-dir.y, dir.x)) + 0.05 * sin(along * 14.0 + Time * 1.5) * s;
    float flow = fbm3(vec3(along * 13.0 - Time * 1.4, across * 26.0, 1.0));
    float bridge = exp(-pow(across / (0.018 + 0.030 * s), 2.0)) * smoothstep(apart * 0.62, apart * 0.40, abs(along)) * smoothstep(0.30, 0.75, s);
    c += mix(vec3(1.0, 0.40, 0.12), vec3(0.80, 0.90, 1.0), smoothstep(-0.1, 0.1, along)) * bridge * flow * 2.6 * (1.0 - max(cover, other));
    float r = length(p);
    float spiral = 0.5 + 0.5 * cos(2.0 * (atan(p.y, p.x) - bearing + log(r + 0.03) * 3.2));
    float gas = fbm3(vec3(turn(-bearing) * p * 9.0, 5.0));
    c += mix(vec3(1.0, 0.45, 0.16), vec3(0.55, 0.45, 1.0), smoothstep(0.1, 0.6, r)) * pow(spiral, 3.0) * gas * exp(-r * 4.0) * smoothstep(0.35, 0.95, s) * 1.3 * (1.0 - max(cover, other));
    return vec4(c, max(cover, other));
}

/** After the crash: an hourglass of gas, three rings, two jets and one new star. */
vec3 hourglass(vec2 p, vec2 u, float a, float t) {
    float k = (t - CRASH) / (1.0 - CRASH);
    float left = 1.0 - k;
    vec3 c = vec3(0.0);
    for (float i = 0.0; i < 3.0; i += 1.0) {
        float age = clamp(k * 1.8 - i * 0.12, 0.0, 1.0);
        float front = 2.8 * pow(age, 0.6);
        float x = a - front - 0.05 * front * (fbmLight(vec3(u * 3.0, i * 6.0)) - 0.5);
        c += mix(vec3(1.0, 0.78, 0.34), vec3(0.72, 0.42, 1.0), i * 0.5) * exp(-pow(x / (0.014 + 0.04 * age), 2.0)) * smoothstep(0.0, 0.03, age) * pow(1.0 - age, 1.3) * 1.3;
    }
    c += vec3(1.0, 0.95, 0.86) * exp(-a / (0.04 + 0.30 * pow(left, 4.0))) * pow(left, 3.0) * 1.6;
    float size = 0.13 + 0.50 * (1.0 - exp(-k * 3.0));
    vec2 q = turn(0.42) * p / size;
    float y = abs(q.y);
    if (length(q) < 2.4) {
        float n = fbm3(vec3(q * 2.2, Scene.z + Time * 0.01));
        float m = fbm3(vec3(q * 6.0 + 2.0 * n, 3.0 - Time * 0.008));
        float threads = pow(1.0 - abs(2.0 * m - 1.0), 6.0);
        float wide = 0.13 + 0.62 * pow(y, 0.75) + (n - 0.5) * 0.22;
        float wall = exp(-pow((abs(q.x) - wide) / (0.05 + 0.06 * y), 2.0));
        float inside = smoothstep(wide + 0.05, wide - 0.25, abs(q.x));
        float fade = exp(-y * 1.15) * smoothstep(2.3, 1.2, length(q));
        vec3 gas = mix(vec3(1.0, 0.70, 0.26), mix(vec3(1.0, 0.28, 0.42), vec3(0.45, 0.35, 1.0), smoothstep(0.35, 0.65, n)), smoothstep(0.0, 0.8, y));
        c += gas * (wall * (0.35 + 1.5 * threads) + inside * (0.10 + 0.75 * threads)) * fade * 1.35 * smoothstep(0.02, 0.25, k);
        for (float i = -1.0; i < 2.0; i += 1.0) {
            vec2 e = vec2(q.x, (q.y - i * 0.62) / 0.30);
            float ring = abs(length(e) - (i == 0.0 ? 0.42 : 0.78));
            float beads = 0.55 + 0.9 * fbmLight(vec3(normalize(e) * 7.0, i));
            c += (i == 0.0 ? vec3(1.0, 0.85, 0.50) : vec3(1.0, 0.42, 0.55)) * exp(-pow(ring / 0.035, 2.0)) * beads * (i == 0.0 ? 1.0 : 0.55) * smoothstep(0.10, 0.35, k);
        }
        float knots = 0.5 + 0.9 * fbmLight(vec3(q.x * 9.0, y * 7.0 - Time * 0.9, 8.0));
        c += vec3(0.55, 0.78, 1.0) * exp(-abs(q.x) / (0.012 + 0.035 * y)) * exp(-y * 0.9) * knots * smoothstep(0.03, 0.15, k) * 0.95;
    }
    float beat = 0.9 + 0.1 * sin(Time * 5.0);
    c += vec3(0.86, 0.93, 1.0) * beat * (exp(-a * 60.0) * 1.8 + exp(-a * 13.0) * 0.5);
    return c;
}

/** A giant with rings flies past. Its size and the rings are worked out in space, so they can reach over the player. */
vec4 rogue(vec3 d, float t) {
    float x = (t - 0.5) * 2.0;
    float near = exp(-x * x * 5.0);
    float size = mix(0.045, 0.56, near);
    float side = 1.55 * sign(x) * pow(abs(x), 1.25);
    vec3 centre = normalize(Middle * cos(side) + SideX * sin(side) + SideY * 0.10 * x);
    vec3 light = normalize(-SideX * 0.75 + SideY * 0.45 - Middle * 0.42);
    vec3 pole = normalize(SideY * 0.86 + SideX * 0.40 + Middle * 0.32);
    vec3 east = normalize(cross(pole, Middle));
    vec3 c = vec3(0.0);
    float cover = 0.0;
    float along = dot(d, centre);
    float off = length(d * along - centre);
    float hit = 9.0;
    if (along > 0.0 && off < size) {
        hit = along - sqrt(size * size - off * off);
        vec3 n = (d * hit - centre) / size;
        vec3 l = vec3(dot(n, east), dot(n, pole), dot(n, cross(east, pole)));
        l.xz = turn(Time * 0.045) * l.xz;
        // One storm as large as a world turns in the clouds.
        vec3 eye = normalize(vec3(sin(1.2), -0.34, cos(1.2)));
        float storm = exp(-pow(length((l - eye) * vec3(1.0, 1.7, 1.0)) / 0.30, 2.0));
        l.xy = turn(storm * 2.6) * (l.xy - eye.xy) + eye.xy;
        float swirl = fbm3(l * vec3(5.0, 9.0, 5.0) + 0.8 * fbm3(l * 9.0 + Time * 0.02));
        float lat = l.y + (swirl - 0.5) * 0.13;
        float bands = 0.5 + 0.5 * sin(lat * 23.0 + 1.6 * sin(lat * 9.0));
        float fine = fbm3(vec3(l.x * 7.0, lat * 46.0, l.z * 7.0));
        c = mix(vec3(0.10, 0.17, 0.38), vec3(0.32, 0.62, 0.70), bands);
        c = mix(c, vec3(0.86, 0.82, 0.90), smoothstep(0.45, 0.78, fine) * 0.60);
        c = mix(c, vec3(0.46, 0.22, 0.56), smoothstep(0.35, 0.70, abs(l.y)) * 0.65);
        c = mix(c, vec3(0.98, 0.62, 0.50), storm * (0.55 + 0.5 * swirl));
        float lit = smoothstep(-0.12, 0.55, dot(n, light));
        // The rings throw their shadow on the clouds.
        float toRing = -dot(n, pole) / dot(light, pole);
        float shade = length(n + light * toRing);
        c *= 1.0 - 0.50 * step(0.0, toRing) * smoothstep(1.25, 1.75, shade) * smoothstep(2.60, 2.05, shade);
        c *= 0.045 + 1.05 * lit;
        float dark = 1.0 - lit;
        // Lightning on the night side and auroras around the poles.
        vec3 cell = floor(l * 6.0);
        float when = floor(Time * 2.5 + hash3(cell) * 9.0);
        float bolt = step(0.965, hash3(cell + when)) * exp(-5.0 * length(fract(l * 6.0) - 0.5)) * smoothstep(0.9, 0.0, fract(Time * 2.5 + hash3(cell) * 9.0));
        c += vec3(0.72, 0.80, 1.0) * bolt * dark * 1.8;
        float oval = exp(-pow((abs(l.y) - 0.90 - 0.03 * swirl) / 0.028, 2.0));
        c += vec3(0.25, 1.0, 0.70) * oval * (0.35 + 0.9 * fbmLight(vec3(atan(l.z, l.x) * 5.0, Time * 0.6, 2.0))) * 0.9;
        float facing = clamp(dot(n, -d), 0.0, 1.0);
        c = mix(c, vec3(0.42, 0.72, 1.0) * (0.05 + lit), pow(1.0 - facing, 3.0) * 0.85);
        cover = smoothstep(size, size - 0.003, off);
        c *= cover;
    }
    if (along > 0.0) {
        float rimLit = smoothstep(-0.7, 0.7, dot((d * along - centre) / max(off, 0.001), light));
        c += vec3(0.36, 0.66, 1.0) * (1.0 - cover) * (exp(-max(off - size, 0.0) / (size * 0.05)) * 0.8 + exp(-max(off - size, 0.0) / (size * 0.35)) * 0.16) * (0.1 + rimLit);
    }
    float reach = dot(centre, pole) / dot(d, pole);
    if (reach > 0.0 && reach < hit) {
        vec3 q = (d * reach - centre) / size;
        float r = length(q);
        float ring = smoothstep(1.35, 1.40, r) * smoothstep(2.50, 2.38, r) * smoothstep(0.012, 0.03, abs(r - 2.02));
        if (ring > 0.0) {
            float grooves = 0.35 + 0.65 * valueNoise(vec3(r * 42.0, 1.0, 1.0)) * (0.6 + 0.6 * valueNoise(vec3(r * 11.0, 2.0, 1.0)));
            // The planet's shadow lies across them.
            float back = dot(q, light);
            float shadow = back < 0.0 ? smoothstep(0.90, 1.04, length(q - light * back)) : 1.0;
            float dense = ring * grooves * 0.88;
            vec3 ice = mix(vec3(0.80, 0.66, 0.52), vec3(0.72, 0.86, 1.0), smoothstep(1.4, 2.4, r)) * (0.08 + 0.95 * shadow);
            c = mix(c, ice, dense);
            cover = mix(cover, 1.0, dense);
        }
    }
    // Four of its moons come along.
    for (float i = 0.0; i < 4.0; i += 1.0) {
        float bearing = i * 1.7 + Time * 0.02 / (1.0 + i);
        vec3 at = normalize(centre + (east * cos(bearing) + cross(east, pole) * sin(bearing)) * size * (2.9 + i * 0.75) + pole * size * 0.25 * sin(i * 3.0));
        float small = size * (0.045 + 0.022 * fract(i * 0.61 + 0.3));
        float o = length(d * dot(d, at) - at) / small;
        if (o < 1.0 && dot(d, at) > 0.0) {
            vec3 n = normalize((d * dot(d, at) - at) / small - d * sqrt(1.0 - o * o));
            float solid = smoothstep(1.0, 0.92, o);
            vec3 rock = mix(vec3(0.75, 0.70, 0.62), vec3(0.62, 0.42, 0.34), fract(i * 0.37)) * (0.6 + 0.7 * fbmLight(n * 4.0 + i));
            c = mix(c, rock * (0.04 + smoothstep(-0.1, 0.6, dot(n, light))), solid);
            cover = max(cover, solid);
        }
    }
    return vec4(c, cover);
}

/** Dust and far rocks of the asteroid river. The large ones are drawn separately. */
vec3 river(vec3 d, float t) {
    vec3 flow = normalize(SideX * 0.94 + SideY * 0.34);
    vec3 up = cross(flow, Middle);
    float height = asin(clamp(dot(d, up), -1.0, 1.0));
    float along = atan(dot(d, flow), dot(d, Middle));
    float come = smoothstep(0.0, 0.18, t) * smoothstep(1.0, 0.88, t);
    float n = fbm3(vec3(along * 2.2 - Time * 0.05, height * 6.0, Scene.z));
    float m = fbm3(vec3(along * 9.0 - Time * 0.13, height * 21.0, 4.0 + n));
    float belt = exp(-pow((height + (n - 0.5) * 0.24) / 0.20, 2.0));
    vec3 c = mix(vec3(0.30, 0.17, 0.10), vec3(0.95, 0.66, 0.40), m) * belt * (0.12 + 1.1 * m * m) * 0.85;
    for (float i = 0.0; i < 3.0; i += 1.0) {
        vec2 q = vec2(along - Time * (0.012 + 0.010 * i), height) * (62.0 - 15.0 * i);
        vec2 cell = floor(q);
        vec3 r = hash33(vec3(cell, i));
        vec2 f = fract(q) - 0.3 - 0.4 * r.xy;
        float size = 0.07 + 0.20 * r.z * r.z;
        float rock = smoothstep(size, size * 0.6, length(f) * (1.0 + 0.4 * sin(atan(f.y, f.x) * 3.0 + r.x * 20.0)));
        c = mix(c, vec3(0.42, 0.33, 0.27) * (0.22 + 1.0 * smoothstep(-size, size, f.y - f.x)), rock * step(0.45, hash2(cell + i * 7.0)) * smoothstep(0.30, 0.12, abs(height)));
    }
    return c * come;
}

void main() {
    vec3 d = normalize(ray);
    if (Horizon > 0.5 && d.y < -0.04) {
        discard;
    }
    float a = acos(clamp(dot(d, Middle), -1.0, 1.0));
    vec2 flat0 = vec2(dot(d, SideX), dot(d, SideY));
    vec2 u = flat0 / max(length(flat0), 0.0001);
    vec2 p = u * a;
    float t = Scene.y;
    vec3 c = vec3(0.0);
    float cover = 0.0;
    if (Scene.x < 0.5) {
        if (t < BURST) {
            vec4 star = giant(p, u, a, t);
            c = star.rgb;
            cover = star.a;
        } else {
            c = nova(p, u, a, t);
        }
    } else if (Scene.x < 1.5) {
        c = a < 1.4 ? galaxies(p, t) : vec3(0.0);
    } else if (Scene.x < 2.5) {
        c = t > HIT ? struck(p, t) : vec3(0.0);
    } else if (Scene.x < 3.5) {
        if (t < CRASH) {
            vec4 suns = dance(p, t);
            c = suns.rgb;
            cover = suns.a;
        } else {
            c = hourglass(p, u, a, t);
        }
    } else if (Scene.x < 4.5) {
        vec4 giantWorld = rogue(d, t);
        c = giantWorld.rgb;
        cover = giantWorld.a;
    } else {
        c = river(d, t);
    }
    float haze = Horizon > 0.5 ? smoothstep(-0.03, 0.12, d.y) : 1.0;
    float show = Look.y * haze;
    c = clamp(c, 0.0, 1.0) * show * (1.0 - 0.45 * Look.x);
    fragColor = vec4(c, max(cover * show, max(c.r, max(c.g, c.b)) * 0.35));
}
