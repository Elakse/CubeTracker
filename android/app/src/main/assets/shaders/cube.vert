#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aColor;
layout(location = 3) in vec2 aUv;
layout(location = 4) in vec2 aUvMask;
layout(location = 5) in vec2 aUvFilm;
uniform mat4 uModel;
uniform mat4 uViewProjection;
uniform mat4 uShadow;
out vec3 vWorld;
out vec3 vNormal;
out vec3 vColor;
out vec2 vUv;
out vec2 vUvMask;
out vec2 vUvFilm;
out vec3 vShadow;
void main() {
    vec4 world = uModel * vec4(aPosition, 1.0);
    vWorld = world.xyz;
    vNormal = mat3(uModel) * aNormal;
    vColor = aColor;
    vUv = aUv;
    vUvMask = aUvMask;
    vUvFilm = aUvFilm;
    vShadow = (uShadow * world).xyz * 0.5 + 0.5;
    gl_Position = uViewProjection * world;
}
