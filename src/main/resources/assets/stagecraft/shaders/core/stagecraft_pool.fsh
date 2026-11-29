#version 150

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // O atlas guarda a máscara do gobo no canal vermelho; o alpha do vértice dá a borda suave.
    float mask = texture(Sampler0, texCoord0).r;
    fragColor = vec4(vertexColor.rgb, vertexColor.a * mask);
}
