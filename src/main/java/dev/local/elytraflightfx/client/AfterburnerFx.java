package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.nio.FloatBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;























public final class AfterburnerFx {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final double CIRCLE_RADIUS = 0.14D;

    
    private static final double CIRCLE_DRAW_UP = 1.0D / (0.55D * 20.0D);
    private static final double CIRCLE_DRAW_DOWN = 1.0D / (0.42D * 20.0D);
    private static final double PLUME_RISE = 0.30D;
    private static final double PLUME_FALL = 0.05D;

    private static final String VERTEX_SOURCE = """
            #version 150

            out vec2 vUv;

            void main() {
                vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
                vUv = corner;
                gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);
            }
            """;


    private static final String THRUSTER_VERTEX_SOURCE = """
            #version 150

            in vec3 aPos;
            in vec3 aNormal;
            in vec3 aSmooth;
            in vec2 aUv;
            in float aKind;

            uniform float uScale;
            uniform mat4  uProj;
            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform vec3  uOrigin;
            uniform vec3  uRight;
            uniform vec3  uUp;
            uniform vec3  uAxis;

            out vec3 vNormal;
            out vec3 vSmooth;
            out vec3 vModel;
            out vec2 vUv;
            out float vKind;
            out vec3 vLocal;
            out vec3 vWorld;

            void main() {
                vec3 scaled = aPos * uScale;
                vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;
                vec3 rel = world - uCamPos;
                float depth = dot(rel, uCamForward);
                vNormal = normalize(uRight * aNormal.x + uUp * aNormal.y + uAxis * aNormal.z);
                vSmooth = normalize(uRight * aSmooth.x + uUp * aSmooth.y + uAxis * aSmooth.z);
                vModel = aPos;
                vKind = aKind;
                vUv = aUv;
                vLocal = scaled;
                vWorld = world;
                if (depth <= 0.02) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    return;
                }
                
                
                
                vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);
                gl_Position = uProj * vec4(cam, 1.0);
            }
            """;

    private static final String THRUSTER_FRAGMENT_SOURCE = """
            #version 150

            in vec3 vNormal;
            in vec3 vSmooth;
            in vec3 vModel;
            in vec2 vUv;
            in float vKind;
            in vec3 vLocal;
            in vec3 vWorld;

            uniform sampler2D uTex;       
            uniform int   uUseTex;        
            uniform vec3  uLightDir;      
            uniform vec3  uSkyDir;        
            uniform float uMach;          
            uniform sampler2D uDepthTex;  
            uniform int   uUseDepth;
            uniform vec2  uScreen;
            uniform float uReveal;
            uniform float uTime;
            uniform float uLight;
            uniform vec3  uTint;          
            uniform int   uWire;
            uniform vec3  uCamPos;
            uniform vec3  uOrigin;
            uniform vec3  uAxis;
            uniform mat4  uProj;          
            
            uniform vec3  uBodyA;
            uniform vec3  uBodyB;
            uniform vec3  uLegA;
            uniform vec3  uLegB;

            out vec4 fragColor;

            float hash31(vec3 p) {
                p = fract(p * 0.1031);
                p += dot(p, p.yzx + 33.33);
                return fract((p.x + p.y) * p.z);
            }

            
            
            float segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {
                vec3 d1 = q1 - p1;
                vec3 d2 = q2 - p2;
                vec3 r = p1 - p2;
                float a = dot(d1, d1);
                float e = dot(d2, d2);
                float f = dot(d2, r);
                float s;
                float t;
                if (a <= 1.0e-6 && e <= 1.0e-6) {
                    return length(p1 - p2);
                } else if (a <= 1.0e-6) {
                    s = 0.0;
                    t = clamp(f / e, 0.0, 1.0);
                } else {
                    float c = dot(d1, r);
                    if (e <= 1.0e-6) {
                        t = 0.0;
                        s = clamp(-c / a, 0.0, 1.0);
                    } else {
                        float b = dot(d1, d2);
                        float denom = a * e - b * b;
                        s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;
                        t = (b * s + f) / e;
                        if (t < 0.0) {
                            t = 0.0;
                            s = clamp(-c / a, 0.0, 1.0);
                        } else if (t > 1.0) {
                            t = 1.0;
                            s = clamp((b - c) / a, 0.0, 1.0);
                        }
                    }
                }
                return length((p1 + d1 * s) - (p2 + d2 * t));
            }

            float vnoise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                vec3 u = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i);
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
                           mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
            }

            void main() {
                
                
                
                if (uWire == 0 && dot(normalize(vNormal), normalize(uCamPos - vWorld)) < 0.0) {
                    discard;
                }
                
                
                
                
                
                if (uUseDepth == 1) {
                    float pilot = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;
                    float zPilot = pilot * 2.0 - 1.0;
                    float zFrag = gl_FragCoord.z * 2.0 - 1.0;
                    float dPilot = uProj[3][2] / (zPilot + uProj[2][2]);
                    float dFrag = uProj[3][2] / (zFrag + uProj[2][2]);
                    
                    
                    if (dFrag > dPilot + 0.02) {
                        discard;
                    }
                }
                
                
                
                
                vec4 texel = uUseTex == 1 ? texture(uTex, vUv) : vec4(0.0);
                vec3 base = uUseTex == 1 ? texel.rgb : vec3(0.87, 0.90, 0.93);
                float emissive = vKind > 2.5 ? 1.0 : 0.0;
                if (uUseTex == 0) {
                    if (vKind > 2.5) {
                        base = vec3(0.31, 0.85, 1.0);
                    } else if (vKind > 1.5) {
                        base = vec3(0.37, 0.45, 0.59);
                    } else if (vKind > 0.5) {
                        base = vec3(0.97, 0.98, 1.00);
                    }
                }

                if (uWire == 1) {
                    float front = clamp(-vLocal.z * 0.32 + 0.55, 0.0, 1.0);
                    float lit = smoothstep(front - 0.28, front + 0.06, uReveal * 1.3);
                    float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vLocal.z * 4.0);
                    vec3 wire = mix(vec3(0.35, 0.75, 1.0), vec3(0.85, 1.0, 1.0), emissive);
                    float fade = 1.0 - smoothstep(0.55, 1.0, uReveal);
                    fragColor = vec4(wire * lit * pulse * fade * (1.2 + 1.6 * uReveal), 1.0);
                    return;
                }

                float n = vnoise3(vLocal * 11.0 + 7.3);
                float th = mix(1.15, -0.15, uReveal);
                float a = smoothstep(th, th + 0.22, n);
                if (a <= 0.01) {
                    discard;
                }
                vec3 nn = normalize(vNormal);
                
                
                vec3 lightVector = uLightDir;
                vec3 skyVector = uSkyDir;
                float lightLength = length(lightVector);
                float skyLength = length(skyVector);
                float lam = lightLength > 1.0e-4 ? max(dot(nn, lightVector / lightLength), 0.0) : 0.35;
                float dome = skyLength > 1.0e-4 ? max(dot(nn, skyVector / skyLength), 0.0) : 0.5;
                float rim = pow(1.0 - lam, 2.5);
                
                
                
                
                
                
                float lightLevel = clamp(uLight, 0.0, 1.0);
                float ambient = mix(0.20, 1.0, lightLevel);
                
                
                
                vec3 tint = length(uTint) > 1.0e-4 ? uTint : vec3(1.0);
                vec3 diffuse = base * (0.46 + 0.20 * dome + 0.50 * lam) * ambient * tint;
                
                
                vec3 viewDir = normalize(uCamPos - vWorld);
                vec3 lightDir = lightLength > 1.0e-4 ? lightVector / lightLength : nn;
                vec3 halfDir = normalize(lightDir + viewDir);
                float specular = pow(max(dot(nn, halfDir), 0.0), 26.0) * 0.32 * (0.35 + 0.65 * lam)
                        * (0.35 + 0.65 * lightLevel);
                vec3 col = diffuse
                        + vec3(0.78, 0.86, 1.0) * specular * tint
                        + vec3(0.30, 0.55, 0.75) * rim * 0.20 * ambient * tint;
                vec3 glowCol = uUseTex == 1 ? mix(vec3(0.37, 0.91, 1.0), base, 0.55)
                                            : vec3(0.37, 0.91, 1.0);
                col += glowCol * emissive * (0.9 + 0.35 * sin(uTime * 11.0 + vLocal.z * 7.0));
                float edge = 1.0 - smoothstep(0.0, 0.30, abs(n - th - 0.10));
                col += vec3(0.45, 0.85, 1.0) * edge * (1.0 - uReveal) * 2.2;
                fragColor = vec4(col * a, a);
            }
            """;

    private static final String CIRCLE_FRAGMENT_SOURCE = """
            #version 150

            in vec2 vUv;
            out vec4 fragColor;

            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform float uTanHalfFov;
            uniform float uAspect;
            uniform vec3  uOrigin;
            uniform vec3  uNormal;
            uniform vec3  uRight;
            uniform vec3  uUp;
            uniform float uRadius;
            uniform float uDraw;
            uniform float uSpin;
            uniform float uShake;      
            uniform float uIntensity;
            uniform float uTime;

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float fbm2(vec2 p) {
                float total = 0.0;
                float amp = 0.5;
                for (int i = 0; i < 3; i++) {
                    total += amp * vnoise(p);
                    p = p * 2.03 + vec2(17.0, -9.0);
                    amp *= 0.5;
                }
                return total;
            }

            float segDist(vec2 p, vec2 a, vec2 b) {
                vec2 v = b - a;
                vec2 w = p - a;
                float l = max(dot(v, v), 1.0e-6);
                float t = clamp(dot(w, v) / l, 0.0, 1.0);
                return length(w - v * t);
            }

            float ring(float r, float radius, float width) {
                return smoothstep(width, width * 0.2, abs(r - radius));
            }

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 rd = normalize(uCamForward
                        + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                        + uCamUp * (ndc.y * uTanHalfFov));
                vec3 normal = normalize(uNormal);
                float denom = dot(rd, normal);
                if (abs(denom) < 1.0e-4) {
                    discard;
                }
                float t = dot(uOrigin - uCamPos, normal) / denom;
                if (t <= 0.0) {
                    discard;
                }
                vec3 d = uCamPos + rd * t - uOrigin;
                vec2 q = vec2(dot(d, uRight), dot(d, uUp)) / uRadius;
                
                float shT = uTime * 43.0;
                vec2 wob = vec2(sin(shT) + 0.55 * sin(shT * 2.31 + 1.7),
                                cos(shT * 1.27 + 0.9) + 0.55 * sin(shT * 3.07 + 2.3));
                q += wob * uShake;
                float r = length(q);
                if (r > 1.35) {
                    discard;
                }

                float ang = atan(q.y, q.x) + uSpin;
                float a01 = fract(ang / 6.2831853);
                float head = uDraw * 1.18;
                float sweep = smoothstep(head, head - 0.14, a01);
                float appear = smoothstep(0.0, 0.08, uDraw);

                float light = 0.0;
                light += 1.00 * ring(r, 0.970, 0.010) * sweep;
                light += 0.55 * ring(r, 0.905, 0.005) * sweep;
                light += 0.40 * ring(r, 0.620, 0.004);
                light += 0.42 * ring(r, 0.300, 0.004);

                float band = step(0.90, r) * step(r, 0.97);
                float tick = abs(fract(a01 * 48.0 + 0.5) - 0.5);
                light += band * smoothstep(0.16, 0.03, tick) * 0.85 * sweep;

                float glyph = 0.0;
                for (int i = 0; i < 12; i++) {
                    float base = 6.2831853 * float(i) / 12.0;
                    for (int k = 0; k < 3; k++) {
                        float aa = base + (float(k) - 1.0) * 0.11;
                        vec2 a = 0.72 * vec2(cos(aa), sin(aa));
                        float h = (k == 1) ? 0.05 : 0.035;
                        vec2 b = a + h * vec2(cos(base + 1.5708), sin(base + 1.5708));
                        glyph += smoothstep(0.004, 0.0, segDist(q, a, b));
                    }
                }
                light += glyph * 0.60 * sweep;

                for (int f = 0; f < 2; f++) {
                    float flip = (f == 0) ? 0.0 : 1.0471976;
                    vec2 p0 = 0.52 * vec2(cos(flip), sin(flip));
                    vec2 p1 = 0.52 * vec2(cos(flip + 2.0943951), sin(flip + 2.0943951));
                    vec2 p2 = 0.52 * vec2(cos(flip + 4.1887902), sin(flip + 4.1887902));
                    light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p0, p1)) * sweep;
                    light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p1, p2)) * sweep;
                    light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p2, p0)) * sweep;
                }

                light += 1.20 * smoothstep(0.055, 0.020, r) * appear;
                light += 0.50 * exp(-pow(r / 0.10, 2.0)) * appear;
                light += 0.10 * exp(-pow((r - 0.97) / 0.06, 2.0)) * sweep;

                float nz = fbm2(vec2(ang * 1.3 + uTime * 0.20, r * 3.0 - uTime * 0.35));
                light += 0.12 * smoothstep(0.55, 0.78, nz)
                        * smoothstep(0.20, 0.60, r) * (1.0 - smoothstep(0.75, 0.95, r));

                float alpha = light * uIntensity;
                vec3 colour = mix(vec3(0.55, 0.85, 1.0), vec3(1.0),
                        clamp(light, 0.0, 1.0));
                fragColor = vec4(colour * alpha, 1.0);
            }
            """;

    private static final String PLUME_FRAGMENT_SOURCE = """
            #version 150

            in vec2 vUv;
            out vec4 fragColor;

            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform float uTanHalfFov;
            uniform float uAspect;
            uniform mat4  uProj;      
            uniform sampler2D uDepthTex;
            uniform int   uUseDepth;
            uniform vec2  uScreen;
            uniform float uScreenH;   
            uniform int   uSteps;     
            uniform float uPlumeShake; 
            
            uniform vec3  uBodyA;
            uniform vec3  uBodyB;
            uniform vec3  uLegA;
            uniform vec3  uLegB;
            uniform vec3  uOrigin;
            uniform vec3  uAxis;
            uniform vec3  uRight;
            uniform vec3  uUp;
            uniform float uLength;
            uniform float uRadiusMax;
            uniform float uEmerge;
            uniform float uIntensity;
            uniform float uTime;

            
            uniform vec4 uP0;  
            uniform vec4 uP1;  
            uniform vec4 uP2;  
            uniform vec4 uP3;  
            uniform vec4 uP4;  
            uniform vec4 uP5;  
            uniform vec4 uP6;  
            uniform vec4 uP7;  
            uniform vec4 uP8;  
            uniform vec4 uP9;  
            uniform vec4 uP10; 
            uniform vec4 uP11; 
            uniform vec4 uP12; 
            uniform vec4 uP13; 
            uniform vec4 uP14; 
            uniform vec4 uP15; 
            uniform vec4 uP16; 
            uniform vec4 uP17; 
            uniform vec4 uP18; 
            uniform vec4 uP19; 
            uniform vec4 uP20; 
            uniform vec4 uP21; 
            uniform vec4 uP22; 
            uniform vec4 uP23; 
            uniform vec4 uP24; 
            uniform vec3 uCoreColor;
            uniform vec3 uEdgeColor;
            uniform vec3 uFlowColor;
            uniform vec3 uRingColor;
            uniform vec3 uRingCoreColor;
            uniform vec3 uWakeColor;
            uniform vec3 uAirColor;
            uniform vec3 uMagColor;

            float hash31(vec3 p) {
                p = fract(p * 0.1031);
                p += dot(p, p.yzx + 33.33);
                return fract((p.x + p.y) * p.z);
            }

            float vnoise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                vec3 u = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i);
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
                           mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
            }

            float fbm2(vec3 p) {
                return vnoise3(p) * 0.65 + vnoise3(p * 2.07 + vec3(3.7, 1.1, 8.2)) * 0.35;
            }

            
            
            float segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {
                vec3 d1 = q1 - p1;
                vec3 d2 = q2 - p2;
                vec3 r = p1 - p2;
                float a = dot(d1, d1);
                float e = dot(d2, d2);
                float f = dot(d2, r);
                float s;
                float t;
                if (a <= 1.0e-6 && e <= 1.0e-6) {
                    return length(p1 - p2);
                } else if (a <= 1.0e-6) {
                    s = 0.0;
                    t = clamp(f / e, 0.0, 1.0);
                } else {
                    float c = dot(d1, r);
                    if (e <= 1.0e-6) {
                        t = 0.0;
                        s = clamp(-c / a, 0.0, 1.0);
                    } else {
                        float b = dot(d1, d2);
                        float denom = a * e - b * b;
                        s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;
                        t = (b * s + f) / e;
                        if (t < 0.0) {
                            t = 0.0;
                            s = clamp(-c / a, 0.0, 1.0);
                        } else if (t > 1.0) {
                            t = 1.0;
                            s = clamp((b - c) / a, 0.0, 1.0);
                        }
                    }
                }
                return length((p1 + d1 * s) - (p2 + d2 * t));
            }

            
            
            
            
            float ringCoverage(float si, float R, float halfR, float halfA,
                               vec3 camPos, vec3 rd, vec3 origin, vec3 axis,
                               float md, float nd, float t0, float t1, out float grazing, out float hitAng) {
                float best = 1.0e9;
                vec3 bestPerp = vec3(1.0, 0.0, 0.0);
                
                if (abs(nd) > 1.0e-4) {
                    vec3 q = camPos + rd * clamp((si - md) / nd, t0, t1) - origin;
                    float sq = dot(q, axis);
                    vec3 perp = q - axis * sq;
                    float dR = (length(perp) - R) / halfR;
                    float dA = (sq - si) / halfA;
                    best = dR * dR + dA * dA;
                    bestPerp = perp;
                }
                
                {
                    vec3 q0 = camPos - origin;
                    vec3 q0p = q0 - axis * dot(q0, axis);
                    vec3 rdp = rd - axis * dot(rd, axis);
                    vec3 q = camPos + rd * clamp(-dot(q0p, rdp) / max(dot(rdp, rdp), 1.0e-6), t0, t1) - origin;
                    float sq = dot(q, axis);
                    vec3 perp = q - axis * sq;
                    float dR = (length(perp) - R) / halfR;
                    float dA = (sq - si) / halfA;
                    float d2 = dR * dR + dA * dA;
                    if (d2 < best) {
                        best = d2;
                        bestPerp = perp;
                    }
                }
                
                
                
                
                vec3 perpN = length(bestPerp) > 1.0e-5 ? normalize(bestPerp) : vec3(1.0, 0.0, 0.0);
                vec3 tangent = normalize(cross(axis, perpN));
                float tr = dot(tangent, rd);
                grazing = sqrt(max(0.0, 1.0 - tr * tr));
                hitAng = atan(dot(perpN, uUp), dot(perpN, uRight));
                return best;
            }

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 rd = normalize(uCamForward
                        + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                        + uCamUp * (ndc.y * uTanHalfFov));

                vec3 origin = uOrigin;
                
                origin += vec3(sin(uTime * 131.0) + 0.5 * sin(uTime * 257.0 + 1.3),
                               cos(uTime * 149.0 + 0.7) + 0.5 * sin(uTime * 271.0 + 2.1),
                               sin(uTime * 167.0 + 1.9) + 0.5 * cos(uTime * 233.0 + 0.4))
                        * uPlumeShake;
                vec3 axis = normalize(uAxis);
                vec3 m = uCamPos - origin;
                float nd = dot(rd, axis);
                float md = dot(m, axis);
                float a = max(1.0 - nd * nd, 1.0e-5);
                float b = 2.0 * (dot(m, rd) - md * nd);
                float c = dot(m, m) - md * md - uRadiusMax * uRadiusMax;
                float disc = b * b - 4.0 * a * c;
                if (disc < 0.0) {
                    discard;
                }
                float sq = sqrt(disc);
                float t0 = (-b - sq) / (2.0 * a);
                float t1 = (-b + sq) / (2.0 * a);
                if (abs(nd) > 1.0e-4) {
                    float ta = -md / nd;
                    float tb = (uLength - md) / nd;
                    t0 = max(t0, min(ta, tb));
                    t1 = min(t1, max(ta, tb));
                }
                t0 = max(t0, 0.02);
                if (t1 <= t0) {
                    discard;
                }

                
                
                
                
                float tLimit = 1.0e9;
                if (uUseDepth == 1) {
                    float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;
                    float zNdc = scene * 2.0 - 1.0;
                    float denom = zNdc + uProj[2][2];
                    if (abs(denom) > 1.0e-5) {
                        float d = uProj[3][2] / denom;    
                        float cosA = max(dot(rd, normalize(uCamForward)), 0.05);
                        tLimit = d / cosA;
                        if (t0 > tLimit) {
                            discard;
                        }
                    }
                }

                float mouth = max(0.02, uP0.x);
                float tipR = max(0.01, uP0.y);
                float expo = max(0.05, uP0.z);
                float tubeOpacity = uP1.x;
                float tubeFade = max(0.01, uP1.y);
                float coreBright = uP1.z;
                float coreClear = clamp(uP1.w, 0.0, 1.0);
                float hollowStart = uP2.x;
                float hollowSpan = max(0.03, uP2.y);
                float edgeBright = uP2.z;
                float edgeDecay = max(0.01, uP2.w);
                float outBright = uP3.x;
                float outWidth = max(0.02, uP3.y);
                float outFalloff = max(0.05, uP3.z);
                float inBright = uP3.w;
                float inWidth = max(0.02, uP4.x);
                float inFalloff = max(0.05, uP4.y);
                float edgeTail = clamp(uP4.z, 0.0, 1.0);
                float tubeGlow = uP4.w;
                float flowBright = uP5.x;
                float flowSpeed = uP5.y;
                float flowSpread = clamp(uP5.z, 0.0, 1.0);
                float flowDecay = max(0.0, uP5.w);
                float streakContrast = uP6.x;
                float streakLen = max(0.05, uP6.y);
                float streakWidth = max(0.05, uP6.z);
                float flowTail = clamp(uP6.w, 0.0, 1.0);
                float edgeNoise = max(0.0, uP7.x);
                float edgeNoiseFreq = max(0.0, uP7.y);
                float globalOpacity = max(0.0, uP7.z);
                float cellCount = uP8.x;
                float cellStart = uP8.y;
                float cellSpacing = max(0.01, uP8.z);
                float cellDia = uP8.w;
                float ringBright = uP9.x;
                float ringWidth = max(0.004, uP9.y);
                float ringDecay = uP9.z;
                float ringTail = clamp(uP9.w, 0.0, 1.0);
                float ringNoise = uP10.x;
                float ringNoiseFreq = uP10.y;
                float wakeBright = uP10.z;
                float wakeDecay = uP10.w;
                float wakeLen = uP11.x;
                float wakeWidth = max(0.02, uP11.y);
                float wakeDia = uP11.z;
                float wakeTail = clamp(uP11.w, 0.0, 1.0);
                float wakeNoise = uP12.x;
                float wakeNoiseFreq = uP12.y;
                float nozzleDisc = uP12.z;
                float nozzleSize = uP12.w;
                float shellW = max(0.02, uP14.x);
                float ringAxScale = max(0.2, uP14.y);
                float ringRadScale = max(0.02, uP14.z);
                float wakeAxScale = max(0.1, uP14.w);
                float exposure = max(0.01, uP15.x);
                float masterOn = uP15.y;
                float bodyOn = uP15.z;
                float edgeOn = uP15.w;
                float flowOn = uP16.x;
                float ringOn = uP16.y;
                float wakeOn = uP16.z;
                float nozzleOn = uP16.w;
                float magentaAmt = uP13.x;
                float magentaRadius = uP13.y;
                float flowDia = max(0.05, uP13.z);
                                float haloWidth = max(0.02, uP17.x);
                float magentaWidth = max(0.01, uP17.y);
                float ringCoreW = clamp(uP17.z, 0.1, 2.0);
                float coreRadius = max(0.05, uP17.w);
                float discSoft = max(0.2, uP18.x);
                float ringShake = max(0.0, uP18.y);      
                float ringShakeFreq = max(0.0, uP18.z);  
                float ringFlicker = clamp(uP18.w, 0.0, 1.0);
                float emergeSpeed = max(0.0, uP19.x);   
                float edgeSpeed = max(0.0, uP19.y);     
                float rimRadius = clamp(uP20.x, 0.05, 3.0);
                float rimThick = max(0.01, uP20.y);
                float rimNoiseFreq = max(0.0, uP20.z);
                float rimSpeed = uP20.w;
                float rimNoise = clamp(uP19.z, 0.0, 4.0);
                float emergeCarve = clamp(uP21.x, 0.0, 1.0);
                float midClear = clamp(uP21.y, 0.0, 1.0);
                float airBright = max(0.0, uP22.x);
                float airDia = max(0.005, uP22.y);
                float airThick = max(0.002, uP22.z);
                float airLen = max(0.015, uP22.w);
                float airNoise = max(0.0, uP23.x);
                float airNoiseFreq = max(0.0, uP23.y);
                float airSpeed = uP23.z;
                float airDecay = max(0.0, uP23.w);
                float airTail = clamp(uP24.x, 0.0, 1.0);
                float airOn = uP24.y;
                float airOffset = uP24.z;
                float airFadeIn = clamp(uP24.w, 0.0, 1.0);
                float flowOffset = uP0.w;
                float wakeOffset = uP7.w;
                float ringOffset = uP13.w;

                
                
                
                
                float rnLimit = 1.0 + max(outWidth, 0.05);
                rnLimit = max(rnLimit, cellDia + 3.0 * ringRadScale);
                rnLimit = max(rnLimit, wakeDia * (1.0 + 3.0 * wakeWidth));
                rnLimit = max(rnLimit, flowDia);
                rnLimit = max(rnLimit, 1.0 + 2.2 * haloWidth);
                
                rnLimit = max(rnLimit, max(0.30 * nozzleSize,
                        (magentaRadius + 2.5 * magentaWidth) * nozzleSize / 6.0));

                int STEPS = clamp(uSteps, 8, 160);
                float dt = (t1 - t0) / float(STEPS);
                float jitter = fract(sin(dot(vUv, vec2(12.9898, 78.233)) + uTime) * 43758.5453);
                vec3 acc = vec3(0.0);
                float seconds = uTime;

                
                
                
                vec3 torsoTop = uBodyB;
                vec3 torsoBottom = uBodyA;
                vec3 legsTop = uLegB;
                vec3 legsBottom = uLegA;

                for (int i = 0; i < STEPS; i++) {
                    float tRay = t0 + (float(i) + jitter) * dt;
                    vec3 p = uCamPos + rd * tRay;
                    if (tRay > tLimit) {
                        break;      
                    }
                    vec3 rel = p - origin;
                    float s = dot(rel, axis);
                    if (s < 0.0 || s > uLength) {
                        continue;
                    }
                    float tt = s / uLength;
                    vec3 perp = rel - axis * s;
                    float radial = length(perp);
                    float ang = atan(dot(perp, uUp), dot(perp, uRight));

                    float baseR = mix(mouth, tipR, pow(tt, expo));
                    float rt = max(0.02, baseR);
                    float rn = radial / rt;
                    if (rn > rnLimit) {
                        continue;
                    }

                    float tailE = edgeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - edgeTail, 1.0, tt);
                    float tailF = flowTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - flowTail, 1.0, tt);
                    float tailR = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, tt);
                    float tailW = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, tt);
                    float fade = max(0.0, 1.0 - tt);

                    
                    
                    
                    
                    
                    
                    vec3 perpDir = perp / max(radial, 1.0e-4);
                    float rimSlope = abs(dot(rd - axis * nd, perpDir));
                    float rimSig = max(0.02, rimThick) + dt * rimSlope / max(baseR, 0.02);
                    float rimD = (rn - rimRadius) / rimSig;
                    float shell = exp(-rimD * rimD);
                    
                    shell += (1.0 - midClear) * (1.0 - smoothstep(0.0, max(rimRadius, 0.05), rn)) * 0.85;
                    
                    float rimN = fbm2(vec3((tt - seconds * rimSpeed / uLength) * rimNoiseFreq, ang * 1.1, 5.3));
                    shell *= max(0.0, 1.0 + rimNoise * (rimN * 2.0 - 1.0));
                    float rimFade = pow(fade, edgeDecay) * tailE;
                    vec3 emission = uEdgeColor * shell * rimFade * edgeBright * 0.5 * edgeOn;

                    
                    float solid = 1.0 - coreClear * smoothstep(hollowStart, hollowStart + hollowSpan, tt);
                    float body = tubeOpacity * pow(fade, tubeFade) * solid * coreBright * 0.05
                            * (1.0 - smoothstep(coreRadius * 0.8, coreRadius, rn));
                    emission += uCoreColor * body * bodyOn * (0.55 + 0.45 * smoothstep(0.2, 1.0, rn));

                    
                    
                    float sp = flowDia;
                    float lane = 1.0 - smoothstep(sp * clamp(flowSpread, 0.05, 0.95), sp, rn);
                    
                    
                    float stW = clamp(streakWidth, 0.1, 8.0);
                    float flowN = fbm2(vec3((tt + flowOffset / uLength) * streakLen * 9.0
                                    - seconds * flowSpeed * (streakLen * 9.0 / uLength),
                            rn * (2.2 / stW), ang * (1.6 / stW) + seconds * 0.25));
                    float streak = smoothstep(0.78 - streakContrast * 0.20, 1.0, flowN * 0.6 + 0.4 * (1.0 - rn / max(sp, 0.1)));
                    emission += uFlowColor * streak * lane * flowBright * pow(fade, flowDecay) * tailF * 0.55 * flowOn;

                    
                    
                    if (airOn > 0.5 && cellCount > 0.5 && airBright > 0.001) {
                        float cellPosA = (tt - cellStart) / cellSpacing;
                        int nearestA = int(floor(cellPosA + 0.5));
                        for (int kA = -1; kA <= 1; kA++) {
                            int ciA = nearestA + kA;
                            if (ciA < 0 || float(ciA) > cellCount - 0.5) {
                                continue;
                            }
                            float tiA = cellStart + float(ciA) * cellSpacing;
                            if (tiA <= 0.0 || tiA >= 0.98) {
                                continue;
                            }
                            float dsA = s - (tiA * uLength + airOffset);
                            if (dsA < 0.0 || dsA > airLen) {
                                continue;
                            }
                            float rAir = max(0.004, airDia * mix(mouth, tipR, pow(tiA, expo)));
                            
                            float sigA = max(0.002, min(airThick, 0.85) * rAir) + dt * 0.30;
                            float dA = (radial - rAir) / sigA;
                            
                            float holeMask = smoothstep(0.0, 0.55 * rAir, radial);
                            float axT = dsA / max(0.012, airLen);
                            
                            float fadeIn = airFadeIn <= 0.001 ? 1.0 : smoothstep(0.0, airFadeIn, axT);
                            float prof = exp(-dA * dA) * holeMask * fadeIn
                                    * exp(-pow(dsA / max(0.012, airLen * 0.45), 2.0));
                            if (prof > 0.002) {
                                float aN = fbm2(vec3((s - seconds * airSpeed) * airNoiseFreq,
                                        ang * 1.2, float(ciA) * 3.1 + 7.0));
                                float dens = max(0.0, 1.0 + airNoise * (aN * 2.0 - 1.0));
                                float tailA = airTail <= 0.001 ? 1.0
                                        : 1.0 - smoothstep(1.0 - airTail, 1.0, tiA);
                                float decayA = pow(max(0.0, 1.0 - tiA), airDecay);
                                emission += uAirColor * (prof * dens * tailA * decayA) * airBright * 0.25;
                            }
                        }
                    }

                    
                    float discOn = 1.0 - smoothstep(0.008, 0.048, tt);
                    float rootR = max(0.02, mouth * (nozzleSize / 6.0));
                    float rootN = radial / rootR;
                    emission += vec3(1.0) * nozzleDisc * discOn * exp(-rootN * rootN * discSoft) * 0.85 * nozzleOn;
                    emission += uMagColor * magentaAmt * discOn
                            * exp(-pow((rootN - magentaRadius) / magentaWidth, 2.0)) * 0.9 * nozzleOn;

                    float emergeN = smoothstep(0.78 - 0.60 * uEmerge, 1.16 - 0.60 * uEmerge,
                            fbm2(vec3(s * 1.7 - seconds * emergeSpeed, rn * 1.6, ang)));
                    
                    float emerge = mix(1.0, emergeN, emergeCarve);
                    acc += emission * (globalOpacity * uIntensity * emerge * dt);
                }


                
                
                
                float pxBase = 2.0 * uTanHalfFov / max(uScreenH, 1.0);
                vec3 ringCol = vec3(0.0);
                vec3 wakeCol = vec3(0.0);
                if (cellCount > 0.5 && cellDia > 0.01) {
                    float sA = md + nd * t0;
                    float sB = md + nd * t1;
                    int iLo = int(floor((min(sA, sB) / uLength - cellStart) / cellSpacing)) - 1;
                    int iHi = int(ceil((max(sA, sB) / uLength - cellStart) / cellSpacing)) + 1;
                    iLo = max(iLo, 0);
                    iHi = min(iHi, int(cellCount - 0.5));
                    iLo = max(iLo, iHi - 63);
                    for (int ci = iLo; ci <= iHi; ci++) {
                        float ti = cellStart + float(ci) * cellSpacing;
                        if (ti <= 0.0 || ti >= 0.98) {
                            continue;
                        }
                        float rti = max(0.02, mix(mouth, tipR, pow(ti, expo)));
                        float px = pxBase * max(t0, 0.1);
                        
                        
                        float shDx = 0.0;
                        float shDr = 0.0;
                        float shBr = 1.0;
                        if (ringShake > 0.0001 || ringFlicker > 0.0001) {
                            float ph = float(ci) * 2.31;
                            float tp = seconds * ringShakeFreq;
                            shDx = (vnoise3(vec3(ph, tp, 1.7)) - 0.5) * 2.0 * ringShake;
                            shDr = (vnoise3(vec3(ph + 5.1, tp, 9.3)) - 0.5) * 2.0 * ringShake;
                            shBr = 1.0 + (vnoise3(vec3(ph + 9.7, tp, 3.1)) - 0.5) * 2.0 * ringFlicker;
                        }
                        if (ringOn > 0.5) {
                            float si = ti * uLength + ringOffset + shDx;
                            if (si < 0.0 || si > uLength) {
                                si = -1000.0;   
                            }
                            float tailRi = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, ti);
                            float rc = pow(max(0.0, 1.0 - ti), ringDecay) * tailRi;
                            if (rc > 0.0019) {
                                float halfR = max(0.004, ringRadScale * rti) + px;
                                float halfA = max(0.004, ringWidth * ringAxScale) + px;
                                float grz = 1.0;
                                float ang0 = 0.0;
                                float d2 = ringCoverage(si, max(0.02, cellDia * rti + shDr), halfR, halfA,
                                        uCamPos, rd, origin, axis, md, nd, t0, t1, grz, ang0);
                                d2 /= max(grz * grz, 0.0225);   
                                if (d2 < 9.0) {
                                    float jag = 1.0 + ringNoise * (fbm2(vec3(ti * ringNoiseFreq * 3.0 - seconds * 1.1,
                                            float(ci) * 3.7, 7.0)) - 0.5) * 2.0;
                                    ringCol += (uRingColor * exp(-d2)
                                            + uRingCoreColor * exp(-d2 / (ringCoreW * ringCoreW)) * 0.5)
                                            * ringBright * rc * jag * shBr;
                                }
                            }
                        }
                        if (wakeOn > 0.5) {
                            float tailWi = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, ti);
                            float wc = pow(max(0.0, 1.0 - ti), wakeDecay) * tailWi;
                            if (wc > 0.003) {
                                float wr = rti * wakeDia;
                                float halfR = max(0.02, wakeWidth * wr) + px;
                                float halfA = max(0.02, wakeLen * uLength * 0.16 * wakeAxScale) + px;
                                float jagW = 1.0 + wakeNoise * (fbm2(vec3(ti * wakeNoiseFreq * 3.0 - seconds * 1.3,
                                        float(ci) * 1.9, 2.2)) - 0.5) * 2.0;
                                for (int j = 1; j <= 3; j++) {
                                    float f = float(j) / 3.0;
                                    float si = ti * uLength + wakeOffset + shDx + wakeLen * uLength * 0.40 * f;
                                    if (si < 0.0 || si > uLength) {
                                        si = -1000.0;
                                    }
                                    float grzW = 1.0;
                                    float angW = 0.0;
                                    float d2 = ringCoverage(si, wr, halfR, halfA,
                                            uCamPos, rd, origin, axis, md, nd, t0, t1, grzW, angW);
                                    d2 /= max(grzW * grzW, 0.04);
                                    wakeCol += uWakeColor * exp(-d2) * (d2 < 16.0 ? 1.0 : 0.0)
                                            * wakeBright * wc * jagW * (1.0 - f * 0.55) * shBr;
                                }
                            }
                        }
                    }
                }
                acc += (ringCol * 0.20 + wakeCol * 0.10) * globalOpacity * uIntensity;

                fragColor = vec4(acc * exposure * masterOn, 1.0);
            }
            """;

    private static final String SHELL_DEPTH_VERTEX_SOURCE = """
            #version 150

            in vec3 aPos;

            uniform float uScale;
            uniform mat4  uProj;
            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform vec3  uOrigin;
            uniform vec3  uRight;
            uniform vec3  uUp;
            uniform vec3  uAxis;

            void main() {
                vec3 scaled = aPos * uScale;
                vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;
                vec3 rel = world - uCamPos;
                float depth = dot(rel, uCamForward);
                if (depth <= 0.02) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    return;
                }
                vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);
                gl_Position = uProj * vec4(cam, 1.0);
            }
            """;

    private static final String SHELL_DEPTH_FRAGMENT_SOURCE = """
            #version 150

            void main() {
            }
            """;

    private static int gearDepthProgram = -1;
    private static int gearScale = -1;
    private static int gearProj = -1;
    private static int gearCamPos = -1;
    private static int gearCamRight = -1;
    private static int gearCamUp = -1;
    private static int gearCamForward = -1;
    private static int gearOrigin = -1;
    private static int gearRight = -1;
    private static int gearUp = -1;
    private static int gearAxis = -1;
    private static final FloatBuffer gearProjBuffer = BufferUtils.createFloatBuffer(16);
    
    private static int passPlumeDepth = -1;


    private static int circleProgram = -1;
    private static int plumeProgram = -1;
    private static int vao = -1;

    
    private static final boolean SHOW_MAGIC_CIRCLE = false;

    
    
    private static final double THRUSTER_MACH_ON = 0.75D;
    
    private static final double THRUSTER_BUILD_SECONDS = 0.50D;
    private static final double THRUSTER_BOOST_SECONDS = 0.18D;
    
    private static final double THRUSTER_FOLD_SECONDS = 0.45D;
    private static final double THRUSTER_RISE = 1.0D / (THRUSTER_BUILD_SECONDS * 20.0D);
    private static final double THRUSTER_RISE_BOOST = 1.0D / (THRUSTER_BOOST_SECONDS * 20.0D);
    private static final double THRUSTER_FALL = 1.0D / (THRUSTER_FOLD_SECONDS * 20.0D);
    
    private static final double THRUSTER_FLAME_RISE = 0.075D;
    
    private static final float MODEL_ANCHOR_LIMIT = (float) Math.toRadians(25.0D);
    private static long lastAnchorProbeNanos;
    
    private static long lastLightProbeNanos;
    
    private static long lastMotionProbeNanos;
    
    private static long lastDrawnFrameStamp = Long.MIN_VALUE;
    private static int drawCallsThisFrame;
    private static int duplicateDrawsThisFrame;
    private static int otherPassesThisFrame;
    private static long lastDrawProbeNanos;
    
    private static final float NOZZLE_RADIUS = 4.5F / 16.0F;
    
    private static double thrusterScale = 0.85D;
    private static boolean thrusterBuildSounded;
    private static boolean thrusterStowSounded;
    
    private static boolean boostSequence;
    private static boolean boostFired;
    private static int boostSequenceTicks;
    
    private static int boostBurstDelayTicks;
    
    private static final int BOOST_BURST_DELAY_TICKS = 3;
    private static int boostFlameTicks;
    

    private static double reveal;
    
    private static final float[] THRUSTER_BOXES = {
            -3.500F, 2.000F, -5.800F, 3.500F, 3.000F, -4.400F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, -3.500F, -3.000F, -5.800F, 3.500F, -2.000F, -4.400F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, -3.500F, -2.000F, -5.800F, -2.500F, 2.000F, -4.400F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, 2.500F, -2.000F, -5.800F, 3.500F, 2.000F, -4.400F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F,
            -4.100F, 2.500F, -4.400F, 4.100F, 3.500F, -0.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, -4.100F, -3.500F, -4.400F, 4.100F, -2.500F, -0.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, -4.100F, -2.500F, -4.400F, -3.100F, 2.500F, -0.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, 3.100F, -2.500F, -4.400F, 4.100F, 2.500F, -0.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F,
            -4.700F, 3.000F, -0.600F, 4.700F, 4.000F, 3.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, -4.700F, -4.000F, -0.600F, 4.700F, -3.000F, 3.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, -4.700F, -3.000F, -0.600F, -3.700F, 3.000F, 3.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F, 3.700F, -3.000F, -0.600F, 4.700F, 3.000F, 3.600F, 0.000F, 0.000F, 0.000F, 0.000F, 0.000F,
            -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 0.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 45.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 90.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 135.000F, 0.000F, 0.000F, 3.700F, 2.000F,
            -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 180.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 225.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 270.000F, 0.000F, 0.000F, 3.700F, 2.000F, -1.116F, 1.900F, 3.000F, 1.116F, 3.500F, 4.400F, 315.000F, 0.000F, 0.000F, 3.700F, 2.000F,
            -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 0.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 45.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 90.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 135.000F, 0.000F, 0.000F, 4.000F, 0.000F,
            -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 180.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 225.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 270.000F, 0.000F, 0.000F, 4.000F, 0.000F, -1.715F, 3.400F, 3.600F, 1.715F, 4.900F, 4.400F, 315.000F, 0.000F, 0.000F, 4.000F, 0.000F,
            -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 0.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 45.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 90.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 135.000F, 0.000F, 0.000F, 4.850F, 0.000F,
            -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 180.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 225.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 270.000F, 0.000F, 0.000F, 4.850F, 0.000F, -1.695F, 3.600F, 4.400F, 1.695F, 4.600F, 5.300F, 315.000F, 0.000F, 0.000F, 4.850F, 0.000F,
            -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 0.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 45.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 90.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 135.000F, 0.000F, 0.000F, 5.700F, 3.000F,
            -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 180.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 225.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 270.000F, 0.000F, 0.000F, 5.700F, 3.000F, -2.025F, 4.500F, 5.300F, 2.025F, 5.300F, 6.100F, 315.000F, 0.000F, 0.000F, 5.700F, 3.000F,
            -3.600F, 4.000F, -0.200F, -2.400F, 4.800F, 2.800F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, 2.400F, 4.000F, -0.200F, 3.600F, 4.800F, 2.800F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, -1.200F, 3.500F, -3.400F, 1.200F, 4.000F, 2.200F, 0.000F, 0.000F, 0.000F, 0.000F, 1.000F, -2.000F, 3.500F, -4.200F, 2.000F, 3.900F, -3.200F, 0.000F, 0.000F, 0.000F, 0.000F, 2.000F,
            -4.850F, -1.600F, 0.200F, -4.700F, 1.600F, 3.000F, 0.000F, 0.000F, 0.000F, 0.000F, 3.000F, 4.700F, -1.600F, 0.200F, 4.850F, 1.600F, 3.000F, 0.000F, 0.000F, 0.000F, 0.000F, 3.000F, -4.600F, -4.600F, -0.400F, -3.800F, -4.000F, 3.400F, 0.000F, 0.000F, 0.000F, 0.000F, 2.000F, 3.800F, -4.600F, -0.400F, 4.600F, -4.000F, 3.400F, 0.000F, 0.000F, 0.000F, 0.000F, 2.000F,
    };
    private static int thrusterProgram = -1;
    private static int thrusterVaoSolid = -1;
    private static int thrusterVboSolid = -1;
    private static int thrusterVaoWire = -1;
    private static int thrusterVboWire = -1;
    private static int thrusterSolidVerts;
    private static int thrusterWireVerts;
    
    private static float[] thrusterSolidCpu;
    private static int thrusterTriangles;
    private static long[] thrusterSortKeys = new long[0];
    private static FloatBuffer thrusterSortBuffer = BufferUtils.createFloatBuffer(0);
    private static int thrCamPos = -1;
    private static int thrCamRight = -1;
    private static int thrCamUp = -1;
    private static int thrCamFwd = -1;
    private static int thrTan = -1;
    private static int thrAspect = -1;
    private static int thrProj = -1;
    private static final FloatBuffer thrProjBuffer = BufferUtils.createFloatBuffer(16);
    private static int thrOrigin = -1;
    private static int thrRight = -1;
    private static int thrUp = -1;
    private static int thrAxis = -1;
    private static int thrReveal = -1;
    private static int thrTime = -1;
    private static int thrWire = -1;
    private static int thrScale = -1;
    private static int thrBodyA = -1;
    private static int thrBodyB = -1;
    private static int thrLegA = -1;
    private static int thrLegB = -1;
    private static int thrLight = -1;
    private static int thrTint = -1;
    private static int thrTex = -1;
    private static int thrUseTex = -1;
    private static int thrDepthTex = -1;
    private static int thrUseDepth = -1;
    private static int thrScreen = -1;
    private static int thrMach = -1;
    private static double passMach;
    private static int thrLightDir = -1;
    private static int thrSkyDir = -1;
    private static int plumeProjL = -1;
    private static int plumeDepthTexL = -1;
    private static int plumeUseDepthL = -1;
    private static int plumeScreenL = -1;
    private static final FloatBuffer plumeProjBuffer = BufferUtils.createFloatBuffer(16);
    
    private static final net.minecraft.resources.ResourceLocation JETPACK_TEXTURE =
            new net.minecraft.resources.ResourceLocation(
                    dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/jetpack.png");
    private static int jetpackTextureId = -1;
    
    private static boolean thrusterMeshTextured;
    
    private static int passSceneDepth = -1;
    
    private static int bodyDepthFbo = -1;
    private static int bodyDepthTex = -1;
    private static int bodyDepthWidth;
    private static int bodyDepthHeight;
    private static int bodyDepthScreenW = 1;
    private static int bodyDepthScreenH = 1;
    private static long bodyDepthLogMs;
    private static boolean pilotDepthReady;
    
    private static long pilotDepthStampMs;
    private static String bodyDepthError = "";
    
    private static double pilotDepthBestDistance = Double.NaN;
    private static long pilotDepthProbeMs;
    private static long pilotCaptureCalls;
    private static String pilotSkipReason = "none";

    
    private static Vec3 passLightDir = new Vec3(0.35D, 0.80D, 0.50D);
    
    private static Vec3 passSkyDir = new Vec3(0.0D, 1.0D, 0.0D);
    private static long lastDepthProbeNanos;
    
    private static long lastPackProbeNanos;
    private static boolean failed;

    private static int circleCamPos = -1;
    private static int circleCamRight = -1;
    private static int circleCamUp = -1;
    private static int circleCamFwd = -1;
    private static int circleTan = -1;
    private static int circleAspect = -1;
    private static int circleOrigin = -1;
    private static int circleNormal = -1;
    private static int circleRight = -1;
    private static int circleUp = -1;
    private static int circleRadius = -1;
    private static int circleDraw = -1;
    private static int circleSpin = -1;
    private static int circleShake = -1;
    private static int circleIntensity = -1;
    private static int circleTime = -1;

    private static int plumeCamPos = -1;
    private static int plumeCamRight = -1;
    private static int plumeCamUp = -1;
    private static int plumeCamFwd = -1;
    private static int plumeTan = -1;
    private static int plumeAspect = -1;
    private static int plumeScreenH = -1;
    private static int plumeSteps = -1;
    private static int plumeShakeLoc = -1;
    private static int plumeBodyA = -1;
    private static int plumeBodyB = -1;
    private static int plumeLegA = -1;
    private static int plumeLegB = -1;
    private static int plumeOrigin = -1;
    private static int plumeAxis = -1;
    private static int plumeRight = -1;
    private static int plumeUp = -1;
    private static int plumeLength = -1;
    private static int plumeRadiusMouth = -1;
    private static int plumeRadiusTip = -1;
    private static int plumeRadiusMax = -1;
    private static int plumeEmerge = -1;
    private static int plumeIntensity = -1;
    private static int plumeTime = -1;
    private static final int[] plumePacked = new int[25];
    private static final int[] plumeColorLoc = new int[8];

    
    private static double draw;
    
    private static double plume;
    private static boolean logged;

    public AfterburnerFx() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }

        int stage = DabrBoost.getStage();
        boolean powered = stage >= DabrBoost.STAGE1 || EffectEditMode.isActive();
        boolean countingDown = stage == DabrBoost.STAGE3
                && Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN;

        if (powered && SHOW_MAGIC_CIRCLE) {
            draw = Math.min(1.0D, draw + CIRCLE_DRAW_UP);
        } else {
            draw = Math.max(0.0D, draw - CIRCLE_DRAW_DOWN);
        }

        double target = 0.0D;
        boolean speedLocked = SpeedLock.isLocked();
        if (powered && !countingDown
                && (player.isFallFlying() || RealisticFlight.isRealisticFlying(player))) {
            target = Throttle.value();
            if (speedLocked) {
                
                
                target = 1.0D;
            }
            if (DabrBoost.isOverdriveBurning()) {
                target = Math.max(target, 0.92D);
            }
        }
        
        
        boolean editing = EffectEditMode.isActive()
                && (EffectEditMode.isEditing("afterburner") || EffectEditMode.isEditing("thruster"));
        
        boolean placing = false;
        if (editing) {
            reveal = 1.0D;
            plume = Math.max(plume, 0.90D);
            if (SHOW_MAGIC_CIRCLE) {
                draw = 1.0D;
            }
        }

        
        
        
        
        thrusterScale = EffectOffsets.scale("thruster");
        boolean flyingNow = player.isFallFlying() || RealisticFlight.isRealisticFlying(player)
                || EffectEditMode.isActive();
        double mach = player.getDeltaMovement().length() / DabrBoost.mach1Speed();
        passMach = mach;
        boolean burningOverdrive = DabrBoost.isOverdriveBurning();
        boolean leverOpen = Throttle.value() > 0.05D;
        
        
        boolean thrustOn = leverOpen || speedLocked;
        boolean boostBuilding = boostSequence && !boostFired;
        boolean jetpackOn = jetpackVisualsEnabled();
        boolean canCarryThruster = powered && flyingNow && jetpackOn;
        boolean wantThruster = canCarryThruster
                && (boostBuilding || (thrustOn && mach >= THRUSTER_MACH_ON));
        if (!placing) {
            if (wantThruster) {
                boolean fast = boostBuilding || burningOverdrive;
                reveal = Math.min(1.0D, reveal + (fast ? THRUSTER_RISE_BOOST : THRUSTER_RISE));
                if (!thrusterBuildSounded) {
                    thrusterBuildSounded = true;
                    
                    
                    
                    
                    thrusterStowSounded = false;
                    
                    
                    
                    if (fast) {
                        playThrusterSound(dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_DEPLOY_FAST.get(),
                                1.0F * thrusterGain(), 1.00F);
                    } else {
                        playThrusterSound(dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_DEPLOY.get(),
                                0.90F * thrusterGain(), 1.00F);
                    }
                    MachProbe.event("thruster_build_audio", fast ? "fast" : "normal");
                }
                if (boostBuilding && reveal >= 0.999D) {
                    
                    
                    
                    if (++boostBurstDelayTicks >= BOOST_BURST_DELAY_TICKS) {
                        fireBoostBurst();
                    }
                }
            } else if (plume <= 0.05D || !canCarryThruster) {
                
                
                
                if (reveal > 0.02D && !thrusterStowSounded) {
                    thrusterStowSounded = true;
                    playThrusterSound(dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_STOW.get(),
                            0.90F * thrusterGain(), 1.00F);
                }
                reveal = Math.max(0.0D, reveal - THRUSTER_FALL);
            }
            if (reveal < 0.999D) {
                target *= smoothStep(0.85D, 1.0D, reveal);
            }
            if (boostBuilding && reveal >= 0.999D) {
                
                
                
                target = 0.0D;
            }
            if (reveal <= 0.02D) {
                thrusterBuildSounded = false;
                thrusterStowSounded = false;
                boostSequence = false;
                boostFired = false;
                boostSequenceTicks = 0;
                boostBurstDelayTicks = 0;
            }
            
            
            if (boostSequence && !boostFired && ++boostSequenceTicks > 30) {
                fireBoostBurst();
            }
            if (boostFlameTicks > 0) {
                boostFlameTicks--;
                target = 1.0D;      
            }
        }

        
        
        
        
        if (!placing && !jetpackOn) {
            reveal = 0.0D;
            plume = 0.0D;
            target = 0.0D;
        } else if (!placing && (countingDown || Stage3Sequence.isBurning())) {
            
            
            
            double keep = countingDown ? Stage3Sequence.modelWireKeep(0.0F) : 0.0D;
            reveal = Math.min(reveal, keep);
            plume = Math.min(plume, keep);
            target = Math.min(target, keep);
        }

        
        
        
        double flameRise = burningOverdrive ? 0.55D : THRUSTER_FLAME_RISE;
        
        
        boolean braking = FlightBinds.throttleDown();
        double flameFall = (flyingNow && !braking) ? PLUME_FALL : 0.30D;
        plume += (target - plume) * (target > plume ? flameRise : flameFall);

        
        
        
        ThrusterEngineAudio.tick(!placing && reveal > 0.05D, plume, target > plume + 0.01D, braking);

        if (!logged && draw > 0.02D) {
            logged = true;
            MachProbe.event("afterburner_fx", "circle drawn stage=" + stage
                    + " throttle=" + String.format("%.2f", Throttle.value()));
        }
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            
            
            Minecraft entityStage = Minecraft.getInstance();
            if (!pilotDepthReady && entityStage.player != null && entityStage.level != null
                    && entityStage.screen == null) {
                capturePilotDepth(entityStage, event.getPartialTick());
            }
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (draw <= 0.01D && plume <= 0.01D && reveal <= 0.01D) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || (mc.screen != null && !EffectEditMode.isActive()) || mc.isPaused()) {
            return;
        }
        
        
        
        if (mc.options != null && mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SHOCKWAVES.get()) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        if (!ensureInitialized()) {
            return;
        }

        drawCallsThisFrame++;

        float partial = event.getPartialTick();
        double time = mc.level.getGameTime() + partial;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        Vec3 playerPos = player.getPosition(partial);
        boolean modelSpace = EffectSpace.active(player);

        Vec3 frameCamPos;
        Vec3 frameOrigin;
        Vec3 frameNormal;
        Vec3 frameRight;
        Vec3 frameUp;
        Vector3f camForward;
        Vector3f camUp;
        Vector3f camRight;

        
        
        Quaternionf localRotation = modelSpace ? EffectSpace.rotation() : null;
        Vector3f worldForward = new Matrix3f(RenderSystem.getInverseViewRotationMatrix())
                .transform(new Vector3f(0.0F, 0.0F, -1.0F));
        Vector3f worldUp = new Matrix3f(RenderSystem.getInverseViewRotationMatrix())
                .transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vector3f worldRight = new Matrix3f(RenderSystem.getInverseViewRotationMatrix())
                .transform(new Vector3f(1.0F, 0.0F, 0.0F));
        if (worldForward.lengthSquared() < 0.5F) {
            worldForward = new Vector3f(camera.getLookVector());
            worldUp = new Vector3f(camera.getUpVector());
            worldRight = new Vector3f(camera.getLeftVector()).negate();
        }
        worldForward.normalize();
        worldUp.normalize();
        worldRight.normalize();

        
        
        
        
        float viewDot = worldForward.dot(camera.getLookVector());
        boolean perspectivePass = Math.abs(RenderSystem.getProjectionMatrix().m11()) > 0.3F;
        if (viewDot < 0.90F && !perspectivePass) {
            otherPassesThisFrame++;
            return;
        }
        float stampPartial = event.getPartialTick();
        long frameStamp = mc.level.getGameTime() * 2000L + (long) (stampPartial * 1000.0F);
        if (frameStamp == lastDrawnFrameStamp) {
            duplicateDrawsThisFrame++;
            return;
        }
        lastDrawnFrameStamp = frameStamp;
        long nowNanos = System.nanoTime();
        if (nowNanos - lastDrawProbeNanos > 2_000_000_000L) {
            MachProbe.event("effect_draws", "calls=" + drawCallsThisFrame
                    + " otherPass=" + otherPassesThisFrame
                    + " duplicates=" + duplicateDrawsThisFrame);
            drawCallsThisFrame = 0;
            otherPassesThisFrame = 0;
            duplicateDrawsThisFrame = 0;
            lastDrawProbeNanos = nowNanos;
        }

        if (modelSpace) {
            frameCamPos = EffectSpace.toLocal(localRotation, camPos.subtract(playerPos));
            
            
            frameOrigin = Vec3.ZERO;
            frameNormal = new Vec3(0.0D, 1.0D, 0.0D);
            frameRight = new Vec3(1.0D, 0.0D, 0.0D);
            frameUp = new Vec3(0.0D, 0.0D, 1.0D);
            camForward = toVector(EffectSpace.toLocal(localRotation,
                    new Vec3(worldForward.x, worldForward.y, worldForward.z)));
            camUp = toVector(EffectSpace.toLocal(localRotation,
                    new Vec3(worldUp.x, worldUp.y, worldUp.z)));
            camRight = toVector(EffectSpace.toLocal(localRotation,
                    new Vec3(worldRight.x, worldRight.y, worldRight.z)));
        } else {
            Vec3 motion = player.getDeltaMovement();
            Vec3 head = motion.lengthSqr() > 1.0E-4D ? motion.normalize() : player.getLookAngle().normalize();
            Vec3 helper = Math.abs(head.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 right = head.cross(helper);
            if (right.lengthSqr() < 1.0E-6D) {
                right = new Vec3(1.0D, 0.0D, 0.0D);
            }
            right = right.normalize();
            Vec3 up = head.cross(right).normalize();
            frameCamPos = Vec3.ZERO;
            frameOrigin = playerPos.subtract(camPos);
            frameNormal = head;
            frameRight = right;
            frameUp = up;
            camForward = worldForward;
            camUp = worldUp;
            camRight = worldRight;
        }

        
        
        
        
        
        if (modelSpace) {
            Quaternionf anchorDelta = modelAnchorDelta(camRight, camUp, camForward);
            if (anchorDelta != null) {
                frameRight = rotateVec(frameRight, anchorDelta);
                frameNormal = rotateVec(frameNormal, anchorDelta);
                frameUp = rotateVec(frameUp, anchorDelta);
            }
        }
        
        
        
        
        
        
        double airspeed = player.getDeltaMovement().length();
        double shakeRamp = Math.min(1.0D, Math.max(0.0D, (airspeed - 1.2D) / 8.0D));
        
        
        double packShake = DabrBoost.getStage() == DabrBoost.STAGE3 ? 0.0D : 0.0215D * shakeRamp;
        if ((reveal > 0.01D || plume > 0.01D) && packShake > 0.0001D) {
            
            
            double shakeTime = time * 0.05D;
            frameOrigin = frameOrigin
                    .add(frameRight.scale((Math.sin(shakeTime * 80.0D) * 0.50D
                            + Math.sin(shakeTime * 134.0D) * 0.25D) * packShake))
                    .add(frameUp.scale((Math.cos(shakeTime * 107.0D) * 0.45D
                            + Math.cos(shakeTime * 167.0D) * 0.15D) * packShake * 0.9D))
                    .add(frameNormal.scale(Math.sin(shakeTime * 64.0D + 1.3D) * 0.20D * packShake * 0.5D));
        }
        if (System.nanoTime() - lastMotionProbeNanos > 2_000_000_000L) {
            lastMotionProbeNanos = System.nanoTime();
            MachProbe.event("model_motion", String.format(java.util.Locale.ROOT,
                    "speed=%.2f shake=%.4f", airspeed, packShake));
        }
        Vec3 afterburnerOffset = EffectOffsets.raw("afterburner");
        Vec3 plumeOrigin = frameOrigin
                .add(frameRight.scale(afterburnerOffset.x))
                .add(frameNormal.scale(afterburnerOffset.y))
                .add(frameUp.scale(afterburnerOffset.z));
        float worldLight = worldLight(Minecraft.getInstance(), player);
        
        
        
        
        
        float timeOfDay = mc.level.getTimeOfDay(partial);
        double sunAngle = timeOfDay * Math.PI * 2.0D;
        Vec3 sunWorld = new Vec3(Math.sin(sunAngle), Math.max(Math.cos(sunAngle), 0.22D), 0.0D).normalize();
        Vec3 skyWorld = new Vec3(0.0D, 1.0D, 0.0D);
        if (modelSpace) {
            passLightDir = EffectSpace.toLocal(localRotation, sunWorld);
            passSkyDir = EffectSpace.toLocal(localRotation, skyWorld);
        } else {
            passLightDir = sunWorld;
            passSkyDir = skyWorld;
        }
        if (System.nanoTime() - lastLightProbeNanos > 2_000_000_000L) {
            lastLightProbeNanos = System.nanoTime();
            MachProbe.event("world_light", String.format("%.2f", worldLight));
        }
        
        
        
        
        Vec3 packOffset = EffectOffsets.raw("thruster");
        Vec3 bodySpine = frameOrigin
                .add(frameRight.scale(packOffset.x))
                .add(frameNormal.scale(packOffset.y))
                .add(frameUp.scale(packOffset.z - 0.16D));
        Vec3 bodyHip = bodySpine.add(frameNormal.scale(-0.20D));
        Vec3 bodyChest = bodySpine.add(frameNormal.scale(0.55D));
        Vec3 legFoot = bodySpine.add(frameNormal.scale(-1.10D));
        Vec3 legKnee = bodySpine.add(frameNormal.scale(-0.20D));

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int previousTexture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int previousTexture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL30.glBindVertexArray(vao);

            
            
            
            passSceneDepth = takePilotDepth();
            passPlumeDepth = passSceneDepth;
            long depthProbeNow = System.nanoTime();
            if (depthProbeNow - lastDepthProbeNanos > 3_000_000_000L) {
                lastDepthProbeNanos = depthProbeNow;
                MachProbe.event("scene_depth", passSceneDepth > 0 ? "on" : "off");
            }
            if (Stage3Sequence.isBurning()) {
                
                
                long packProbeNow = System.nanoTime();
                if (packProbeNow - lastPackProbeNanos > 1_000_000_000L) {
                    lastPackProbeNanos = packProbeNow;
                    LOG.info("[projectmach] od_pack reveal={} plume={} draw={} sceneDepth={} modelSpace={}"
                                    + " view={} fov={} camType={}",
                            fmt(reveal), fmt(plume), fmt(draw), passSceneDepth, modelSpace,
                            fmt(viewDot), fmt((double) mc.options.fov().get()),
                            mc.options.getCameraType());
                }
            }
            SceneTint.update();
            if (reveal > 0.01D && thrusterProgram > 0) {
                Vec3 thrusterOffset = EffectOffsets.raw("thruster");
                Vec3 thrusterOrigin = frameOrigin
                        .add(frameRight.scale(thrusterOffset.x))
                        .add(frameNormal.scale(thrusterOffset.y))
                        .add(frameUp.scale(thrusterOffset.z));
                drawThruster(frameCamPos, thrusterOrigin, frameNormal.scale(-1.0D), frameRight, frameUp,
                        camForward, camUp, camRight, time, worldLight,
                        bodyHip, bodyChest, legFoot, legKnee);
                
                
                passPlumeDepth = writeShellDepth(frameCamPos, thrusterOrigin, frameNormal.scale(-1.0D),
                        frameRight, frameUp, (float) thrusterScale, passSceneDepth <= 0,
                        camForward, camUp, camRight);
            }

            if (plume > 0.01D) {
                
                
                
                double halfSpacing = EffectOffsets.spacing("afterburner") * 0.5D;
                Vec3 sideOffset = frameRight.scale(halfSpacing);
                drawPlume(frameCamPos, plumeOrigin.subtract(sideOffset), frameNormal.scale(-1.0D), frameRight,
                        frameUp, camForward, camUp, camRight, time, bodyHip, bodyChest, legFoot, legKnee, plume);
                drawPlume(frameCamPos, plumeOrigin.add(sideOffset), frameNormal.scale(-1.0D), frameRight,
                        frameUp, camForward, camUp, camRight, time, bodyHip, bodyChest, legFoot, legKnee, plume);
            }
            if (draw > 0.01D) {
                drawCircle(frameCamPos, plumeOrigin, frameNormal, frameRight, frameUp,
                        camForward, camUp, camRight, time);
            }
        } finally {
            passSceneDepth = -1;
            passPlumeDepth = -1;
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture1);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture0);
            GL13.glActiveTexture(previousActiveTexture);
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL11.glDepthMask(depthMask);
            if (depthWasEnabled) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            } else {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            if (blendWasEnabled) {
                GL11.glEnable(GL11.GL_BLEND);
            } else {
                GL11.glDisable(GL11.GL_BLEND);
            }
            if (cullWasEnabled) {
                GL11.glEnable(GL11.GL_CULL_FACE);
            } else {
                GL11.glDisable(GL11.GL_CULL_FACE);
            }
            RenderSystem.setShader(() -> (ShaderInstance) null);
        }
    }

    private static void drawCircle(Vec3 camPos, Vec3 origin, Vec3 normal, Vec3 right, Vec3 up,
                                   Vector3f camForward, Vector3f camUp, Vector3f camRight, double time) {
        double radius = CIRCLE_RADIUS * (0.82D + 0.18D * draw);
        float spin = (float) (time * 0.018D);
        float intensity = (float) (draw * (0.85D + 0.15D * Math.sin(time * 0.12D)));

        GL20.glUseProgram(circleProgram);
        RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight,
                circleCamRight, circleCamUp, circleCamFwd, circleTan, circleAspect,
                Minecraft.getInstance());
        GL20.glUniform3f(circleCamPos, (float) camPos.x, (float) camPos.y, (float) camPos.z);
        GL20.glUniform3f(circleOrigin, (float) origin.x, (float) origin.y, (float) origin.z);
        GL20.glUniform3f(circleNormal, (float) normal.x, (float) normal.y, (float) normal.z);
        GL20.glUniform3f(circleRight, (float) right.x, (float) right.y, (float) right.z);
        GL20.glUniform3f(circleUp, (float) up.x, (float) up.y, (float) up.z);
        GL20.glUniform1f(circleRadius, (float) radius);
        GL20.glUniform1f(circleDraw, (float) draw);
        GL20.glUniform1f(circleSpin, spin);
        
        GL20.glUniform1f(circleShake, (float) (0.14D * Math.pow(plume, 1.5D)));
        GL20.glUniform1f(circleIntensity, intensity);
        GL20.glUniform1f(circleTime, (float) time * 0.05F);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    
    private static final float PX = 1.0F / 62.0F;                 
    private static final float TUNE_LENGTH = 3.0938F;
    private static final float TUNE_MOUTH = 0.2188F + (-3.8F) * PX;    
    private static final float TUNE_TIP = 0.0875F + (-3.8F) * PX;     
    private static final float TUNE_EXPO = 1.0000F;
    private static final float TUNE_TUBE_OPACITY = 10.0000F;
    private static final float TUNE_TUBE_FADE = 2.2500F;
    private static final float TUNE_CORE_BRIGHT = 40.0000F;
    private static final float TUNE_CORE_CLEAR = 1.0000F;
    private static final float TUNE_HOLLOW_START = -0.6700F;
    private static final float TUNE_HOLLOW_SPAN = 1.3200F;
    private static final float TUNE_EDGE_BRIGHT = 13.5000F;
    private static final float TUNE_EDGE_DECAY = 0.2500F;
    private static final float TUNE_OUT_BRIGHT = 0.0000F;
    private static final float TUNE_OUT_WIDTH = 0.0000F * PX;
    private static final float TUNE_OUT_FALLOFF = 0.0500F;
    private static final float TUNE_IN_BRIGHT = 0.3500F;
    private static final float TUNE_IN_WIDTH = 0.2000F;
    private static final float TUNE_IN_FALLOFF = 0.0500F;
    private static final float TUNE_EDGE_TAIL = 0.9500F;
    private static final float TUNE_TUBE_GLOW = 0.4000F;
    private static final float TUNE_FLOW_BRIGHT = 17.5000F;
    private static final float TUNE_FLOW_SPEED = 46.0000F;    
    private static final float TUNE_FLOW_SPREAD = 0.4800F;   
    private static final float TUNE_FLOW_DIA = 1.2800F;      
    private static final float TUNE_FLOW_OFFSET = 5.0000F;   
    private static final float TUNE_WAKE_OFFSET = -0.0625F;   
    private static final float TUNE_RING_OFFSET = 0.0000F;   
    private static final float TUNE_HALO_WIDTH = 0.0200F;   
    private static final float TUNE_MAGENTA_WIDTH = 0.1600F; 
    private static final float TUNE_RING_CORE_W = 0.5000F;   
    private static final float TUNE_CORE_RADIUS = 1.0700F;   
    private static final float TUNE_DISC_SOFT = 2.2000F;     
    private static final float TUNE_RING_SHAKE = 0.0094F;   
    private static final float TUNE_RING_SHAKE_FREQ = 60.0000F; 
    private static final float TUNE_RING_FLICKER = 0.1900F;  
    private static final float TUNE_EMERGE_SPEED = 0.0000F;   
    private static final float TUNE_EDGE_SPEED = 0.9000F;     
    private static final float TUNE_RIM_RADIUS = 1.1700F;     
    private static final float TUNE_RIM_THICK = 0.0100F;     
    private static final float TUNE_RIM_NOISE_FREQ = 10.0000F; 
    private static final float TUNE_RIM_SPEED = 86.5000F;      
    private static final float TUNE_RIM_NOISE = 2.1200F;      
    private static final float TUNE_EMERGE_CARVE = 0.4500F;  
    private static final float TUNE_MID_CLEAR = 1.0000F;      
    private static final float TUNE_AIR_BRIGHT = 65.0000F;     
    private static final float TUNE_AIR_DIA = 0.4300F;       
    private static final float TUNE_AIR_THICK = 0.2040F;     
    private static final float TUNE_AIR_LEN = 0.3563F;       
    private static final float TUNE_AIR_NOISE = 1.2000F;     
    private static final float TUNE_AIR_NOISE_FREQ = 8.0000F; 
    private static final float TUNE_AIR_SPEED = 25.5000F;      
    private static final float TUNE_AIR_DECAY = 1.9000F;      
    private static final float TUNE_AIR_OFFSET = -0.2812F;   
    private static final float TUNE_AIR_TAIL = 0.9000F;       
    private static final float TUNE_AIR_FADE_IN = 0.3500F;   
    private static final float TUNE_FLOW_DECAY = 2.6500F;
    private static final float TUNE_TEX_CONTRAST = 1.9000F;
    private static final float TUNE_STREAK_LEN = 2.0500F;
    private static final float TUNE_STREAK_WIDTH = 0.8500F;
    private static final float TUNE_FLOW_TAIL = 0.6700F;
    private static final float TUNE_EDGE_NOISE = 8.0000F;
    private static final float TUNE_EDGE_NOISE_FREQ = 0.0000F;
    private static final float TUNE_OPACITY = 1.5000F;
    private static final float TUNE_CELL_COUNT = 31.0000F;
    private static final float TUNE_CELL_START = 0.1100F;
    private static final float TUNE_CELL_SPACING = 0.0800F;
    private static final float TUNE_CELL_DIA = 0.9400F;
    private static final float TUNE_RING_BRIGHT = 5.2500F;
    private static final float TUNE_RING_WIDTH = 1.2500F * PX;
    private static final float TUNE_RING_DECAY = 2.2500F;
    private static final float TUNE_RING_TAIL = 1.0000F;
    private static final float TUNE_RING_NOISE = 0.7000F;
    private static final float TUNE_RING_NOISE_FREQ = 59.0000F;
    private static final float TUNE_WAKE_BRIGHT = 3.7500F;
    private static final float TUNE_WAKE_DECAY = 3.2000F;
    private static final float TUNE_WAKE_LEN = 0.2600F;
    private static final float TUNE_WAKE_WIDTH = 0.3100F;
    private static final float TUNE_WAKE_DIA = 1.1400F;
    private static final float TUNE_WAKE_TAIL = 1.0000F;
    private static final float TUNE_WAKE_NOISE = 0.8000F;
    private static final float TUNE_WAKE_NOISE_FREQ = 0.0000F;
    private static final float TUNE_NOZZLE_DISC = 5.4000F;
    private static final float TUNE_NOZZLE_SIZE = 3.9000F;
    private static final float TUNE_MAGENTA = 2.3500F;
    private static final float TUNE_MAGENTA_RADIUS = 0.6300F;
    private static final float TUNE_SHELL_W = 0.1700F;
    private static final float TUNE_RING_AX = 0.3000F;
    private static final float TUNE_RING_RAD = 0.4700F;
    private static final float TUNE_WAKE_AX = 10.3000F;
    private static final float TUNE_PLUME_SHAKE = 0.0120F;  
    private static final float TUNE_EXPOSURE = 0.3500F;

    private static Vector3f hexColor(String hex) {
        try {
            int rgb = Integer.parseInt(hex.substring(1), 16);
            return new Vector3f(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F,
                    (rgb & 255) / 255.0F);
        } catch (RuntimeException e) {
            return new Vector3f(1.0F, 1.0F, 1.0F);
        }
    }

    private static void uploadVec4(int loc, float x, float y, float z, float w) {
        GL20.glUniform4f(loc, x, y, z, w);
    }

    private static void uploadVec3(int loc, Vector3f c) {
        GL20.glUniform3f(loc, c.x, c.y, c.z);
    }

    private static void drawPlume(Vec3 camPos, Vec3 origin, Vec3 axis, Vec3 right, Vec3 up,
                                  Vector3f camForward, Vector3f camUp, Vector3f camRight, double time,
                                  Vec3 bodyA, Vec3 bodyB, Vec3 legA, Vec3 legB, double throttle) {
        if (!EffectOffsets.visible("afterburner") && !EffectEditMode.isEditing("afterburner")) {
            return;
        }
        
        double scale = 0.38D + 0.62D * throttle;
        
        
        double plumeScale = EffectOffsets.scale("afterburner");
        double plumeLengthScale = EffectOffsets.length("afterburner");
        double length = TUNE_LENGTH * scale * plumeLengthScale;
        double nozzleRadius = NOZZLE_RADIUS * plumeScale;
        double radiusMouth = nozzleRadius;
        double radiusTip = nozzleRadius * (TUNE_TIP / TUNE_MOUTH);
        
        
        
        double rnLimit = 1.0D + Math.max(TUNE_OUT_WIDTH, 0.05D);
        rnLimit = Math.max(rnLimit, TUNE_CELL_DIA + 3.0D * TUNE_RING_RAD);
        rnLimit = Math.max(rnLimit, TUNE_WAKE_DIA * (1.0D + 3.0D * TUNE_WAKE_WIDTH));
        rnLimit = Math.max(rnLimit, TUNE_FLOW_DIA);
        rnLimit = Math.max(rnLimit, 1.0D + 2.2D * TUNE_HALO_WIDTH);
        rnLimit = Math.max(rnLimit, Math.max(0.30D * TUNE_NOZZLE_SIZE,
                (TUNE_MAGENTA_RADIUS + 2.5D * TUNE_MAGENTA_WIDTH) * TUNE_NOZZLE_SIZE / 6.0D));
        double radiusMax = Math.max(radiusMouth, radiusTip) * rnLimit + 0.30D;

        float intensity = (float) (Math.pow(throttle, 1.35D)
                * (0.90D + 0.10D * Math.sin(time * 0.35D))
                * (1.0D + 0.20D * smoothStep(0.55D, 1.0D, throttle)));

        GL20.glUseProgram(plumeProgram);
        RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight,
                plumeCamRight, plumeCamUp, plumeCamFwd, plumeTan, plumeAspect,
                Minecraft.getInstance());
        GL20.glUniform3f(plumeCamPos, (float) camPos.x, (float) camPos.y, (float) camPos.z);
        GL20.glUniform3f(plumeOrigin, (float) origin.x, (float) origin.y, (float) origin.z);
        GL20.glUniform3f(plumeAxis, (float) axis.x, (float) axis.y, (float) axis.z);
        GL20.glUniform3f(plumeRight, (float) right.x, (float) right.y, (float) right.z);
        GL20.glUniform3f(plumeUp, (float) up.x, (float) up.y, (float) up.z);
        GL20.glUniform1f(plumeLength, (float) length);
        GL20.glUniform1f(plumeRadiusMax, (float) radiusMax);
        GL20.glUniform1f(plumeScreenH, (float) Math.max(1, Minecraft.getInstance().getWindow().getHeight()));
        GL20.glUniform1i(plumeSteps, 40);
        GL20.glUniform1f(plumeShakeLoc, (float) (TUNE_PLUME_SHAKE * Math.pow(throttle, 1.3D)));
        Minecraft plumeMc = Minecraft.getInstance();
        plumeProjBuffer.clear();
        RenderSystem.getProjectionMatrix().get(plumeProjBuffer);
        GL20.glUniformMatrix4fv(plumeProjL, false, plumeProjBuffer);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, passPlumeDepth > 0 ? passPlumeDepth : 0);
        GL20.glUniform1i(plumeDepthTexL, 1);
        GL20.glUniform1i(plumeUseDepthL, passPlumeDepth > 0 ? 1 : 0);
        GL20.glUniform2f(plumeScreenL, (float) bodyDepthScreenW, (float) bodyDepthScreenH);
        GL20.glUniform3f(plumeBodyA, (float) bodyA.x, (float) bodyA.y, (float) bodyA.z);
        GL20.glUniform3f(plumeBodyB, (float) bodyB.x, (float) bodyB.y, (float) bodyB.z);
        GL20.glUniform3f(plumeLegA, (float) legA.x, (float) legA.y, (float) legA.z);
        GL20.glUniform3f(plumeLegB, (float) legB.x, (float) legB.y, (float) legB.z);
        GL20.glUniform1f(plumeEmerge, (float) throttle);
        GL20.glUniform1f(plumeIntensity, intensity);
        GL20.glUniform1f(plumeTime, (float) (time * 0.05D));

        uploadVec4(plumePacked[0], (float) radiusMouth, (float) radiusTip, TUNE_EXPO, TUNE_FLOW_OFFSET);
        uploadVec4(plumePacked[1], TUNE_TUBE_OPACITY, TUNE_TUBE_FADE, TUNE_CORE_BRIGHT, TUNE_CORE_CLEAR);
        uploadVec4(plumePacked[2], TUNE_HOLLOW_START, TUNE_HOLLOW_SPAN, TUNE_EDGE_BRIGHT, TUNE_EDGE_DECAY);
        uploadVec4(plumePacked[3], TUNE_OUT_BRIGHT, TUNE_OUT_WIDTH, TUNE_OUT_FALLOFF, TUNE_IN_BRIGHT);
        uploadVec4(plumePacked[4], TUNE_IN_WIDTH, TUNE_IN_FALLOFF, TUNE_EDGE_TAIL, TUNE_TUBE_GLOW);
        uploadVec4(plumePacked[5], TUNE_FLOW_BRIGHT, TUNE_FLOW_SPEED, TUNE_FLOW_SPREAD, TUNE_FLOW_DECAY);
        uploadVec4(plumePacked[6], TUNE_TEX_CONTRAST, TUNE_STREAK_LEN, TUNE_STREAK_WIDTH, TUNE_FLOW_TAIL);
        uploadVec4(plumePacked[7], TUNE_EDGE_NOISE, TUNE_EDGE_NOISE_FREQ, TUNE_OPACITY, TUNE_WAKE_OFFSET);
        uploadVec4(plumePacked[8], TUNE_CELL_COUNT, TUNE_CELL_START, TUNE_CELL_SPACING, TUNE_CELL_DIA);
        uploadVec4(plumePacked[9], TUNE_RING_BRIGHT, TUNE_RING_WIDTH, TUNE_RING_DECAY, TUNE_RING_TAIL);
        uploadVec4(plumePacked[10], TUNE_RING_NOISE, TUNE_RING_NOISE_FREQ, TUNE_WAKE_BRIGHT, TUNE_WAKE_DECAY);
        uploadVec4(plumePacked[11], TUNE_WAKE_LEN, TUNE_WAKE_WIDTH, TUNE_WAKE_DIA, TUNE_WAKE_TAIL);
        uploadVec4(plumePacked[12], TUNE_WAKE_NOISE, TUNE_WAKE_NOISE_FREQ, TUNE_NOZZLE_DISC, TUNE_NOZZLE_SIZE);
        uploadVec4(plumePacked[13], TUNE_MAGENTA, TUNE_MAGENTA_RADIUS, TUNE_FLOW_DIA, TUNE_RING_OFFSET);
        uploadVec4(plumePacked[14], TUNE_SHELL_W, TUNE_RING_AX, TUNE_RING_RAD, TUNE_WAKE_AX);
        uploadVec4(plumePacked[15], TUNE_EXPOSURE, 1.0F, 1.0F, 1.0F);
        uploadVec4(plumePacked[16], 1.0F, 1.0F, 0.0F, 0.0F);
        uploadVec4(plumePacked[17], TUNE_HALO_WIDTH, TUNE_MAGENTA_WIDTH, TUNE_RING_CORE_W, TUNE_CORE_RADIUS);
        
        float shakeScale = (float) (0.30D + 0.70D * throttle);
        uploadVec4(plumePacked[18], TUNE_DISC_SOFT, TUNE_RING_SHAKE * shakeScale,
                TUNE_RING_SHAKE_FREQ, TUNE_RING_FLICKER * shakeScale);
        uploadVec4(plumePacked[19], TUNE_EMERGE_SPEED, TUNE_EDGE_SPEED, TUNE_RIM_NOISE, 0.0F);
        uploadVec4(plumePacked[20], TUNE_RIM_RADIUS, TUNE_RIM_THICK, TUNE_RIM_NOISE_FREQ, TUNE_RIM_SPEED);
        uploadVec4(plumePacked[21], TUNE_EMERGE_CARVE, TUNE_MID_CLEAR, 0.0F, 0.0F);
        uploadVec4(plumePacked[22], TUNE_AIR_BRIGHT, TUNE_AIR_DIA, TUNE_AIR_THICK, TUNE_AIR_LEN);
        uploadVec4(plumePacked[23], TUNE_AIR_NOISE, TUNE_AIR_NOISE_FREQ, TUNE_AIR_SPEED, TUNE_AIR_DECAY);
        uploadVec4(plumePacked[24], TUNE_AIR_TAIL, 1.0F, TUNE_AIR_OFFSET, TUNE_AIR_FADE_IN);
        if (remoteOverdrivePalette) {
            
            uploadVec3(plumeColorLoc[0], hexColor("#ffd8a8"));
            uploadVec3(plumeColorLoc[1], hexColor("#ff7a33"));
            uploadVec3(plumeColorLoc[2], hexColor("#fff8e8"));
            uploadVec3(plumeColorLoc[3], hexColor("#ff4d1a"));
            uploadVec3(plumeColorLoc[4], hexColor("#fff2d0"));
            uploadVec3(plumeColorLoc[5], hexColor("#ff9a4d"));
            uploadVec3(plumeColorLoc[6], hexColor("#ff5522"));
            uploadVec3(plumeColorLoc[7], hexColor("#ffb070"));
        } else {
            uploadVec3(plumeColorLoc[0], hexColor("#ffb8b8"));
            uploadVec3(plumeColorLoc[1], hexColor("#80aaff"));
            uploadVec3(plumeColorLoc[2], hexColor("#ffffff"));
            uploadVec3(plumeColorLoc[3], hexColor("#ff8b4d"));
            uploadVec3(plumeColorLoc[4], hexColor("#ffffff"));
            uploadVec3(plumeColorLoc[5], hexColor("#99b8ff"));
            uploadVec3(plumeColorLoc[6], hexColor("#c76bff"));
            uploadVec3(plumeColorLoc[7], hexColor("#ff7070"));
        }

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

        
    }

    private static Vector3f toVector(Vec3 vector) {
        return new Vector3f((float) vector.x, (float) vector.y, (float) vector.z);
    }

    private static double smoothStep(double edge0, double edge1, double value) {
        double t = Math.max(0.0D, Math.min(1.0D, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0D - 2.0D * t);
    }

    private static boolean ensureInitialized() {
        if (circleProgram != -1 && plumeProgram != -1) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            circleProgram = link(VERTEX_SOURCE, CIRCLE_FRAGMENT_SOURCE);
            plumeProgram = link(VERTEX_SOURCE, PLUME_FRAGMENT_SOURCE);
            vao = GL30.glGenVertexArrays();

            circleCamPos = location(circleProgram, "uCamPos");
            circleCamRight = location(circleProgram, "uCamRight");
            circleCamUp = location(circleProgram, "uCamUp");
            circleCamFwd = location(circleProgram, "uCamForward");
            circleTan = location(circleProgram, "uTanHalfFov");
            circleAspect = location(circleProgram, "uAspect");
            circleOrigin = location(circleProgram, "uOrigin");
            circleNormal = location(circleProgram, "uNormal");
            circleRight = location(circleProgram, "uRight");
            circleUp = location(circleProgram, "uUp");
            circleRadius = location(circleProgram, "uRadius");
            circleDraw = location(circleProgram, "uDraw");
            circleSpin = location(circleProgram, "uSpin");
        circleShake = location(circleProgram, "uShake");
            circleIntensity = location(circleProgram, "uIntensity");
            circleTime = location(circleProgram, "uTime");

            plumeCamPos = location(plumeProgram, "uCamPos");
            plumeCamRight = location(plumeProgram, "uCamRight");
            plumeCamUp = location(plumeProgram, "uCamUp");
            plumeCamFwd = location(plumeProgram, "uCamForward");
            plumeTan = location(plumeProgram, "uTanHalfFov");
            plumeAspect = location(plumeProgram, "uAspect");
        plumeScreenH = location(plumeProgram, "uScreenH");
        plumeSteps = location(plumeProgram, "uSteps");
        plumeShakeLoc = location(plumeProgram, "uPlumeShake");
        plumeProjL = location(plumeProgram, "uProj");
        plumeDepthTexL = location(plumeProgram, "uDepthTex");
        plumeUseDepthL = location(plumeProgram, "uUseDepth");
        plumeScreenL = location(plumeProgram, "uScreen");
        plumeBodyA = location(plumeProgram, "uBodyA");
        plumeBodyB = location(plumeProgram, "uBodyB");
        plumeLegA = location(plumeProgram, "uLegA");
        plumeLegB = location(plumeProgram, "uLegB");
            plumeOrigin = location(plumeProgram, "uOrigin");
            plumeAxis = location(plumeProgram, "uAxis");
            plumeRight = location(plumeProgram, "uRight");
            plumeUp = location(plumeProgram, "uUp");
            plumeLength = location(plumeProgram, "uLength");
            plumeRadiusMouth = location(plumeProgram, "uRadiusMouth");
            plumeRadiusTip = location(plumeProgram, "uRadiusTip");
            plumeRadiusMax = location(plumeProgram, "uRadiusMax");
            plumeEmerge = location(plumeProgram, "uEmerge");
            plumeIntensity = location(plumeProgram, "uIntensity");
            plumeTime = location(plumeProgram, "uTime");
            for (int i = 0; i < plumePacked.length; i++) {
                plumePacked[i] = location(plumeProgram, "uP" + i);
            }
            plumeColorLoc[0] = location(plumeProgram, "uCoreColor");
            plumeColorLoc[1] = location(plumeProgram, "uEdgeColor");
            plumeColorLoc[2] = location(plumeProgram, "uFlowColor");
            plumeColorLoc[3] = location(plumeProgram, "uRingColor");
            plumeColorLoc[4] = location(plumeProgram, "uRingCoreColor");
            plumeColorLoc[5] = location(plumeProgram, "uWakeColor");
            plumeColorLoc[6] = location(plumeProgram, "uMagColor");
        plumeColorLoc[7] = location(plumeProgram, "uAirColor");

            try {
                thrusterProgram = link(THRUSTER_VERTEX_SOURCE, THRUSTER_FRAGMENT_SOURCE);
                buildThrusterMesh();
                thrCamPos = location(thrusterProgram, "uCamPos");
                thrCamRight = location(thrusterProgram, "uCamRight");
                thrCamUp = location(thrusterProgram, "uCamUp");
                thrCamFwd = location(thrusterProgram, "uCamForward");
                thrTan = location(thrusterProgram, "uTanHalfFov");
                thrAspect = location(thrusterProgram, "uAspect");
                thrOrigin = location(thrusterProgram, "uOrigin");
                thrRight = location(thrusterProgram, "uRight");
                thrUp = location(thrusterProgram, "uUp");
                thrAxis = location(thrusterProgram, "uAxis");
                thrReveal = location(thrusterProgram, "uReveal");
                thrTime = location(thrusterProgram, "uTime");
                thrWire = location(thrusterProgram, "uWire");
                thrScale = location(thrusterProgram, "uScale");
                thrBodyA = location(thrusterProgram, "uBodyA");
                thrBodyB = location(thrusterProgram, "uBodyB");
                thrLegA = location(thrusterProgram, "uLegA");
                thrLegB = location(thrusterProgram, "uLegB");
                thrProj = location(thrusterProgram, "uProj");
                thrLight = location(thrusterProgram, "uLight");
                thrTint = location(thrusterProgram, "uTint");
                thrTex = location(thrusterProgram, "uTex");
                thrUseTex = location(thrusterProgram, "uUseTex");
                thrDepthTex = location(thrusterProgram, "uDepthTex");
                thrUseDepth = location(thrusterProgram, "uUseDepth");
                thrScreen = location(thrusterProgram, "uScreen");
                thrMach = location(thrusterProgram, "uMach");
                thrLightDir = location(thrusterProgram, "uLightDir");
                thrSkyDir = location(thrusterProgram, "uSkyDir");
                try {
                    gearDepthProgram = link(SHELL_DEPTH_VERTEX_SOURCE, SHELL_DEPTH_FRAGMENT_SOURCE);
                    gearScale = location(gearDepthProgram, "uScale");
                    gearProj = location(gearDepthProgram, "uProj");
                    gearCamPos = location(gearDepthProgram, "uCamPos");
                    gearCamRight = location(gearDepthProgram, "uCamRight");
                    gearCamUp = location(gearDepthProgram, "uCamUp");
                    gearCamForward = location(gearDepthProgram, "uCamForward");
                    gearOrigin = location(gearDepthProgram, "uOrigin");
                    gearRight = location(gearDepthProgram, "uRight");
                    gearUp = location(gearDepthProgram, "uUp");
                    gearAxis = location(gearDepthProgram, "uAxis");
                } catch (Throwable t) {
                    gearDepthProgram = -1;
                    LOG.error("[projectmach] shell depth pass failed (flames keep only the pilot occluder)", t);
                }
            } catch (Throwable t) {
                thrusterProgram = -1;
                LOG.error("[projectmach] foot thruster pass failed (plume/circle unaffected)", t);
            }

            LOG.info("[projectmach] afterburner passes compiled (circle {}, plume {})",
                    circleProgram, plumeProgram);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] afterburner passes failed", t);
            return false;
        }
    }



    
    public static boolean jetpackVisualsEnabled() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.JETPACK_ENABLED.get();
    }

    



    public static float plumeStrength() {
        return (float) plume;
    }

    
    public static float revealStrength() {
        return (float) reveal;
    }

    
    
    
    
    
    
    
    

    
    private static boolean remoteOverdrivePalette;
    private static boolean remotePassActive;
    private static int remoteSavedProgram;
    private static int remoteSavedVao;
    private static boolean remoteSavedDepth;
    private static boolean remoteSavedBlend;
    private static boolean remoteSavedCull;
    private static boolean remoteSavedDepthMask;
    private static int remoteSavedActiveTexture;
    private static int remoteSavedTexture0;
    private static int remoteSavedTexture1;
    





    private static int remoteSceneDepth = -1;
    private static int remoteSceneWidth = 1;
    private static int remoteSceneHeight = 1;

    
    public static void setRemoteSceneDepth(int texture, int width, int height) {
        remoteSceneDepth = texture;
        remoteSceneWidth = Math.max(1, width);
        remoteSceneHeight = Math.max(1, height);
    }

    
    public static boolean beginRemotePass() {
        if (remotePassActive) {
            return true;
        }
        if (!ensureInitialized()) {
            return false;
        }
        remotePassActive = true;
        remoteSavedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        remoteSavedVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        remoteSavedDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        remoteSavedBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        remoteSavedCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        remoteSavedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        remoteSavedActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        remoteSavedTexture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        remoteSavedTexture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL30.glBindVertexArray(vao);
        return true;
    }

    
    public static void endRemotePass() {
        if (!remotePassActive) {
            return;
        }
        remotePassActive = false;
        remoteOverdrivePalette = false;
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, remoteSavedTexture1);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, remoteSavedTexture0);
        GL13.glActiveTexture(remoteSavedActiveTexture);
        GL20.glUseProgram(remoteSavedProgram);
        GL30.glBindVertexArray(remoteSavedVao);
        GL11.glDepthMask(remoteSavedDepthMask);
        if (remoteSavedDepth) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        } else {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        if (remoteSavedBlend) {
            GL11.glEnable(GL11.GL_BLEND);
        } else {
            GL11.glDisable(GL11.GL_BLEND);
        }
        if (remoteSavedCull) {
            GL11.glEnable(GL11.GL_CULL_FACE);
        } else {
            GL11.glDisable(GL11.GL_CULL_FACE);
        }
        RenderSystem.setShader(() -> (ShaderInstance) null);
    }

    








    public static boolean drawRemoteFx(Minecraft mc, Vec3 camPos, double px, double py, double pz,
            Quaternionf attitude, float plumeStrength, float revealStrength, float mach, boolean overdrive,
            Vector3f worldForward, Vector3f worldUp, Vector3f worldRight, double time) {
        if (mc.level == null || attitude == null) {
            return false;
        }
        if (plumeStrength < 0.01F && revealStrength < 0.01F) {
            return false;
        }
        if (!ensureInitialized()) {
            return false;
        }
        
        
        Quaternionf rot = new Quaternionf(attitude)
                .mul(new Quaternionf().rotationY((float) Math.PI))
                .mul(new Quaternionf().rotationX((float) Math.toRadians(-90.0D)));
        Quaternionf inv = new Quaternionf(rot).conjugate();
        Vec3 camRel = new Vec3(camPos.x - px, camPos.y - py, camPos.z - pz);
        Vec3 frameCamPos = rotateVec(camRel, inv);
        Vec3 frameOrigin = Vec3.ZERO;
        Vec3 frameNormal = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 frameRight = new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 frameUp = new Vec3(0.0D, 0.0D, 1.0D);
        Vector3f camForward = toVector(rotateVec(new Vec3(worldForward.x, worldForward.y, worldForward.z), inv));
        Vector3f camUp = toVector(rotateVec(new Vec3(worldUp.x, worldUp.y, worldUp.z), inv));
        Vector3f camRight = toVector(rotateVec(new Vec3(worldRight.x, worldRight.y, worldRight.z), inv));

        Vec3 afterburnerOffset = EffectOffsets.raw("afterburner");
        Vec3 plumeOrigin = frameOrigin
                .add(frameRight.scale(afterburnerOffset.x))
                .add(frameNormal.scale(afterburnerOffset.y))
                .add(frameUp.scale(afterburnerOffset.z));
        Vec3 packOffset = EffectOffsets.raw("thruster");
        Vec3 thrusterOrigin = frameOrigin
                .add(frameRight.scale(packOffset.x))
                .add(frameNormal.scale(packOffset.y))
                .add(frameUp.scale(packOffset.z));
        Vec3 bodySpine = frameOrigin
                .add(frameRight.scale(packOffset.x))
                .add(frameNormal.scale(packOffset.y))
                .add(frameUp.scale(packOffset.z - 0.16D));
        Vec3 bodyHip = bodySpine.add(frameNormal.scale(-0.20D));
        Vec3 bodyChest = bodySpine.add(frameNormal.scale(0.55D));
        Vec3 legFoot = bodySpine.add(frameNormal.scale(-1.10D));
        Vec3 legKnee = bodySpine.add(frameNormal.scale(-0.20D));

        
        float light = 0.92F;
        double sunAngle = mc.level.getTimeOfDay((float) (time - mc.level.getGameTime())) * Math.PI * 2.0D;
        Vec3 sunWorld = new Vec3(Math.sin(sunAngle), Math.max(Math.cos(sunAngle), 0.22D), 0.0D).normalize();

        double savedPlume = plume;
        double savedReveal = reveal;
        double savedScale = thrusterScale;
        int savedSceneDepth = passSceneDepth;
        int savedPlumeDepth = passPlumeDepth;
        int savedScreenW = bodyDepthScreenW;
        int savedScreenH = bodyDepthScreenH;
        double savedMach = passMach;
        Vec3 savedLightDir = passLightDir;
        Vec3 savedSkyDir = passSkyDir;
        boolean savedPalette = remoteOverdrivePalette;
        try {
            plume = plumeStrength;
            reveal = overdrive ? 0.0D : revealStrength;
            thrusterScale = EffectOffsets.scale("thruster");
            
            
            
            passSceneDepth = remoteSceneDepth;
            passPlumeDepth = remoteSceneDepth;
            if (remoteSceneDepth > 0) {
                bodyDepthScreenW = remoteSceneWidth;
                bodyDepthScreenH = remoteSceneHeight;
            }
            passMach = mach;
            passLightDir = rotateVec(sunWorld, inv);
            passSkyDir = rotateVec(new Vec3(0.0D, 1.0D, 0.0D), inv);
            remoteOverdrivePalette = overdrive;
            if (reveal > 0.01D) {
                drawThruster(frameCamPos, thrusterOrigin, frameNormal.scale(-1.0D), frameRight, frameUp,
                        camForward, camUp, camRight, time, light, bodyHip, bodyChest, legFoot, legKnee);
            }
            double effectivePlume = overdrive ? 1.0D : plume;
            plume = effectivePlume;
            if (effectivePlume > 0.01D) {
                double halfSpacing = EffectOffsets.spacing("afterburner") * 0.5D;
                Vec3 sideOffset = frameRight.scale(halfSpacing);
                drawPlume(frameCamPos, plumeOrigin.subtract(sideOffset), frameNormal.scale(-1.0D), frameRight,
                        frameUp, camForward, camUp, camRight, time, bodyHip, bodyChest, legFoot, legKnee,
                        effectivePlume);
                drawPlume(frameCamPos, plumeOrigin.add(sideOffset), frameNormal.scale(-1.0D), frameRight,
                        frameUp, camForward, camUp, camRight, time, bodyHip, bodyChest, legFoot, legKnee,
                        effectivePlume);
            }
            return true;
        } finally {
            plume = savedPlume;
            reveal = savedReveal;
            thrusterScale = savedScale;
            passSceneDepth = savedSceneDepth;
            passPlumeDepth = savedPlumeDepth;
            bodyDepthScreenW = savedScreenW;
            bodyDepthScreenH = savedScreenH;
            passMach = savedMach;
            passLightDir = savedLightDir;
            passSkyDir = savedSkyDir;
            remoteOverdrivePalette = savedPalette;
        }
    }

    







    public static void onBoostKeyPress() {
        boostSequence = true;
        boostFired = false;
        boostSequenceTicks = 0;
        boostBurstDelayTicks = 0;
        boostFlameTicks = 0;
    }

    
    private static void fireBoostBurst() {
        if (boostFired) {
            return;
        }
        boostFired = true;
        boostSequenceTicks = 0;
        reveal = 1.0D;
        plume = 1.0D;
        boostFlameTicks = 14;
        ClientFxHandler.triggerBoostBoom();
        
        
        ThrusterEngineAudio.boostBurst();
        MachProbe.event("thruster_boost", "shell locked - boom + vapour + full flame");
    }

    
    private static float thrusterGain() {
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()) {
            return 1.0F;
        }
        if (!dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return 0.0F;
        }
        return (float) (dev.local.elytraflightfx.FxConfig.JETPACK_BUILD_VOLUME.get().doubleValue()
                * dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue());
    }

    
    private static void playThrusterSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || event == null) {
            return;
        }
        
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                || !dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        EffectEditMode.playSound(mc.getSoundManager(), new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                event.getLocation(),
                net.minecraft.sounds.SoundSource.PLAYERS,
                volume, pitch,
                net.minecraft.util.RandomSource.create(),
                false, 0,
                net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D,
                true));
    }

    private static void buildThrusterMesh() {
        
        
        
        float[] solid = null;
        float[] wire = null;
        try (java.io.InputStream in = AfterburnerFx.class.getResourceAsStream(
                "/assets/projectmach/effect/jetpack_mesh.txt")) {
            if (in != null) {
                java.util.ArrayList<Float> sv = new java.util.ArrayList<>(16384);
                java.util.ArrayList<Float> wv = new java.util.ArrayList<>(16384);
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    String text = line.trim();
                    if (text.isEmpty() || text.charAt(0) == '#') {
                        continue;
                    }
                    String[] parts = text.split("\\s+");
                    if (text.charAt(0) == 'v' && parts.length >= 13) {
                        for (int i = 1; i <= 12; i++) {
                            sv.add(Float.parseFloat(parts[i]));
                        }
                    } else if (text.charAt(0) == 'e' && parts.length >= 7) {
                        for (int i = 1; i <= 6; i++) {
                            wv.add(Float.parseFloat(parts[i]));
                        }
                    }
                }
                if (sv.size() >= 36 && sv.size() % 36 == 0 && wv.size() >= 6) {
                    solid = new float[sv.size()];
                    for (int i = 0; i < solid.length; i++) {
                        solid[i] = sv.get(i);
                    }
                    wire = new float[wv.size()];
                    for (int i = 0; i < wire.length; i++) {
                        wire[i] = wv.get(i);
                    }
                }
            }
        } catch (Throwable ignored) {
            solid = null;
            wire = null;
        }
        thrusterMeshTextured = solid != null;
        if (solid == null) {
        int boxes = THRUSTER_BOXES.length / 11;
        solid = new float[boxes * 36 * 12];
        wire = new float[boxes * 24 * 3];
        int sp = 0;
        int wp = 0;
        float[] px = new float[8];
        float[] py = new float[8];
        float[] pz = new float[8];
        int[][] faces = {
                {1, 5, 7, 3},
                {0, 2, 6, 4},
                {2, 3, 7, 6},
                {0, 4, 5, 1},
                {4, 6, 7, 5},
                {0, 1, 3, 2}
        };
        float[][] normals = {
                {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
        };
        int[][] edges = {
                {0, 1}, {2, 3}, {4, 5}, {6, 7},
                {0, 2}, {1, 3}, {4, 6}, {5, 7},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int b = 0; b < boxes; b++) {
            int o = b * 11;
            float x0 = THRUSTER_BOXES[o];
            float y0 = THRUSTER_BOXES[o + 1];
            float z0 = THRUSTER_BOXES[o + 2];
            float x1 = THRUSTER_BOXES[o + 3];
            float y1 = THRUSTER_BOXES[o + 4];
            float z1 = THRUSTER_BOXES[o + 5];
            double rot = Math.toRadians(THRUSTER_BOXES[o + 6]);
            float ox = THRUSTER_BOXES[o + 7];
            float oy = THRUSTER_BOXES[o + 8];
            float kind = THRUSTER_BOXES[o + 10];
            float ca = (float) Math.cos(rot);
            float sa = (float) Math.sin(rot);
            for (int i = 0; i < 8; i++) {
                float x = (i & 1) != 0 ? x1 : x0;
                float y = (i & 2) != 0 ? y1 : y0;
                float z = (i & 4) != 0 ? z1 : z0;
                float rx = x - ox;
                float ry = y - oy;
                px[i] = (ox + rx * ca - ry * sa) * (1.0F / 16.0F);
                py[i] = (oy + rx * sa + ry * ca) * (1.0F / 16.0F);
                pz[i] = z * (1.0F / 16.0F);
            }
            for (int f = 0; f < 6; f++) {
                float nx = normals[f][0];
                float ny = normals[f][1];
                float nz = normals[f][2];
                float rnx = nx * ca - ny * sa;
                float rny = nx * sa + ny * ca;
                int[] q = faces[f];
                int[] tri = {q[0], q[1], q[2], q[0], q[2], q[3]};
                for (int t = 0; t < 6; t++) {
                    int ci = tri[t];
                    solid[sp++] = px[ci];
                    solid[sp++] = py[ci];
                    solid[sp++] = pz[ci];
                    solid[sp++] = rnx;
                    solid[sp++] = rny;
                    solid[sp++] = nz;
                    solid[sp++] = rnx;
                    solid[sp++] = rny;
                    solid[sp++] = nz;
                    solid[sp++] = 0.0F;
                    solid[sp++] = 0.0F;
                    solid[sp++] = kind;
                }
            }
            for (int e = 0; e < 12; e++) {
                for (int t = 0; t < 2; t++) {
                    int ci = edges[e][t];
                    wire[wp++] = px[ci];
                    wire[wp++] = py[ci];
                    wire[wp++] = pz[ci];
                }
            }
        }
        thrusterSolidVerts = sp / 12;
        thrusterWireVerts = wp / 3;
        } else {
            thrusterSolidVerts = solid.length / 12;
            thrusterWireVerts = wire.length / 3;
            MachProbe.event("thruster_mesh", "baked jetpack tris=" + (thrusterSolidVerts / 3)
                    + (thrusterMeshTextured ? " textured" : ""));
        }
        thrusterSolidCpu = solid;
        thrusterTriangles = thrusterSolidVerts / 3;
        thrusterSortBuffer = BufferUtils.createFloatBuffer(solid.length);

        thrusterVaoSolid = GL30.glGenVertexArrays();
        thrusterVboSolid = GL15.glGenBuffers();
        GL30.glBindVertexArray(thrusterVaoSolid);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, thrusterVboSolid);
        FloatBuffer sb = BufferUtils.createFloatBuffer(solid.length);
        sb.put(solid).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, sb, GL15.GL_DYNAMIC_DRAW);
        int stride = 12 * 4;
        int aPos = GL20.glGetAttribLocation(thrusterProgram, "aPos");
        int aNormal = GL20.glGetAttribLocation(thrusterProgram, "aNormal");
        int aSmooth = GL20.glGetAttribLocation(thrusterProgram, "aSmooth");
        int aUv = GL20.glGetAttribLocation(thrusterProgram, "aUv");
        int aKind = GL20.glGetAttribLocation(thrusterProgram, "aKind");
        if (aPos >= 0) {
            GL20.glEnableVertexAttribArray(aPos);
            GL20.glVertexAttribPointer(aPos, 3, GL11.GL_FLOAT, false, stride, 0L);
        }
        if (aNormal >= 0) {
            GL20.glEnableVertexAttribArray(aNormal);
            GL20.glVertexAttribPointer(aNormal, 3, GL11.GL_FLOAT, false, stride, 12L);
        }
        if (aSmooth >= 0) {
            GL20.glEnableVertexAttribArray(aSmooth);
            GL20.glVertexAttribPointer(aSmooth, 3, GL11.GL_FLOAT, false, stride, 24L);
        }
        if (aUv >= 0) {
            GL20.glEnableVertexAttribArray(aUv);
            GL20.glVertexAttribPointer(aUv, 2, GL11.GL_FLOAT, false, stride, 36L);
        }
        if (aKind >= 0) {
            GL20.glEnableVertexAttribArray(aKind);
            GL20.glVertexAttribPointer(aKind, 1, GL11.GL_FLOAT, false, stride, 44L);
        }

        thrusterVaoWire = GL30.glGenVertexArrays();
        thrusterVboWire = GL15.glGenBuffers();
        GL30.glBindVertexArray(thrusterVaoWire);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, thrusterVboWire);
        FloatBuffer wb = BufferUtils.createFloatBuffer(wire.length);
        wb.put(wire).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, wb, GL15.GL_STATIC_DRAW);
        if (aPos >= 0) {
            GL20.glEnableVertexAttribArray(aPos);
            GL20.glVertexAttribPointer(aPos, 3, GL11.GL_FLOAT, false, 0, 0L);
        }
        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    










    private static Quaternionf modelAnchorDelta(Vector3f camRight, Vector3f camUp, Vector3f camForward) {
        if (!ModelAnchor.fresh()) {
            return null;
        }
        Matrix4f captured = ModelAnchor.matrix();
        Matrix3f model = new Matrix3f();
        for (int column = 0; column < 3; column++) {
            Vector3f axis = captured.getColumn(column, new Vector3f());
            if (axis.lengthSquared() < 1.0E-8F) {
                return null;
            }
            model.setColumn(column, axis.normalize());
        }
        Quaternionf modelRotation = new Quaternionf().setFromNormalized(model);

        
        Matrix3f expected = new Matrix3f();
        expected.setRow(0, new Vector3f(camRight));
        expected.setRow(1, new Vector3f(camUp));
        expected.setRow(2, new Vector3f(-camForward.x, -camForward.y, -camForward.z));
        Quaternionf expectedRotation = new Quaternionf().setFromNormalized(expected);

        Quaternionf deltaCamera = new Quaternionf(modelRotation)
                .mul(new Quaternionf(expectedRotation).conjugate());
        float angle = Math.abs(deltaCamera.angle());
        if (angle > Math.PI) {
            angle = (float) (Math.PI * 2.0D - angle);
        }
        long now = System.nanoTime();
        boolean probe = now - lastAnchorProbeNanos > 2_000_000_000L;
        if (probe) {
            lastAnchorProbeNanos = now;
        }
        if (angle > MODEL_ANCHOR_LIMIT) {
            if (probe) {
                MachProbe.event("model_anchor", String.format("delta=%.1f deg ignored",
                        Math.toDegrees(angle)));
            }
            return null;
        }
        if (probe) {
            MachProbe.event("model_anchor", String.format("delta=%.1f deg applied",
                    Math.toDegrees(angle)));
        }
        
        return new Quaternionf(expectedRotation).conjugate()
                .mul(deltaCamera)
                .mul(expectedRotation);
    }

    private static Vec3 rotateVec(Vec3 vector, Quaternionf rotation) {
        Vector3f v = new Vector3f((float) vector.x, (float) vector.y, (float) vector.z);
        v.rotate(rotation);
        return new Vec3(v.x, v.y, v.z);
    }

    








    private static float worldLight(Minecraft mc, LocalPlayer player) {
        if (mc.level == null || player == null) {
            return 1.0F;
        }
        net.minecraft.core.BlockPos pos = player.blockPosition();
        net.minecraft.world.level.dimension.DimensionType type = mc.level.dimensionType();
        int block = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
        int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
        float skyBrightness = mc.level.getSkyDarken(1.0F);
        float skyTerm = net.minecraft.client.renderer.LightTexture.getBrightness(type, sky)
                * (skyBrightness * 0.95F + 0.05F)
                * (0.65F * skyBrightness + 0.35F);
        float blockTerm = net.minecraft.client.renderer.LightTexture.getBrightness(type, block) * 1.35F;
        return Math.max(0.0F, Math.min(1.0F, (blockTerm + skyTerm) / 1.15F));
    }

    private static void destroyBodyDepth() {
        if (bodyDepthFbo != -1) {
            GL30.glDeleteFramebuffers(bodyDepthFbo);
            bodyDepthFbo = -1;
        }
        if (bodyDepthTex != -1) {
            GL11.glDeleteTextures(bodyDepthTex);
            bodyDepthTex = -1;
        }
        bodyDepthWidth = 0;
        bodyDepthHeight = 0;
    }

    











    private static boolean ensureBodyDepthTarget(int width, int height) {
        if (bodyDepthFbo != -1 && bodyDepthWidth == width && bodyDepthHeight == height) {
            return true;
        }
        destroyBodyDepth();
        bodyDepthWidth = width;
        bodyDepthHeight = height;
        bodyDepthTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, bodyDepthTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        bodyDepthFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bodyDepthFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, bodyDepthTex, 0);
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            destroyBodyDepth();
            bodyDepthError = "target incomplete " + status;
            return false;
        }
        return true;
    }

    













    public static void capturePilotDepth(Minecraft mc, float partial) {
        try {
            pilotCaptureCalls++;
            if (Stage3Sequence.isBurning() && Stage3Sequence.modelWireProgress(partial) < 0.0F) {
                pilotSkipReason = "overdrive";
                
                
                
                
                pilotDepthReady = false;
                pilotDepthStampMs = 0L;
                return;
            }
            int[] viewport = new int[4];
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            int width = viewport[2] > 0 ? viewport[2] : mc.getWindow().getWidth();
            int height = viewport[3] > 0 ? viewport[3] : mc.getWindow().getHeight();
            if (width <= 0 || height <= 0) {
                pilotDepthReady = false;
                pilotSkipReason = "viewport";
                return;
            }
            if (!ensureBodyDepthTarget(width, height)) {
                pilotDepthReady = false;
                pilotSkipReason = "target";
                return;
            }
            bodyDepthScreenW = width;
            bodyDepthScreenH = height;
            int drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            if (drawFbo < 0 || drawFbo == bodyDepthFbo) {
                pilotDepthReady = false;
                pilotSkipReason = "drawFbo=" + drawFbo;
                return;
            }
            int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, drawFbo);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, bodyDepthFbo);
                
                
                while (GL11.glGetError() != GL11.GL_NO_ERROR) {
                    
                }
                GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height,
                        GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
                int blitError = GL11.glGetError();
                if (blitError != GL11.GL_NO_ERROR) {
                    pilotDepthReady = false;
                    bodyDepthError = "blit failed " + blitError;
                    pilotSkipReason = "blit" + blitError;
                    return;
                }
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
            }

            org.joml.Matrix4f projection = RenderSystem.getProjectionMatrix();
            float m22 = projection.m22();
            float m32 = projection.m32();
            boolean nearSeen = false;
            
            double expectedEyeDistance = Double.NaN;
            
            
            
            int probeX = width / 2;
            int probeY = height / 2;
            boolean eyeOnScreen = false;
            try {
                net.minecraft.world.phys.Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
                net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(partial);
                expectedEyeDistance = cameraPos.distanceTo(eye);
                org.joml.Matrix3f inverseView =
                        new org.joml.Matrix3f(RenderSystem.getInverseViewRotationMatrix());
                org.joml.Vector3f forward =
                        inverseView.transform(new org.joml.Vector3f(0.0F, 0.0F, -1.0F));
                org.joml.Vector3f camUp =
                        inverseView.transform(new org.joml.Vector3f(0.0F, 1.0F, 0.0F));
                org.joml.Vector3f camRight =
                        inverseView.transform(new org.joml.Vector3f(1.0F, 0.0F, 0.0F));
                net.minecraft.world.phys.Vec3 rel = eye.subtract(cameraPos);
                float alongForward = (float) (rel.x * forward.x + rel.y * forward.y + rel.z * forward.z);
                if (alongForward > 0.2F) {
                    org.joml.Vector4f clip = projection.transform(new org.joml.Vector4f(
                            (float) (rel.x * camRight.x + rel.y * camRight.y + rel.z * camRight.z),
                            (float) (rel.x * camUp.x + rel.y * camUp.y + rel.z * camUp.z),
                            -alongForward, 1.0F), new org.joml.Vector4f());
                    if (clip.w > 1.0e-4F) {
                        float ndcX = clip.x / clip.w;
                        float ndcY = clip.y / clip.w;
                        if (Math.abs(ndcX) < 1.1F && Math.abs(ndcY) < 1.1F) {
                            probeX = (int) ((ndcX * 0.5F + 0.5F) * width);
                            probeY = (int) ((ndcY * 0.5F + 0.5F) * height);
                            eyeOnScreen = true;
                        }
                    }
                }
            } catch (Throwable ignored) {
                eyeOnScreen = false;
            }
            pilotDepthBestDistance = Double.NaN;
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, bodyDepthFbo);
            try {
                java.nio.FloatBuffer pixel = BufferUtils.createFloatBuffer(1);
                int span = eyeOnScreen ? 3 : 2;
                int stepX = Math.max(1, width / 64);
                int stepY = Math.max(1, height / 64);
                for (int row = -span; row <= span && !nearSeen; row++) {
                    for (int column = -span; column <= span && !nearSeen; column++) {
                        int x = Math.max(0, Math.min(width - 1, probeX + column * stepX));
                        int y = Math.max(0, Math.min(height - 1, probeY + row * stepY));
                        pixel.clear();
                        GL11.glReadPixels(x, y, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, pixel);
                        float sample = pixel.get(0);
                        if (sample >= 0.99999F) {
                            continue;
                        }
                        float zNdc = sample * 2.0F - 1.0F;
                        float denominator = zNdc + m22;
                        if (Math.abs(denominator) < 1.0e-6F) {
                            continue;
                        }
                        double distance = m32 / denominator;
                        if (Double.isNaN(pilotDepthBestDistance) || Math.abs(distance - expectedEyeDistance)
                                < Math.abs(pilotDepthBestDistance - expectedEyeDistance)) {
                            pilotDepthBestDistance = distance;
                        }
                        if (Double.isNaN(expectedEyeDistance)) {
                            nearSeen = distance > 0.3D && distance < 16.0D;
                        } else {
                            
                            
                            
                            
                            nearSeen = distance > 0.3D && Math.abs(distance - expectedEyeDistance) < 3.0D;
                        }
                    }
                }
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            }
            if (nearSeen) {
                pilotDepthStampMs = System.currentTimeMillis();
            }
            pilotDepthReady = nearSeen;
            pilotSkipReason = "validated";
            long now = System.currentTimeMillis();
            if (now - pilotDepthProbeMs > 2000L) {
                pilotDepthProbeMs = now;
                MachProbe.event("pilot_depth_probe", String.format(java.util.Locale.ROOT,
                        "calls=%d skip=%s near=%s eyeDist=%s best=%s cam=%s drawFbo=%d size=%dx%d m22=%.4f m32=%.4f err=%s",
                        pilotCaptureCalls, pilotSkipReason, nearSeen,
                        Double.isNaN(expectedEyeDistance) ? "na" : String.format(java.util.Locale.ROOT, "%.2f", expectedEyeDistance),
                        Double.isNaN(pilotDepthBestDistance) ? "na" : String.format(java.util.Locale.ROOT, "%.2f", pilotDepthBestDistance),
                        Minecraft.getInstance().options == null ? "?" : Minecraft.getInstance().options.getCameraType(),
                        drawFbo, width, height, m22, m32,
                        bodyDepthError.isEmpty() ? "-" : bodyDepthError));
            }
            if (now - bodyDepthLogMs > 15000L) {
                bodyDepthLogMs = now;
                MachProbe.event("pilot_depth", (nearSeen ? "on" : "empty") + " " + width + "x" + height
                        + (bodyDepthError.isEmpty() ? "" : " err=" + bodyDepthError));
            }
        } catch (Throwable t) {
            bodyDepthError = String.valueOf(t);
            pilotDepthReady = false;
        }
    }

    




    public static int peekPilotDepth() {
        if (bodyDepthTex <= 0) {
            return -1;
        }
        if (pilotDepthReady || System.currentTimeMillis() - pilotDepthStampMs < 250L) {
            return bodyDepthTex;
        }
        return -1;
    }

    
    public static int pilotDepthWidth() {
        return bodyDepthScreenW > 0 ? bodyDepthScreenW : bodyDepthWidth;
    }

    public static int pilotDepthHeight() {
        return bodyDepthScreenH > 0 ? bodyDepthScreenH : bodyDepthHeight;
    }

    
    public static int takePilotDepth() {
        int id = -1;
        if (bodyDepthTex > 0) {
            if (pilotDepthReady) {
                id = bodyDepthTex;
            } else if (System.currentTimeMillis() - pilotDepthStampMs < 250L) {
                
                
                
                id = bodyDepthTex;
            }
        }
        pilotDepthReady = false;
        return id;
    }

    




    private static int writeShellDepth(Vec3 camPos, Vec3 origin, Vec3 axis, Vec3 right, Vec3 up,
                                       float scale, boolean clearFirst, Vector3f camForward,
                                       Vector3f camUp, Vector3f camRight) {
        if (gearDepthProgram <= 0 || bodyDepthFbo == -1) {
            return -1;
        }
        int width = bodyDepthWidth;
        int height = bodyDepthHeight;
        if (width <= 0 || height <= 0) {
            return -1;
        }
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        java.nio.ByteBuffer previousColorMask = BufferUtils.createByteBuffer(4);
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, previousColorMask);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        try {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bodyDepthFbo);
            GL11.glViewport(0, 0, width, height);
            if (clearFirst) {
                GL11.glDepthMask(true);
                GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            }
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glColorMask(false, false, false, false);
            GL11.glDisable(GL11.GL_BLEND);
            GL20.glUseProgram(gearDepthProgram);
            GL20.glUniform1f(gearScale, scale);
            GL20.glUniform3f(gearCamPos, (float) camPos.x, (float) camPos.y, (float) camPos.z);
            GL20.glUniform3f(gearCamRight, (float) camRight.x, (float) camRight.y, (float) camRight.z);
            GL20.glUniform3f(gearCamUp, (float) camUp.x, (float) camUp.y, (float) camUp.z);
            GL20.glUniform3f(gearCamForward, (float) camForward.x, (float) camForward.y,
                    (float) camForward.z);
            GL20.glUniform3f(gearOrigin, (float) origin.x, (float) origin.y, (float) origin.z);
            GL20.glUniform3f(gearRight, (float) right.x, (float) right.y, (float) right.z);
            GL20.glUniform3f(gearUp, (float) up.x, (float) up.y, (float) up.z);
            GL20.glUniform3f(gearAxis, (float) axis.x, (float) axis.y, (float) axis.z);
            gearProjBuffer.clear();
            RenderSystem.getProjectionMatrix().get(gearProjBuffer);
            GL20.glUniformMatrix4fv(gearProj, false, gearProjBuffer);
            GL30.glBindVertexArray(thrusterVaoSolid);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, thrusterSolidVerts);
        } catch (Throwable t) {
            return -1;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFbo);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL11.glColorMask(previousColorMask.get(0) != 0, previousColorMask.get(1) != 0,
                    previousColorMask.get(2) != 0, previousColorMask.get(3) != 0);
            GL11.glDepthMask(depthMask);
            GL11.glDepthFunc(depthFunc);
            if (depthTest) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            } else {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            if (blend) {
                GL11.glEnable(GL11.GL_BLEND);
            } else {
                GL11.glDisable(GL11.GL_BLEND);
            }
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
        }
        return bodyDepthTex;
    }

    private static void drawThruster(Vec3 camPos, Vec3 origin, Vec3 axis, Vec3 right, Vec3 up,
                                     Vector3f camForward, Vector3f camUp, Vector3f camRight, double time,
                                     float worldLight, Vec3 bodyA, Vec3 bodyB, Vec3 legA, Vec3 legB) {
        if (!EffectOffsets.visible("thruster") && !EffectEditMode.isEditing("thruster")) {
            return;
        }
        GL20.glUseProgram(thrusterProgram);
        RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight,
                thrCamRight, thrCamUp, thrCamFwd, thrTan, thrAspect, Minecraft.getInstance());
        GL20.glUniform3f(thrCamPos, (float) camPos.x, (float) camPos.y, (float) camPos.z);
        GL20.glUniform3f(thrOrigin, (float) origin.x, (float) origin.y, (float) origin.z);
        GL20.glUniform3f(thrRight, (float) right.x, (float) right.y, (float) right.z);
        GL20.glUniform3f(thrUp, (float) up.x, (float) up.y, (float) up.z);
        GL20.glUniform3f(thrAxis, (float) axis.x, (float) axis.y, (float) axis.z);
        GL20.glUniform1f(thrReveal, (float) reveal);
        GL20.glUniform1f(thrTime, (float) (time * 0.05D));
        GL20.glUniform1f(thrScale, (float) thrusterScale);
        GL20.glUniform1f(thrLight, worldLight);
        GL20.glUniform3f(thrTint, SceneTint.red(), SceneTint.green(), SceneTint.blue());
        GL20.glUniform3f(thrBodyA, (float) bodyA.x, (float) bodyA.y, (float) bodyA.z);
        GL20.glUniform3f(thrBodyB, (float) bodyB.x, (float) bodyB.y, (float) bodyB.z);
        GL20.glUniform3f(thrLegA, (float) legA.x, (float) legA.y, (float) legA.z);
        GL20.glUniform3f(thrLegB, (float) legB.x, (float) legB.y, (float) legB.z);
        thrProjBuffer.clear();
        RenderSystem.getProjectionMatrix().get(thrProjBuffer);
        GL20.glUniformMatrix4fv(thrProj, false, thrProjBuffer);
        
        Minecraft thrusterMc = Minecraft.getInstance();
        int viewWidth = Math.max(1, thrusterMc.getWindow().getWidth());
        int viewHeight = Math.max(1, thrusterMc.getWindow().getHeight());
        net.minecraft.client.renderer.texture.AbstractTexture jetpackTexture =
                thrusterMc.getTextureManager().getTexture(JETPACK_TEXTURE);
        int textureId = jetpackTexture.getId();
        if (textureId != jetpackTextureId) {
            jetpackTextureId = textureId;
            jetpackTexture.setFilter(false, false);
            MachProbe.event("jetpack_texture", "id=" + textureId);
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, jetpackTextureId);
        GL20.glUniform1i(thrTex, 0);
        GL20.glUniform1i(thrUseTex, thrusterMeshTextured ? 1 : 0);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, passSceneDepth > 0 ? passSceneDepth : 0);
        GL20.glUniform1i(thrDepthTex, 1);
        GL20.glUniform1i(thrUseDepth, passSceneDepth > 0 ? 1 : 0);
        GL20.glUniform2f(thrScreen, (float) bodyDepthScreenW, (float) bodyDepthScreenH);
        GL20.glUniform3f(thrLightDir, (float) passLightDir.x, (float) passLightDir.y,
                (float) passLightDir.z);
        GL20.glUniform3f(thrSkyDir, (float) passSkyDir.x, (float) passSkyDir.y, (float) passSkyDir.z);
        GL20.glUniform1f(thrMach, (float) passMach);

        
        
        
        
        
        sortThrusterTriangles(camPos, camForward, origin, axis, right, up, thrusterScale);

        
        
        
        
        

        
        if (reveal < 0.999D) {
            GL20.glUniform1i(thrWire, 1);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL30.glBindVertexArray(thrusterVaoWire);
            GL11.glDrawArrays(GL11.GL_LINES, 0, thrusterWireVerts);
        }
        
        GL20.glUniform1i(thrWire, 0);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL30.glBindVertexArray(thrusterVaoSolid);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, thrusterSolidVerts);

        GL30.glBindVertexArray(vao);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
    }

    










    private static void sortThrusterTriangles(Vec3 camPos, Vector3f camForward, Vec3 origin, Vec3 axis,
                                              Vec3 right, Vec3 up, double scale) {
        int triangles = thrusterTriangles;
        if (triangles <= 0) {
            return;
        }
        if (thrusterSortKeys.length != triangles) {
            thrusterSortKeys = new long[triangles];
        }
        for (int tri = 0; tri < triangles; tri++) {
            int base = tri * 36;
            double cx = (thrusterSolidCpu[base] + thrusterSolidCpu[base + 12] + thrusterSolidCpu[base + 24]) / 3.0D;
            double cy = (thrusterSolidCpu[base + 1] + thrusterSolidCpu[base + 13] + thrusterSolidCpu[base + 25]) / 3.0D;
            double cz = (thrusterSolidCpu[base + 2] + thrusterSolidCpu[base + 14] + thrusterSolidCpu[base + 26]) / 3.0D;
            double wx = origin.x + scale * (right.x * cx + up.x * cy + axis.x * cz);
            double wy = origin.y + scale * (right.y * cx + up.y * cy + axis.y * cz);
            double wz = origin.z + scale * (right.z * cx + up.z * cy + axis.z * cz);
            double depth = (wx - camPos.x) * camForward.x
                    + (wy - camPos.y) * camForward.y
                    + (wz - camPos.z) * camForward.z;
            int bits = Float.floatToIntBits((float) -depth);
            int sortable = bits ^ ((bits >> 31) | 0x80000000);
            thrusterSortKeys[tri] = ((long) sortable << 12) | tri;
        }
        java.util.Arrays.sort(thrusterSortKeys);
        thrusterSortBuffer.clear();
        for (int i = 0; i < triangles; i++) {
            int tri = (int) (thrusterSortKeys[i] & 0xFFF);
            int base = tri * 36;
            for (int k = 0; k < 36; k++) {
                thrusterSortBuffer.put(thrusterSolidCpu[base + k]);
            }
        }
        thrusterSortBuffer.flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, thrusterVboSolid);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, thrusterSortBuffer);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    private static String fmt(double value) {
        return String.format("%.2f", value);
    }

    private static int link(String vertex, String fragment) {
        int vs = compile(GL20.GL_VERTEX_SHADER, vertex);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, fragment);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
        }
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return program;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private static int location(int program, String name) {
        return GL20.glGetUniformLocation(program, name);
    }
}
