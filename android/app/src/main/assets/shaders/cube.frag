#version 300 es
// Physically based plastic with a clear coat, lit by one photograph and three lamps.
// The formulas are the ones the web app's renderer uses, so both cubes match.
precision highp float;
precision highp samplerCube;
precision highp sampler2DShadow;

in vec3 vWorld;
in vec3 vNormal;
in vec3 vColor;
in vec2 vUv;
in vec2 vUvMask;
in vec2 vUvFilm;
in vec3 vShadow;
out vec4 fragment;

uniform vec3 uEye;
uniform vec3 uBase;          // linear colour
uniform vec4 uSurface;       // roughness, index of refraction, clear coat, clear coat roughness
uniform float uEnvLight;
uniform float uCoated;       // 1: a UV-cured layer that owns the reflections
uniform float uExposure;
uniform vec4 uLamps;         // sky, key, rim, fill
uniform vec3 uSky;
uniform float uShadowOn;
uniform vec4 uMaps;          // normal strength, coat normal strength, roughness map, mask and lip
uniform float uNormalFilm;   // 1: the normal map follows the sticker's own coordinates
uniform float uOpacity;

uniform samplerCube uEnv;
uniform sampler2DShadow uShadowMap;
uniform sampler2D uNormalMap;
uniform sampler2D uCoatMap;
uniform sampler2D uRoughMap;
uniform sampler2D uMaskMap;
uniform sampler2D uLipMap;

const float PI = 3.14159265;
const vec3 KEY = normalize(vec3(-3.5, 6.0, 7.0));
const vec3 RIM = normalize(vec3(4.0, 3.0, -4.0));
const vec3 FILL = normalize(vec3(5.5, -1.5, 3.5));

vec3 environment(vec3 direction, float roughness) {
    return textureLod(uEnv, direction, 5.0 * pow(roughness, 0.6)).rgb;
}
float fresnel(float f0, float cosine) { return f0 + (1.0 - f0) * exp2((-5.55473 * cosine - 6.98316) * cosine); }

// Reflection of one lamp on a surface of this roughness.
float ggx(vec3 light, vec3 view, vec3 normal, float f0, float roughness) {
    float a = roughness * roughness, a2 = a * a;
    vec3 h = normalize(light + view);
    float nl = clamp(dot(normal, light), 0.0, 1.0), nv = clamp(dot(normal, view), 0.0, 1.0), nh = clamp(dot(normal, h), 0.0, 1.0);
    float visible = 0.5 / max(nl * sqrt(a2 + (1.0 - a2) * nv * nv) + nv * sqrt(a2 + (1.0 - a2) * nl * nl), 1e-6);
    float d = nh * nh * (a2 - 1.0) + 1.0;
    return fresnel(f0, clamp(dot(view, h), 0.0, 1.0)) * visible * a2 / (PI * d * d);
}
vec2 reflectance(vec3 normal, vec3 view, float roughness) {
    float nv = clamp(dot(normal, view), 0.0, 1.0);
    vec4 r = roughness * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
    float a004 = min(r.x * r.x, exp2(-9.28 * nv)) * r.x + r.y;
    return vec2(-1.04, 1.04) * a004 + r.zw;
}
vec3 mirror(vec3 normal, vec3 view, float roughness) {
    return normalize(mix(reflect(-view, normal), normal, roughness * roughness));
}
mat3 frame(vec3 normal, vec2 uv) {
    vec3 q0 = dFdx(vWorld), q1 = dFdy(vWorld);
    vec2 st0 = dFdx(uv), st1 = dFdy(uv);
    vec3 q1p = cross(q1, normal), q0p = cross(normal, q0);
    vec3 t = q1p * st0.x + q0p * st1.x, b = q1p * st0.y + q0p * st1.y;
    float d = max(dot(t, t), dot(b, b));
    float s = d == 0.0 ? 0.0 : inversesqrt(d);
    return mat3(t * s, b * s, normal);
}
vec3 bent(vec3 normal, sampler2D map, vec2 uv, float strength) {
    vec3 n = texture(map, uv).xyz * 2.0 - 1.0;
    return normalize(frame(normal, uv) * vec3(n.xy * strength, n.z));
}
float lit() {
    if (uShadowOn < 0.5) return 1.0;
    float sum = 0.0;
    vec2 texel = 1.0 / vec2(textureSize(uShadowMap, 0));
    for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++)
        sum += texture(uShadowMap, vec3(vShadow.xy + vec2(x, y) * texel * 1.3, vShadow.z));
    return sum / 25.0;
}
vec3 film(vec3 c) {
    const mat3 enter = mat3(0.59719, 0.07600, 0.02840, 0.35458, 0.90834, 0.13383, 0.04823, 0.01566, 0.83777);
    const mat3 leave = mat3(1.60475, -0.10208, -0.00327, -0.53108, 1.10813, -0.07276, -0.07367, -0.00605, 1.07602);
    c = enter * (c * uExposure / 0.6);
    c = (c * (c + 0.0245786) - 0.000090537) / (c * (0.983729 * c + 0.4329510) + 0.238081);
    return clamp(leave * c, 0.0, 1.0);
}
vec3 screen(vec3 c) { return mix(pow(c, vec3(0.41666)) * 1.055 - 0.055, c * 12.92, vec3(lessThanEqual(c, vec3(0.0031308)))); }

// Adds one lamp. A call each, not an array: some drivers read constructed arrays as zero.
void lamp(vec3 colour, vec3 from, vec3 base, vec3 view, vec3 normal, vec3 coat, float f0, float roughness, float coatRoughness, inout vec3 diffuse, inout vec3 shine, inout vec3 gloss) {
    vec3 arriving = colour * clamp(dot(normal, from), 0.0, 1.0);
    diffuse += arriving * base / PI;
    shine += arriving * ggx(from, view, normal, f0, roughness);
    gloss += colour * clamp(dot(coat, from), 0.0, 1.0) * ggx(from, view, coat, 0.04, coatRoughness);
}

void main() {
    vec3 flatNormal = normalize(vNormal);
    vec3 view = normalize(uEye - vWorld);
    vec3 normal = flatNormal, coat = flatNormal;
    float occlusion = 1.0;
    if (uMaps.x > 0.0) normal = bent(flatNormal, uNormalMap, uNormalFilm > 0.5 ? vUvFilm : vUv, uMaps.x);
    if (uMaps.y > 0.0) coat = bent(flatNormal, uCoatMap, vUv, uMaps.y);
    if (uMaps.w > 0.5) {
        if (texture(uMaskMap, vUvMask).g < 0.5) discard;
        vec3 lip = texture(uLipMap, vUvMask).rgb;
        vec2 slope = lip.gb * 2.0 - 1.0;
        occlusion = lip.r;
        float amount = dot(slope, slope);
        if (amount > 0.001) {
            vec3 offset = frame(flatNormal, vUvMask) * vec3(slope, sqrt(max(1.0 - amount, 0.0))) - flatNormal;
            normal = normalize(normal + offset);
            coat = normalize(coat + offset);
        }
    }
    vec3 bend = max(abs(dFdx(flatNormal)), abs(dFdy(flatNormal)));
    float spread = max(max(bend.x, bend.y), bend.z);
    float grime = uMaps.z > 0.5 ? texture(uRoughMap, vUv).g : 1.0;
    float roughness = min(max(uSurface.x * grime, 0.0525) + spread, 1.0);
    float coatRoughness = min(max(uSurface.w * grime, 0.0525) + spread, 1.0);

    vec3 base = uBase * vColor;
    float f0 = pow((uSurface.y - 1.0) / (uSurface.y + 1.0), 2.0);
    float key = uLamps.y * lit();
    vec3 diffuse = vec3(0.0), shine = vec3(0.0), gloss = vec3(0.0);
    lamp(vec3(1.0, 0.8963, 0.7605) * key, KEY, base, view, normal, coat, f0, roughness, coatRoughness, diffuse, shine, gloss);
    lamp(vec3(0.5029, 0.6795, 1.0) * uLamps.z, RIM, base, view, normal, coat, f0, roughness, coatRoughness, diffuse, shine, gloss);
    lamp(vec3(uLamps.w), FILL, base, view, normal, coat, f0, roughness, coatRoughness, diffuse, shine, gloss);
    vec3 sky = mix(vec3(0.1812, 0.1651, 0.1441), uSky, 0.5 * normal.y + 0.5) * uLamps.x;
    diffuse += sky * base / PI * occlusion;

    vec3 ambient = environment(normal, 1.0) * uEnvLight * (uCoated > 0.5 ? 0.045 : 1.0);
    vec3 reflected = environment(mirror(normal, view, roughness), roughness) * uEnvLight * (uCoated > 0.5 ? 0.08 : 1.0);
    vec2 r = reflectance(normal, view, roughness);
    float single = f0 * r.x + r.y, total = r.x + r.y;
    float average = f0 + (1.0 - f0) * 0.047619;
    float multiple = single * average / (1.0 - (1.0 - total) * average) * (1.0 - total);
    shine += (reflected * single + ambient * multiple) * occlusion;
    diffuse += ambient * base * (1.0 - (single + multiple)) * occlusion;

    vec2 c = reflectance(coat, view, coatRoughness);
    gloss += environment(mirror(coat, view, coatRoughness), coatRoughness) * uEnvLight * (0.04 * c.x + c.y);

    vec3 light = diffuse + shine;
    light = light * (1.0 - uSurface.z * fresnel(0.04, clamp(dot(coat, view), 0.0, 1.0))) + gloss * uSurface.z;
    fragment = vec4(screen(film(light)) * uOpacity, uOpacity);
}
