#version 150

uniform sampler2D Sampler0;
uniform float ForceOpaque;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
	vec4 color = texture(Sampler0, texCoord0);
	color.a = mix(color.a, 1.0, ForceOpaque);
	if(color.a == 0.0) {
		discard;
	}
	fragColor = color;
}
