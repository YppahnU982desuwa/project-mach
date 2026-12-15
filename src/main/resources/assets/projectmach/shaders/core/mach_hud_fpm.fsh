#version 150

uniform vec4 BaseColor;      
uniform vec4 DotColor;       
uniform float Radius;
uniform float Thickness;
uniform float GapCos;       
uniform float WingLength;   
uniform float DotRadius;
uniform float Warp;
uniform float Heat;
uniform float HeatAlpha;
uniform float Offline; 

in vec2 local;

out vec4 fragColor;

void main() {
    float radius = max(Radius, 1.0);
    float halfT = max(Thickness, 0.45) * 0.5;
    vec2 p = local;
    float r = length(p);
    
    
    float aa = max(fwidth(r), 1.0e-4) * 0.55;

    float invR = r > 1.0e-5 ? 1.0 / r : 0.0;
    float dirY = abs(p.y) * invR;

    
    float arcMask = smoothstep(GapCos - 0.05, GapCos + 0.05, dirY);
    float ringBand = 1.0 - smoothstep(halfT - aa, halfT + aa, abs(r - radius));
    float arcs = ringBand * arcMask;

    
    float wingStart = radius - halfT + 0.6;
    float wingEnd = radius + max(WingLength, 0.5);
    float ax = abs(p.x);
    float wing = (1.0 - smoothstep(halfT - aa, halfT + aa, abs(p.y)))
            * smoothstep(wingStart - aa, wingStart + aa, ax)
            * (1.0 - smoothstep(wingEnd - aa, wingEnd + aa, ax));

    
    float dotRadius = max(DotRadius, 0.6);
    float dot0 = 1.0 - smoothstep(dotRadius - aa, dotRadius + aa, r);

    float dotCov = max(wing, dot0);
    float coverage = clamp(max(arcs, dotCov), 0.0, 1.0);
    if (coverage <= 0.002) {
        discard;
    }

    
    
    vec3 colour = (BaseColor.rgb * arcs + DotColor.rgb * dotCov) / max(coverage, 1.0e-4);
    
    float g = dot(colour, vec3(0.299, 0.587, 0.114));
    colour = mix(colour, vec3(g), clamp(Warp, 0.0, 1.0));
    
    colour = mix(colour, vec3(1.0, 0.55, 0.06), clamp(Heat, 0.0, 1.0));
    float strobe = mix(1.0, clamp(HeatAlpha, 0.0, 1.0), clamp(Heat, 0.0, 1.0));
    
    float off = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, off);
    colour = mix(colour, vec3(1.0, 0.03, 0.02), offOn);
    fragColor = vec4(colour, BaseColor.a * coverage * strobe * mix(1.0, off, offOn));
}
