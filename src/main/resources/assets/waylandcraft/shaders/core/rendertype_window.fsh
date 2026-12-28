#version 150

uniform sampler2D Sampler0;

// These are constants set by the shader definition files
uniform float AlphaCutout;
uniform float NoColor;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
	// Rotated Grid Super Sampling Anti-Aliasing
	vec2 dx = dFdx(texCoord0);
	vec2 dy = dFdy(texCoord0);

	vec4 c1 = texture(Sampler0, texCoord0 + dx * -0.125 + dy * -0.375);
	vec4 c2 = texture(Sampler0, texCoord0 + dx *  0.375 + dy * -0.125);
	vec4 c3 = texture(Sampler0, texCoord0 + dx * -0.375 + dy *  0.125);
	vec4 c4 = texture(Sampler0, texCoord0 + dx *  0.125 + dy *  0.375);
	vec4 color = (c1 + c2 + c3 + c4) * 0.25;

	bool cutout = AlphaCutout > 0.5;
	if(color.a < (cutout ? 0.6 : 0.001)) {
		discard;
	}

	if(cutout) color.a = 1.0;
	if(NoColor > 0.5) color.rgb = vec3(0.0);

	fragColor = color;
}
