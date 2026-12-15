#version 150

uniform vec2  Center;
uniform float Inner;
uniform float Outer;
uniform float MidAngle;
uniform float HalfAngle;
uniform vec4  FillColor;
uniform vec4  EdgeColor;
uniform vec4  GlowColor;
uniform float EdgeWidth;
uniform float GlowWidth;
uniform float FadeStart;

in vec2 local;

out vec4 fragColor;

float sanitize(float v) {
    return (v == v) ? clamp(v, 0.0, 1.0) : 0.0;
}

void main() {
    vec2 p = local;
    float r = length(p);
    float aa = max(fwidth(r) * 0.75, 0.5);

    
    
    float innerCover = Inner < 0.5 ? 1.0 : smoothstep(Inner - aa, Inner + aa, r);
    float outerCover = 1.0 - smoothstep(Outer - aa, Outer + aa, r);
    float radial = innerCover * outerCover;

    
    
    float ang = atan(p.y, p.x);
    float d = abs(atan(sin(ang - MidAngle), cos(ang - MidAngle)));
    float half = max(HalfAngle, 0.001);
    float arcAA = aa / max(r, 1.0);
    float angular = 1.0 - smoothstep(half - arcAA, half + arcAA, d);

    float cov = sanitize(radial * angular);

    
    
    float bandGate = smoothstep(Inner - aa, Inner, r) * (1.0 - smoothstep(Outer, Outer + aa, r));
    float angleGate = 1.0 - smoothstep(half, half + arcAA, d);
    float edge = 0.0;
    if (EdgeWidth > 0.01) {
        float halfEdge = EdgeWidth * 0.5;
        float radialLine = min(abs(r - Inner), abs(r - Outer));
        float cutLine = (half - d) * r;
        float edgeArc = (1.0 - smoothstep(halfEdge - aa, halfEdge + aa, radialLine)) * angleGate;
        float edgeCut = (1.0 - smoothstep(halfEdge - aa, halfEdge + aa, abs(cutLine))) * bandGate;
        edge = max(edgeArc, edgeCut);
    }

    
    float outsideR = max(Inner - r, r - Outer);
    float outsideAng = max(0.0, d - half) * r;
    float outside = max(outsideR, outsideAng);
    float glow = 0.0;
    if (GlowColor.a > 0.001 && GlowWidth > 0.01) {
        glow = sanitize(1.0 - smoothstep(0.0, max(GlowWidth, 0.001), max(outside, 0.0)));
        glow *= GlowColor.a * (1.0 - cov);
    }

    
    
    float fade = 1.0;
    if (FadeStart < Outer - 0.001) {
        fade = 1.0 - smoothstep(FadeStart, Outer, r);
    }
    float aFill = cov * FillColor.a * fade;
    float aEdge = edge * EdgeColor.a * fade;
    float aGlow = glow * fade;
    float a = 1.0 - (1.0 - aFill) * (1.0 - aEdge) * (1.0 - aGlow);
    if (a <= 0.0001) {
        discard;
    }
    
    vec3 premultiplied = FillColor.rgb * aFill
            + EdgeColor.rgb * aEdge * (1.0 - aFill)
            + GlowColor.rgb * aGlow * (1.0 - aFill) * (1.0 - aEdge);
    fragColor = vec4(premultiplied / max(a, 0.0001), a);
}
