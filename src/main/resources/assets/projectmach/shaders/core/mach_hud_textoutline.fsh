#version 150
















uniform sampler2D Sampler0;

uniform vec4 Rect0;
uniform vec4 Rect1;
uniform vec4 Rect2;
uniform vec4 Rect3;
uniform vec4 Rect4;
uniform vec4 Rect5;
uniform vec4 Rect6;
uniform vec4 Rect7;

uniform vec4 Cell0;
uniform vec4 Cell1;
uniform vec4 Cell2;
uniform vec4 Cell3;
uniform vec4 Cell4;
uniform vec4 Cell5;
uniform vec4 Cell6;
uniform vec4 Cell7;

uniform vec2 AtlasSize;   
uniform float PxRange;    

uniform vec4 FrameRect;   
uniform float FrameRadius;
uniform float FrameWidth;
uniform float FrameAlpha;

uniform float Range;      
uniform float RingSpacing;
uniform float RingSpeed;
uniform float RingStrength;
uniform float RingWobble;
uniform vec4 Color;

uniform vec4 TintColor;
uniform float TintAmount;
uniform float TintScale;
uniform float TintSpeed;
uniform float Strength;
uniform float Time;

in vec2 local;

out vec4 fragColor;


float glyphDist(vec2 p, vec4 rect, vec4 cell) {
    vec2 size = rect.zw - rect.xy;
    vec2 t = (p - rect.xy) / size;
    vec2 tc = clamp(t, vec2(0.0), vec2(1.0));
    vec2 uv = mix(cell.xy, cell.zw, tc);
    float sd = texture(Sampler0, uv).a;
    float dAtlas = (sd - 0.5) * PxRange;
    vec2 cellTexels = max((cell.zw - cell.xy) * AtlasSize, vec2(1e-3));
    float scale = 0.5 * (size.x / cellTexels.x + size.y / cellTexels.y);
    float d = dAtlas * scale;
    
    vec2 outside = (t - tc) * size;
    float outsidePx = length(outside);
    if (outsidePx > 0.0) {
        d = max(d, 0.0) + outsidePx;
    }
    return d;
}

float sdRoundBox(vec2 p, vec2 center, vec2 halfSize, float radius) {
    vec2 q = abs(p - center) - max(halfSize - vec2(radius), vec2(0.0));
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    float strength = clamp(Strength, 0.0, 1.0);
    if (strength < 0.01) {
        discard;
    }

    float nearest = 1e6;
    nearest = min(nearest, glyphDist(local, Rect0, Cell0));
    nearest = min(nearest, glyphDist(local, Rect1, Cell1));
    nearest = min(nearest, glyphDist(local, Rect2, Cell2));
    nearest = min(nearest, glyphDist(local, Rect3, Cell3));
    nearest = min(nearest, glyphDist(local, Rect4, Cell4));
    nearest = min(nearest, glyphDist(local, Rect5, Cell5));
    nearest = min(nearest, glyphDist(local, Rect6, Cell6));
    nearest = min(nearest, glyphDist(local, Rect7, Cell7));

    
    vec2 frameCenter = (FrameRect.xy + FrameRect.zw) * 0.5;
    vec2 frameHalf = max((FrameRect.zw - FrameRect.xy) * 0.5, vec2(0.5));
    float frameDist = sdRoundBox(local, frameCenter, frameHalf, FrameRadius);
    float frameHalfWidth = max(0.3, FrameWidth * 0.5);
    float frame = 1.0 - smoothstep(frameHalfWidth * 0.5, frameHalfWidth * 1.7, abs(frameDist));
    frame *= FrameAlpha;

    
    float wobble = RingWobble * (0.7 * sin(local.x * 0.075 + Time * 1.5)
                                 + 0.5 * sin(local.x * 0.19 - Time * 2.1 + local.y * 0.05)
                                 + 0.35 * sin(local.y * 0.13 - Time * 1.2));
    float ringDist = max(nearest, 0.0) + wobble;
    float ringPhase = fract(ringDist / max(RingSpacing, 1.0) - Time * RingSpeed);
    float ringBand = smoothstep(0.0, 0.06, ringPhase) * (1.0 - smoothstep(0.06, 0.22, ringPhase));
    float ringFade = smoothstep(1.0, 3.0, ringDist) * (1.0 - smoothstep(Range * 0.70, Range, ringDist));
    float ring = ringBand * ringFade * (1.0 - smoothstep(0.55, 1.0, ringPhase)) * RingStrength;

    
    float bloom = exp(-max(nearest - 1.0, 0.0) / 2.6) * 0.13;

    float alpha = (frame + ring + bloom) * strength * Color.a;
    if (alpha < 0.004) {
        discard;
    }
    
    float flowTint = 0.5 + 0.5 * sin(local.x * TintScale - Time * TintSpeed);
    vec3 tint = mix(vec3(1.0), TintColor.rgb, flowTint * TintAmount);
    float lightPart = ring + bloom;
    float frameShare = frame / max(frame + lightPart, 1e-4);
    vec3 rgb = mix(tint, vec3(1.0), frameShare) * Color.rgb;
    fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
}
