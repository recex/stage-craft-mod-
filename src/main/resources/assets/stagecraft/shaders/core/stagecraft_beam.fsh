#version 150

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewNormal;
in vec3 viewPos;

out vec4 fragColor;

void main() {
    // texCoord0.y: 0 na lente -> 1 na ponta. texCoord0.x: falloff (0 = feixe de luz, 1 = laser)
    float along = clamp(texCoord0.y, 0.0, 1.0);
    float falloff = clamp(texCoord0.x, 0.0, 1.0);
    float fade = pow(1.0 - along, mix(1.6, 0.15, falloff)) * smoothstep(0.0, 0.04, along);

    // Aparência volumétrica: a superfície do cone é transparente na silhueta e densa
    // onde o olhar atravessa mais "luz" (normal alinhada com a direção de visão).
    float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float soft = mix(pow(facing, 1.3), 1.0, falloff);

    fragColor = vec4(vertexColor.rgb, vertexColor.a * fade * soft * 1.5);
}
