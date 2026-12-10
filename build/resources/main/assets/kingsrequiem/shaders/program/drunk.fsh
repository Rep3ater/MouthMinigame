#version 150

// Drunk screen effect. Intensity goes from 0 (sober) to 1 (blackout drunk).
uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float DrunkTime;
// Current balance lean, -1..1 (negative = left, positive = right).
uniform float Lean;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

vec3 sampleScene(vec2 uv) {
    return texture(DiffuseSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
}

void main() {
    float I = clamp(Intensity, 0.0, 1.0);
    float t = DrunkTime;
    vec2 uv = texCoord;

    // Slow breathing zoom around the center.
    vec2 centered = uv - 0.5;
    centered *= 1.0 - 0.02 * I * (0.5 + 0.5 * sin(t * 0.8));
    uv = centered + 0.5;

    // Gentle wavy warp.
    uv += vec2(sin(uv.y * 6.0 + t * 1.3), cos(uv.x * 5.0 + t * 1.1)) * 0.006 * I;

    // The view smears toward the side you're leaning.
    uv.x -= Lean * 0.01 * I;

    // Chromatic split.
    float ca = 0.004 * I;
    vec3 base;
    base.r = sampleScene(uv + vec2(ca, 0.0)).r;
    base.g = sampleScene(uv).g;
    base.b = sampleScene(uv - vec2(ca, 0.0)).b;

    // Soft blur grows with intensity.
    vec2 bt = oneTexel * (1.0 + 3.0 * I);
    vec3 blur = (sampleScene(uv + vec2(bt.x, 0.0)) + sampleScene(uv - vec2(bt.x, 0.0))
               + sampleScene(uv + vec2(0.0, bt.y)) + sampleScene(uv - vec2(0.0, bt.y))) * 0.25;
    vec3 col = mix(base, blur, 0.5 * I);

    // Drifting double vision.
    vec2 ghostOffset = vec2(cos(t * 0.7), sin(t * 0.5)) * 0.015 * I;
    vec3 ghost = sampleScene(uv + ghostOffset);
    col = mix(col, ghost, 0.4 * smoothstep(0.1, 0.8, I));

    // Warm tint and a vignette.
    col = mix(col, col * vec3(1.07, 1.0, 0.86), 0.5 * I);
    float vignette = smoothstep(0.85, 0.2, length(texCoord - 0.5));
    col *= mix(1.0, vignette, 0.6 * I);

    fragColor = vec4(col, 1.0);
}
