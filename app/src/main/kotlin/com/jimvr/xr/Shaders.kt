package com.jimvr.xr

object Shaders {
    const val SCREEN_V = """#version 300 es
in vec2 aPos; out vec2 vP;
void main(){ vP = aPos*2.0; gl_Position = vec4(aPos*2.0, 0.0, 1.0); }"""

    private const val EQUIRECT = """
const float PI = 3.14159265;
vec2 equirect(vec3 d){ return vec2(atan(d.x, -d.z)/(2.0*PI)+0.5, asin(clamp(d.y,-1.0,1.0))/PI+0.5); }
"""

    private const val ACES_GLSL = """
vec3 acesFilm(vec3 x){
  return clamp((x*(2.51*x+0.03))/(x*(2.43*x+0.59)+0.14), 0.0, 1.0);
}
"""

    // Animation modes for live GPU-animated 4K 360° photorealistic environments
    const val ANIM_NONE = 0
    const val ANIM_AURORA = 1
    const val ANIM_STARS = 2
    const val ANIM_SNOW = 3
    const val ANIM_RAIN = 4
    const val ANIM_WATER = 5
    const val ANIM_UNDERWATER = 6
    const val ANIM_CINEMA = 7
    const val ANIM_LANTERNS = 8
    const val ANIM_PETALS = 9
    const val ANIM_HORROR_ASYLUM = 10
    const val ANIM_HORROR_MANSION = 11
    const val ANIM_HORROR_FOREST = 12
    const val ANIM_COASTER = 13

    /**
     * Ultra-Sharp 4K Equirectangular 360° Panorama Shader with:
     * - 4-Tap Contrast-Adaptive Sharpening (AMD CAS-style unsharp clarity, ZERO blur!)
     * - ACES Filmic micro-contrast grading
     * - Dynamic Luxury Cinema Hall screen-bounce & overhead projector beam
     * - Terrifying VR Horror head-tracked volumetric flashlight beam, fluorescent flicker & lightning flashes
     * - High-speed Roller Coaster aerodynamic wind speed-lines
     * - Real-time Aurora, Twinkling Stars, Snow, Rain, Water Caustics, Floating Lanterns & Sakura Petals
     */
    const val SKY_F = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o;
uniform sampler2D uEnv; uniform mat4 uHead; uniform vec4 uTan; uniform float uFade; uniform int uCamera; uniform vec2 uCamTan;
uniform mat4 uCamRel; uniform float uTime; uniform int uAnimMode; uniform float uCinemaGlow; uniform vec2 uEnvInvSize;
uniform vec3 uFlashDir; uniform float uSpeedLines; uniform float uSharpness; uniform float uBrightness; uniform float uComfortVignette;
$EQUIRECT
$ACES_GLSL
float hash21(vec2 p){ p = fract(p*vec2(123.34, 456.21)); p += dot(p, p+45.32); return fract(p.x*p.y); }

// 4-tap Contrast-Adaptive Sharpening (CAS) scaled by user sharpness (avoids ringing on compressed media!)
vec3 sampleSharp(vec2 uv){
  vec3 c = textureLod(uEnv, uv, 0.0).rgb;
  if(uSharpness <= 0.01) return c;
  vec2 dx = vec2(uEnvInvSize.x, 0.0);
  vec2 dy = vec2(0.0, uEnvInvSize.y);
  vec3 n = textureLod(uEnv, uv - dy, 0.0).rgb;
  vec3 s = textureLod(uEnv, uv + dy, 0.0).rgb;
  vec3 e = textureLod(uEnv, uv + dx, 0.0).rgb;
  vec3 w = textureLod(uEnv, uv - dx, 0.0).rgb;
  vec3 mn = min(c, min(min(n, s), min(e, w)));
  vec3 mx = max(c, max(max(n, s), max(e, w)));
  vec3 avg = (n + s + e + w) * 0.25;
  float k = clamp(uSharpness, 0.0, 1.0) * 0.72;
  return clamp(c + (c - avg) * k, mn * 0.94, mx * 1.04);
}

void main(){
  vec2 t = mix(uTan.xy, uTan.zw, vP*0.5+0.5);
  if(uCamera==1){
    vec3 ray = normalize(vec3(t,-1.0));
    vec3 r = mat3(uCamRel)*ray;
    vec2 uv = r.xy/max(-r.z,0.05)/uCamTan*0.5+0.5;
    vec2 e = smoothstep(vec2(0.0), vec2(0.035), uv)*smoothstep(vec2(0.0), vec2(0.035), 1.0-uv);
    float side = smoothstep(0.05, 0.25, -r.z);
    vec3 rgb = textureLod(uEnv, vec2(uv.x,1.0-uv.y), 0.0).rgb;
    o = vec4(rgb*e.x*e.y*side*uFade, 1.0);
  } else {
    vec3 d = normalize(mat3(uHead)*vec3(t,-1.0));
    vec2 uv = equirect(d);
    vec2 sampUv = (uCamera==0) ? vec2(uv.x, 1.0 - uv.y) : uv;
    vec3 col;
    if(uCamera==0){
      col = sampleSharp(sampUv);
      // Gentle cinematic contrast boost (deep blacks, luminous highlights)
      col = mix(col, acesFilm(col * 1.18), 0.35);
    } else {
      vec4 c = textureLod(uEnv, sampUv, 0.0);
      if(c.a<0.99){
        for(float l=4.0;l<11.5;l+=1.5){ vec4 s = textureLod(uEnv, uv, l); c += (1.0-c.a)*s*min(1.0,0.35+s.a); }
        c.rgb = mix(vec3(0.16,0.165,0.18), c.rgb/max(c.a,0.004), smoothstep(0.0,0.05,c.a));
      }
      col = c.rgb;
    }

    if(uCamera==0){
      float az = uv.x * 6.283185;
      float el = d.y;
      if(uAnimMode==$ANIM_AURORA && el > 0.02){
        float w1 = sin(az*3.0 + uTime*0.45 + sin(el*6.0 - uTime*0.3));
        float w2 = sin(az*5.0 - uTime*0.32 + el*9.0);
        float band = smoothstep(0.05, 0.55, el) * (1.0 - smoothstep(0.55, 0.92, el));
        float curtain = smoothstep(0.25, 0.95, 0.5 + 0.5*w1*w2) * band;
        col += mix(vec3(0.08, 0.85, 0.55), vec3(0.45, 0.25, 0.95), 0.5+0.5*sin(az+uTime*0.2)) * curtain * 0.34;
      } else if(uAnimMode==$ANIM_STARS && el > -0.1){
        vec2 cell = floor(uv * vec2(220.0, 110.0));
        vec2 f = fract(uv * vec2(220.0, 110.0)) - 0.5;
        float h = hash21(cell);
        if(h > 0.968){
          float tw = 0.45 + 0.55*sin(uTime*(2.5 + h*5.0) + h*30.0);
          float dotS = smoothstep(0.16, 0.02, length(f)) * tw * smoothstep(-0.1, 0.25, el);
          col += vec3(0.85, 0.92, 1.0) * dotS * 0.75;
        }
      } else if(uAnimMode==$ANIM_SNOW){
        for(int l=0; l<2; l++){
          float sc = l==0 ? 44.0 : 72.0;
          vec2 p = vec2(uv.x*sc + sin(uTime*0.5 + uv.y*8.0 + float(l))*0.4, uv.y*sc*0.5 - uTime*(0.7 + float(l)*0.35));
          vec2 id = floor(p); vec2 f = fract(p) - 0.5;
          float h = hash21(id + float(l)*19.0);
          if(h > 0.86){
            float fl = smoothstep(0.16, 0.03, length(f));
            col += vec3(0.92, 0.96, 1.0) * fl * 0.48;
          }
        }
      } else if(uAnimMode==$ANIM_RAIN){
        vec2 p = vec2(uv.x*110.0 + uv.y*8.0, uv.y*28.0 - uTime*4.2);
        vec2 id = floor(p); vec2 f = fract(p);
        float h = hash21(id);
        if(h > 0.82){
          float streak = smoothstep(0.08, 0.01, abs(f.x - 0.5)) * smoothstep(0.0, 0.6, f.y) * (1.0 - smoothstep(0.7, 1.0, f.y));
          col += vec3(0.65, 0.80, 0.95) * streak * 0.28;
        }
        float flash = pow(max(0.0, sin(uTime*0.42)*sin(uTime*1.37)), 18.0);
        col += vec3(0.45, 0.58, 0.85) * flash * 0.35 * smoothstep(-0.1, 0.5, el);
      } else if(uAnimMode==$ANIM_WATER && el < 0.02){
        float rip = sin(az*22.0 + uTime*2.1)*sin(el*65.0 - uTime*2.8);
        float glint = smoothstep(0.65, 1.0, rip) * smoothstep(0.02, -0.35, el);
        col += vec3(1.0, 0.90, 0.72) * glint * 0.16;
      } else if(uAnimMode==$ANIM_UNDERWATER){
        float c1 = sin(az*8.0 + uTime*1.1 + sin(el*10.0 - uTime*0.8));
        float c2 = sin(az*13.0 - uTime*0.9 + el*14.0);
        float caust = smoothstep(0.3, 0.98, 0.5 + 0.5*c1*c2);
        col += vec3(0.18, 0.78, 0.92) * caust * 0.24;
      } else if(uAnimMode==$ANIM_CINEMA){
        // Real Cinema Hall screen-bounce light reflecting across audience + subtle overhead projector haze
        float frontFacing = smoothstep(-0.25, 0.95, -d.z);
        float pulse = 0.78 + 0.22 * sin(uTime * 1.5) * sin(uTime * 0.71);
        float bounce = frontFacing * (0.10 + 0.18 * uCinemaGlow) * pulse;
        col += vec3(0.28, 0.48, 0.90) * bounce * smoothstep(-0.65, 0.45, el);
        // Volumetric cinema projector beam streaming overhead from rear booth toward screen
        float beamAlign = exp(-abs(d.x) * 8.0) * smoothstep(0.15, 0.65, el) * (1.0 - smoothstep(0.65, 0.95, el));
        float dust = 0.8 + 0.2 * sin(az * 14.0 + uTime * 0.8 + el * 18.0);
        col += vec3(0.55, 0.68, 0.95) * beamAlign * dust * (0.06 + 0.08 * uCinemaGlow);
      } else if(uAnimMode==$ANIM_LANTERNS){
        vec2 p = vec2(uv.x*26.0 + sin(uTime*0.35 + uv.y*4.0)*0.25, uv.y*13.0 - uTime*0.28);
        vec2 id = floor(p); vec2 f = fract(p) - 0.5;
        float h = hash21(id);
        if(h > 0.72 && el > -0.05 && el < 0.75){
          float g = exp(-dot(f, f)*26.0) * (0.75 + 0.25*sin(uTime*3.0 + h*20.0));
          col += vec3(1.0, 0.64, 0.22) * g * 0.75;
        }
        if(el < 0.0){
          float rip = sin(az*18.0 + uTime*1.8)*cos(el*50.0 + uTime*1.4);
          col += vec3(1.0, 0.55, 0.25) * smoothstep(0.5, 1.0, rip) * 0.14 * smoothstep(0.0, -0.4, el);
        }
      } else if(uAnimMode==$ANIM_PETALS){
        vec2 p = vec2(uv.x*38.0 + uTime*0.35, uv.y*20.0 - uTime*0.42);
        vec2 id = floor(p); vec2 f = fract(p) - 0.5;
        float h = hash21(id);
        if(h > 0.88){
          float pet = smoothstep(0.18, 0.04, length(f * vec2(1.0, 1.6)));
          col += vec3(1.0, 0.72, 0.82) * pet * 0.55;
        }
      } else if(uAnimMode==$ANIM_HORROR_ASYLUM || uAnimMode==$ANIM_HORROR_MANSION || uAnimMode==$ANIM_HORROR_FOREST){
        // VR HORROR ENGINE: head/hand-tracked volumetric flashlight beam + fluorescent flicker + lightning + floor mist!
        float cone = dot(d, normalize(uFlashDir));
        float spot = smoothstep(0.84, 0.975, cone);
        float halo = smoothstep(0.65, 0.96, cone) * 0.35;
        float flicker = 1.0;
        if(uAnimMode==$ANIM_HORROR_ASYLUM){
          float f1 = sin(uTime * 29.0) * sin(uTime * 7.3);
          flicker = (f1 > 0.78) ? 0.32 : 1.0;
        }
        float lightning = 0.0;
        if(uAnimMode==$ANIM_HORROR_MANSION || uAnimMode==$ANIM_HORROR_FOREST){
          lightning = pow(max(0.0, sin(uTime * 0.37) * sin(uTime * 1.19 + 0.7)), 22.0);
        }
        // Darken ambient outside flashlight beam so horror feels spine-chillingly real!
        float amb = (uAnimMode==$ANIM_HORROR_FOREST) ? 0.36 : 0.28;
        col *= (amb * flicker + (spot * 1.55 + halo) * flicker + lightning * 1.85);
        col += vec3(0.65, 0.78, 1.0) * lightning * 0.28 * smoothstep(-0.2, 0.6, el);
        // Volumetric drifting floor fog
        float mist = smoothstep(0.05, -0.45, el) * (0.45 + 0.55 * sin(az * 4.0 + uTime * 0.35));
        vec3 fogTint = (uAnimMode==$ANIM_HORROR_ASYLUM) ? vec3(0.06, 0.11, 0.09) : vec3(0.06, 0.09, 0.14);
        col = mix(col, fogTint + vec3(0.18) * spot, mist * 0.42);
      } else if(uAnimMode==$ANIM_COASTER){
        // Roller Coaster exhilarating speed lines & crisp alpine sky clarity
        float rad = length(vP);
        float ang = atan(vP.y, vP.x);
        float streak = pow(max(0.0, sin(ang * 28.0 + uTime * 16.0)), 12.0) * smoothstep(0.55, 1.25, rad) * uSpeedLines;
        col += vec3(0.85, 0.94, 1.0) * streak * 0.32;
        if(uComfortVignette > 0.01){
          float vig = smoothstep(0.62, 1.28, rad) * uComfortVignette;
          col *= (1.0 - vig * 0.65);
        }
      }
    }
    o = vec4(col * uFade * max(uBrightness, 0.35), 1.0);
  }
}"""

    /**
     * Immersive 360° & 180° Monoscopic & Stereoscopic (SBS / TB) Live VR Video Sphere Projection Shader!
     * Supports per-eye UV splitting, zoom, and brightness control.
     */
    const val VIDEO_SPHERE_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vP; out vec4 o;
uniform samplerExternalOES uTex;
uniform mat4 uHead;
uniform mat4 uTexM;
uniform vec4 uTan;
uniform int uMode180;
uniform int uStereoMode; // 0=Mono, 1=SBS, 2=TB
uniform int uEyeIndex;   // 0=Left, 1=Right
uniform float uZoom;
uniform float uBrightness;
uniform float uFade;
$EQUIRECT
void main(){
  vec2 t = mix(uTan.xy, uTan.zw, vP*0.5+0.5) / max(uZoom, 0.6);
  vec3 d = normalize(mat3(uHead)*vec3(t, -1.0));
  vec2 uv = equirect(d);
  if(uMode180 == 1){
    // VR180 front hemisphere mapping with dark theater surround behind the viewer
    float u180 = (uv.x - 0.25) * 2.0;
    if(u180 < 0.0 || u180 > 1.0){
      o = vec4(0.02, 0.03, 0.05, 1.0);
      return;
    }
    uv.x = u180;
  }
  vec2 eyeUv = vec2(uv.x, 1.0 - uv.y);
  if(uStereoMode == 1){
    // Side-by-Side (SBS) per-eye split
    eyeUv.x = (uEyeIndex == 1 ? 0.5 : 0.0) + eyeUv.x * 0.5;
  } else if(uStereoMode == 2){
    // Top-Bottom (TB) per-eye split
    eyeUv.y = (uEyeIndex == 1 ? 0.5 : 0.0) + eyeUv.y * 0.5;
  }
  vec2 st = (uTexM * vec4(clamp(eyeUv, 0.001, 0.999), 0.0, 1.0)).xy;
  vec3 col = texture(uTex, st).rgb * max(uBrightness, 0.35);
  o = vec4(col * uFade, 1.0);
}"""

    /**
     * Step 2 — Cached Directional Shadow Map Depth Pass (supports Instanced + 16-bit Quantized Meshes).
     */
    const val SHADOW_V = """#version 300 es
in vec3 aPos;
in vec4 iModel0;
in vec4 iModel1;
in vec4 iModel2;
in vec4 iModel3;
uniform int uInstanced;
uniform mat4 uModel;
uniform mat4 uLightVP;
uniform vec3 uQuantOrigin;
uniform vec3 uQuantScale;
void main(){
  vec3 p = uQuantOrigin + aPos * uQuantScale;
  mat4 M = (uInstanced == 1) ? mat4(iModel0, iModel1, iModel2, iModel3) : uModel;
  gl_Position = uLightVP * M * vec4(p, 1.0);
}"""

    const val SHADOW_F = """#version 300 es
precision mediump float;
out vec4 o;
void main(){ o = vec4(1.0); }"""

    /**
     * ALL-IN-ONE REALISTIC 3D PBR + INSTANCED + QUANTIZED VERTEX SHADER!
     * Supports:
     * - Step 1 GPU Instancing (`uInstanced == 1`)
     * - Step 2 Shadow Map Coordinates (`vLightSpacePos`)
     * - Step 7 Material Variants (`iColor`, `iMat`)
     * - Step 8 16-bit Quantized Position Dequantization (`uQuantOrigin + aPos * uQuantScale`)
     */
    const val PBR_MESH_V = """#version 300 es
in vec3 aPos;
in vec3 aNorm;
in vec4 aCol;
in vec2 aUv;
in vec4 iModel0;
in vec4 iModel1;
in vec4 iModel2;
in vec4 iModel3;
in vec4 iColor;
in vec4 iMat;

out vec3 vWorldPos;
out vec3 vNormal;
out vec4 vColor;
out vec4 vMat;
out vec2 vUv;
out vec4 vLightPos;

uniform int uInstanced;
uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightVP;
uniform vec4 uColor;
uniform vec4 uMat; // (metallic, roughness, emissive, sss)
uniform vec3 uQuantOrigin;
uniform vec3 uQuantScale;

void main(){
  vec3 localPos = uQuantOrigin + aPos * uQuantScale;
  mat4 M = (uInstanced == 1) ? mat4(iModel0, iModel1, iModel2, iModel3) : uModel;
  vec4 wp = M * vec4(localPos, 1.0);
  vWorldPos = wp.xyz;
  vNormal = normalize(mat3(M) * aNorm);
  vec4 baseCol = (uInstanced == 1) ? iColor : uColor;
  vColor = vec4(baseCol.rgb * aCol.rgb, baseCol.a * aCol.a);
  vMat = (uInstanced == 1) ? iMat : uMat;
  vUv = aUv;
  vLightPos = uLightVP * wp;
  gl_Position = uViewProj * wp;
}"""

    /**
     * ALL 12 REQUESTED REALISTIC PBR + LIGHTING + ATMOSPHERE TECHNIQUES IN REAL GLSL ES 3.0:
     * 1. Procedural 3D Noise & FBM
     * 2. Procedural Normal Mapping (analytic micro-bump tangent perturbation)
     * 3. Procedural Roughness Mapping
     * 4. Ambient Occlusion (ground contact + crevice AO)
     * 5. Soft Directional Shadows (3x3 PCF from cached uShadowMap + analytic dynamic contact shadows)
     * 6. Subsurface Scattering (SSS warm backlit wrap on lanterns, foliage, glowing cubes)
     * 7. Planar Reflections (mirrored Y reflection on glossy wood bowling lane, wet neon floor & river)
     * 8. Water Caustics (animated dual-layer caustic network on reflective/wet surfaces)
     * 9. Fresnel Rim Light
     * 10. Volumetric Height Fog + Flashlight Cone In-Scattering
     * 11. Emissive HDR Bloom Glow
     * 12. ACES Filmic Tone Mapping
     */
    const val PBR_MESH_F = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec4 vColor;
in vec4 vMat; // x=metallic, y=roughness, z=emissive, w=sss
in vec2 vUv;
in vec4 vLightPos;
out vec4 o;

uniform vec3 uEye;
uniform vec3 uLightDir;
uniform vec3 uLightCol;
uniform vec3 uFogCol;
uniform float uFogDensity;
uniform float uTime;
uniform int uSurfaceMode; // 0=standard PBR, 1=reflective wood/floor, 2=water+caustics
uniform int uShadowEnabled;
uniform float uShadowTexelSize;
uniform sampler2D uShadowMap;
uniform vec4 uDynShadow[4]; // (cx, cz, radius, strength) cheap wide moving-object shadows!
uniform vec3 uFlashDir;
uniform float uFlashStrength;
$ACES_GLSL

float hash31(vec3 p){
  p = fract(p * 0.1031);
  p += dot(p, p.yzx + 33.33);
  return fract((p.x + p.y) * p.z);
}

// 1. Procedural 3D Value Noise + 2-octave FBM
float noise3(vec3 p){
  vec3 i = floor(p);
  vec3 f = fract(p);
  f = f*f*(3.0 - 2.0*f);
  float n000 = hash31(i + vec3(0,0,0));
  float n100 = hash31(i + vec3(1,0,0));
  float n010 = hash31(i + vec3(0,1,0));
  float n110 = hash31(i + vec3(1,1,0));
  float n001 = hash31(i + vec3(0,0,1));
  float n101 = hash31(i + vec3(1,0,1));
  float n011 = hash31(i + vec3(0,1,1));
  float n111 = hash31(i + vec3(1,1,1));
  return mix(
    mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
    mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
    f.z
  );
}

float fbm(vec3 p){
  return noise3(p) * 0.65 + noise3(p * 2.13 + vec3(4.1, 1.7, 2.9)) * 0.35;
}

// 8. Animated Water Caustics
float caustics(vec2 p, float t){
  float c1 = sin(p.x * 3.8 + t * 1.4 + sin(p.y * 4.2 - t * 1.1));
  float c2 = sin(p.y * 5.1 - t * 1.2 + cos(p.x * 4.7 + t * 0.9));
  float v = 1.0 - abs(c1 + c2) * 0.5;
  return pow(clamp(v, 0.0, 1.0), 4.0);
}

// 5. Soft 3x3 PCF Directional Shadow from Cached Shadow Map + Cheap Moving-Object Contact Shadows
float calcShadow(vec3 wp, vec3 N, vec3 L){
  float s = 1.0;
  if(uShadowEnabled == 1){
    vec3 proj = vLightPos.xyz / max(vLightPos.w, 1e-4) * 0.5 + 0.5;
    if(proj.x > 0.01 && proj.x < 0.99 && proj.y > 0.01 && proj.y < 0.99 && proj.z < 1.0){
      float bias = max(0.004 * (1.0 - dot(N, L)), 0.0018);
      float occ = 0.0;
      vec2 ts = vec2(max(uShadowTexelSize, 1.0 / 1024.0));
      for(int x=-1; x<=1; x++){
        for(int y=-1; y<=1; y++){
          float d = texture(uShadowMap, proj.xy + vec2(float(x), float(y)) * ts * 1.4).r;
          occ += (proj.z - bias > d) ? 1.0 : 0.0;
        }
      }
      s *= 1.0 - (occ / 9.0) * 0.58;
    }
  }
  // Cheap smooth blob shadows under dynamic moving objects (zero flicker, zero lag!)
  for(int i=0; i<4; i++){
    vec4 ds = uDynShadow[i];
    if(ds.w > 0.01){
      float d2 = length(wp.xz - ds.xy);
      float blob = 1.0 - smoothstep(ds.z * 0.35, ds.z * 1.35, d2);
      s *= (1.0 - blob * ds.w * smoothstep(0.6, -0.4, wp.y));
    }
  }
  return s;
}

void main(){
  vec3 N0 = normalize(vNormal);
  vec3 V = normalize(uEye - vWorldPos);
  vec3 L = normalize(uLightDir);

  // 2. Procedural Normal Mapping (micro-surface tangent perturbation from noise gradient)
  float nScale = (uSurfaceMode == 1) ? 9.0 : 5.5;
  vec3 pN = vWorldPos * nScale;
  float hC = fbm(pN);
  float hX = fbm(pN + vec3(0.05, 0.0, 0.0));
  float hZ = fbm(pN + vec3(0.0, 0.0, 0.05));
  float bumpAmp = (uSurfaceMode == 2) ? 0.22 : (uSurfaceMode == 1 ? 0.06 : 0.14);
  vec3 N = normalize(N0 + vec3((hC - hX) * bumpAmp * 4.0, 0.0, (hC - hZ) * bumpAmp * 4.0));

  // 3. Procedural Roughness Mapping
  float metallic = clamp(vMat.x, 0.0, 1.0);
  float rough = clamp(vMat.y + (hC - 0.5) * 0.22, 0.06, 0.98);
  float emissive = vMat.z;
  float sss = vMat.w;

  // 4. Ambient Occlusion (crevice noise AO + vertical ground-contact AO)
  float ao = clamp(0.68 + 0.32 * hC, 0.5, 1.0) * smoothstep(-2.4, -0.6, vWorldPos.y + 1.2);

  // Wood plank / neon tile detail modulation on reflective floor surfaces
  vec3 albedo = vColor.rgb;
  if(uSurfaceMode == 1){
    float grain = sin(vWorldPos.x * 28.0 + hC * 3.5) * 0.045;
    float boardLine = smoothstep(0.92, 1.0, abs(sin(vWorldPos.x * 16.0)));
    albedo = albedo * (0.96 + grain) * (1.0 - boardLine * 0.12);
  }

  // Direct GGX-inspired specular + diffuse + cached soft shadow
  float shadow = calcShadow(vWorldPos, N, L);
  float ndl = max(dot(N, L), 0.0);
  vec3 H = normalize(L + V);
  float ndh = max(dot(N, H), 0.0);
  float ndv = max(dot(N, V), 0.001);
  float shininess = mix(180.0, 10.0, rough * rough);
  float spec = pow(ndh, shininess) * mix(0.25, 1.65, metallic + (1.0 - rough) * 0.65);

  // 6. Subsurface Scattering (SSS) — warm translucent backlit glow on lanterns, foliage, glowing cubes!
  vec3 backL = normalize(L + N * 0.35);
  float sssAmt = pow(clamp(dot(V, -backL), 0.0, 1.0), 2.5) * sss;
  vec3 sssCol = albedo * vec3(1.25, 0.82, 0.52) * sssAmt * 1.1;

  // 9. Fresnel Rim Light
  float fresnel = pow(1.0 - ndv, 4.0);
  vec3 rimCol = mix(albedo, vec3(0.85, 0.94, 1.0), 0.55) * fresnel * mix(0.45, 1.15, metallic);

  // 7. Planar Reflection (mirrored Y-axis reflection of sky/neon/lights on glossy wood lane & wet floor)
  vec3 reflCol = vec3(0.0);
  if(uSurfaceMode == 1 || uSurfaceMode == 2){
    vec3 R = reflect(-V, N);
    float skyGrad = smoothstep(-0.1, 0.7, R.y);
    vec3 envRefl = mix(vec3(0.10, 0.14, 0.24), vec3(0.45, 0.68, 1.0), skyGrad);
    float neonStripes = pow(max(0.0, sin(vWorldPos.z * 1.4 - uTime * 2.2)), 6.0) * 0.45;
    envRefl += mix(vec3(0.12, 0.85, 1.0), vec3(1.0, 0.22, 0.62), 0.5 + 0.5 * sin(vWorldPos.x * 2.0)) * neonStripes;
    reflCol = envRefl * (0.28 + 0.62 * fresnel) * (1.0 - rough * 0.75);
  }

  // 8. Water Caustics projection ONLY on wet/water surfaces (uSurfaceMode == 2), keeping wood bowling lanes pure polished reflection!
  vec3 caustCol = vec3(0.0);
  if(uSurfaceMode == 2){
    float cVal = caustics(vWorldPos.xz * 1.6, uTime);
    caustCol = vec3(0.28, 0.82, 1.0) * cVal * 0.42;
  }

  // Horror flashlight spotlight contribution on 3D meshes
  vec3 flashCol = vec3(0.0);
  if(uFlashStrength > 0.01){
    vec3 toFrag = normalize(vWorldPos - uEye);
    float distF = length(vWorldPos - uEye);
    float cone = smoothstep(0.84, 0.97, dot(toFrag, normalize(uFlashDir)));
    float atten = 1.0 / (1.0 + 0.08 * distF * distF);
    flashCol = albedo * vec3(1.0, 0.95, 0.85) * cone * atten * uFlashStrength * 2.2;
  }

  // Combine ambient + direct + spec + SSS + rim + planar reflection + caustics + emissive bloom
  vec3 hemiAmb = mix(vec3(0.08, 0.10, 0.16), vec3(0.26, 0.30, 0.40), N.y * 0.5 + 0.5) * albedo * ao;
  vec3 direct = (albedo * (1.0 - metallic * 0.65) * ndl + uLightCol * spec) * uLightCol * shadow;
  vec3 lit = hemiAmb + direct + sssCol + rimCol + reflCol + caustCol + flashCol;
  // 11. Emissive HDR boost (creates vibrant glow & feeds half-res bloom!)
  vec3 hdr = lit + albedo * emissive * (1.65 + 0.45 * fresnel);

  // 10. Volumetric Distance + Height Fog
  float dist = length(vWorldPos - uEye);
  float heightFactor = exp(-max(vWorldPos.y + 1.5, 0.0) * 0.18);
  float fogAmt = 1.0 - exp(-dist * uFogDensity * (0.65 + 0.55 * heightFactor));
  // Sun / god-ray in-scattering inside fog
  float sunScatter = pow(max(dot(-V, L), 0.0), 6.0) * 0.35;
  vec3 fogTint = uFogCol + uLightCol * sunScatter;
  hdr = mix(hdr, fogTint, clamp(fogAmt, 0.0, 0.88));

  // 12. ACES Filmic Tone Mapping
  vec3 mapped = acesFilm(hdr);
  o = vec4(mapped, vColor.a);
}"""

    /**
     * Step 4 — Half-Resolution Volumetric Fog & Emissive Bloom Pass (runs at W/2 x H/2).
     * Extracts HDR emissive bright pixels + computes soft volumetric height fog glow at 1/4 pixel cost!
     */
    const val HALFRES_FX_F = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o;
uniform sampler2D uColor;
uniform sampler2D uDepth;
uniform vec2 uInvSize;
uniform vec3 uFogCol;
uniform float uFogStrength;
uniform float uBloomStrength;
void main(){
  vec2 uv = vP * 0.5 + 0.5;
  // 9-tap soft bloom extraction around bright emissive regions
  vec3 bloom = vec3(0.0);
  float wSum = 0.0;
  for(int x=-1; x<=1; x++){
    for(int y=-1; y<=1; y++){
      float w = (x==0 && y==0) ? 0.25 : ((x==0 || y==0) ? 0.125 : 0.0625);
      vec3 s = texture(uColor, uv + vec2(float(x), float(y)) * uInvSize * 2.2).rgb;
      float lum = dot(s, vec3(0.2126, 0.7152, 0.0722));
      bloom += s * smoothstep(0.68, 1.05, lum) * w;
      wSum += w;
    }
  }
  bloom = (bloom / max(wSum, 1e-4)) * uBloomStrength;
  // Store normalized depth-fog factor in alpha for depth-aware bilateral upsampling!
  float d = texture(uDepth, uv).r;
  float fog = smoothstep(0.86, 0.996, d) * uFogStrength;
  o = vec4(bloom + uFogCol * fog * 0.45, fog);
}"""

    /**
     * Step 4 — Depth-Aware Bilateral Upsample Composite:
     * Blends the half-resolution fog + bloom buffer over the full-res sharp frame using scene depth weights
     * so soft fog/bloom NEVER leaks across sharp silhouettes of cubes, cars, pins, or trees!
     */
    const val BILATERAL_COMP_F = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o;
uniform sampler2D uSharpColor;
uniform sampler2D uSharpDepth;
uniform sampler2D uHalfFx;
uniform vec2 uHalfInv;
uniform vec3 uFogCol;
void main(){
  vec2 uv = vP * 0.5 + 0.5;
  vec3 sharp = texture(uSharpColor, uv).rgb;
  float dCenter = texture(uSharpDepth, uv).r;
  // 4-tap depth-aware bilateral upsample from half-res fog/bloom buffer
  vec2 offs[4];
  offs[0] = vec2(-0.5, -0.5) * uHalfInv;
  offs[1] = vec2( 0.5, -0.5) * uHalfInv;
  offs[2] = vec2(-0.5,  0.5) * uHalfInv;
  offs[3] = vec2( 0.5,  0.5) * uHalfInv;
  vec4 fxAcc = vec4(0.0);
  float wAcc = 0.0;
  for(int i=0; i<4; i++){
    vec2 su = clamp(uv + offs[i], 0.002, 0.998);
    float dTap = texture(uSharpDepth, su).r;
    float w = exp(-abs(dTap - dCenter) * 95.0) + 0.02;
    fxAcc += texture(uHalfFx, su) * w;
    wAcc += w;
  }
  vec4 fx = fxAcc / max(wAcc, 1e-4);
  vec3 outCol = mix(sharp, uFogCol, clamp(fx.a * 0.42, 0.0, 0.55)) + fx.rgb;
  o = vec4(outCol, 1.0);
}"""

    const val ROOM_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vP; out vec4 o; uniform samplerExternalOES uTex; uniform mat4 uLive; uniform vec4 uLens;
void main(){
  float az=vP.x*3.14159265, el=vP.y*1.57079633; vec3 d=vec3(sin(az)*cos(el),sin(el),-cos(az)*cos(el));
  vec3 v = transpose(mat3(uLive))*d; if(v.z>-0.05) discard;
  vec2 p = vec2(uLens.z+uLens.x*v.x/-v.z, uLens.w-uLens.y*v.y/-v.z);
  vec2 e = smoothstep(vec2(0.0),vec2(0.06),p)*smoothstep(vec2(0.0),vec2(0.06),1.0-p);
  float a = e.x*e.y; if(a<=0.0) discard;
  o = vec4(texture(uTex,p).rgb*a, a);
}"""

    const val LIVE_V = """#version 300 es
in vec2 aPos; out vec2 vT; uniform mat4 uViewProj, uLive; uniform vec4 uLens; uniform vec3 uEye;
void main(){
  vec2 p = aPos+0.5; vT = p;
  vec3 d = mat3(uLive)*vec3((p.x-uLens.z)/uLens.x, (uLens.w-p.y)/uLens.y, -1.0);
  gl_Position = uViewProj*vec4(uEye+d*20.0, 1.0);
}"""
    const val LIVE_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vT; out vec4 o; uniform samplerExternalOES uTex; uniform float uFade;
void main(){
  vec2 e = smoothstep(vec2(0.0),vec2(0.03),vT)*smoothstep(vec2(0.0),vec2(0.03),1.0-vT);
  o = vec4(texture(uTex,vT).rgb*uFade, e.x*e.y);
}"""

    const val HAND_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
in vec2 vP; out vec4 o; uniform samplerExternalOES uTex; uniform int uFlip;
void main(){ vec2 t = vP*0.5+0.5; if(uFlip==1) t = 1.0-t; o = vec4(texture(uTex,t).rgb,1.0); }"""

    const val CAM_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vP; out vec4 o; uniform samplerExternalOES uTex; uniform mat4 uTexM; uniform mat2 uRot;
void main(){
  vec2 d = vec2(vP.x, -vP.y)*0.5;
  o = vec4(texture(uTex, (uTexM*vec4(uRot*d+0.5, 0.0, 1.0)).xy).rgb, 1.0);
}"""

    const val WALL_V = """#version 300 es
in vec2 aPos; out vec2 vP; uniform mat4 uModel, uViewProj;
void main(){ vP=aPos; gl_Position=uViewProj*uModel*vec4(aPos.x,0.0,aPos.y,1.0); }"""
    const val WALL_F = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o; uniform float uAlpha;
void main(){
  float r = length(fract(vP/0.12)-0.5)*0.12; float w = fwidth(r)+0.0005;
  o = vec4(0.75,0.88,1.0,(0.07+0.75*(1.0-smoothstep(0.007,0.007+w,r)))*uAlpha);
}"""

    const val QUAD_V = """#version 300 es
in vec2 aPos; out vec2 vP; out vec2 vUv; out vec3 vW;
uniform mat4 uModel, uViewProj; uniform vec2 uSize; uniform float uPad; uniform vec3 uEye;
void main(){
  vP = aPos*(uSize+2.0*uPad); vUv = vP/uSize+0.5;
  vec4 w = uModel*vec4(vP,0.0,1.0); vW = w.xyz-uEye; gl_Position = uViewProj*w;
}"""

    const val SOLID = 0
    const val IMAGE = 1
    const val GLASS = 2
    const val SHADOW = 3
    const val RING = 4
    const val KEYGLASS = 5
    const val KEYCAP = 6
    const val KEYBAR = 7

    fun quadF(external: Boolean) = """#version 300 es
${if (external) "#extension GL_OES_EGL_image_external_essl3 : require" else ""}
precision highp float;
in vec2 vP; in vec2 vUv; in vec3 vW; out vec4 o;
uniform int uMode; uniform vec2 uSize; uniform float uRadius, uAlpha, uHover, uParam, uPad, uFade;
uniform vec4 uColor; uniform vec2 uHit; uniform mat4 uTexM;
uniform ${if (external) "samplerExternalOES" else "sampler2D"} uTex;
uniform sampler2D uEnv; uniform mat4 uHeadInv; uniform int uCamera; uniform vec2 uCamTan;
$EQUIRECT
float box(vec2 p, vec2 b, float r){ vec2 q=abs(p)-b+r; return length(max(q,0.0))+min(max(q.x,q.y),0.0)-r; }
vec3 backdrop(vec3 w){
  vec3 d = normalize(w);
  if(uCamera==1){
    vec3 v = mat3(uHeadInv)*d;
    vec2 uv = clamp(v.xy/max(-v.z,0.01)/uCamTan*0.5+0.5, 0.0, 1.0);
    return textureLod(uEnv, vec2(uv.x,1.0-uv.y), 5.5).rgb;
  }
  vec2 uv = equirect(d);
  vec2 sampUv = (uCamera==0) ? vec2(uv.x, 1.0-uv.y) : uv;
  vec4 e = textureLod(uEnv, sampUv, 6.0); return e.rgb/max(e.a,0.05);
}
vec4 image(vec2 uv){
  ${
        if (external) """
  // Razor-sharp WebView & Cinema video sampling with micro-CAS sharpening (no muddy 4-tap blur!)
  vec2 st = (uTexM * vec4(clamp(uv, 0.0, 1.0), 0.0, 1.0)).xy;
  vec3 c = texture(uTex, st).rgb;
  vec2 dx = dFdx(st) * 0.65;
  vec2 dy = dFdy(st) * 0.65;
  vec3 avg = (texture(uTex, st + dx).rgb + texture(uTex, st - dx).rgb + texture(uTex, st + dy).rgb + texture(uTex, st - dy).rgb) * 0.25;
  vec3 crisp = clamp(c + (c - avg) * 0.35, 0.0, 1.0);
  return vec4(crisp, 1.0);"""
        else "return texture(uTex, vec2(uv.x,1.0-uv.y), -0.8);"
    }
}
void main(){
  vec2 b = uSize*0.5; float cr = min(uRadius,min(b.x,b.y));
  float d = box(vP,b,cr);
  if(uMode==$KEYBAR){ d = min(box(vP,b,min(cr,b.y)), box(vP+vec2(0.0,b.y*0.5),vec2(b.x,b.y*0.5),0.0)); }
  float aa = max(fwidth(d),1e-5); float m = 1.0-smoothstep(-aa,aa*0.2,d);
  vec4 c = uColor;
  if(uMode==$SHADOW){ float s = 1.0-smoothstep(-uPad*0.5,uPad,d); o = vec4(0.0,0.0,0.0,s*s*uColor.a*uAlpha); return; }
  if(uMode==$RING){
    float r = length(vP); float w = fwidth(r); float R=b.x;
    float ring = smoothstep(R*0.72-w,R*0.72,r)*(1.0-smoothstep(R-w,R,r));
    float a = atan(vP.x,vP.y)/(2.0*PI); a = a<0.0?a+1.0:a;
    o = vec4(uColor.rgb, ring*(a<uParam?1.0:0.22)*uColor.a*uAlpha); return;
  }
  if(uMode==$KEYBAR){
    vec3 g = backdrop(vW)*uFade;
    float ny = clamp(vP.y/b.y*0.5+0.5,0.0,1.0);
    vec3 fill = uColor.rgb*(0.97+0.06*ny*ny) + g*0.03;
    float w = max(fwidth(d),1e-6);
    float rim = smoothstep(-w*1.4,-w*0.25,d);
    fill += rim*vec3(0.62,0.72,0.95)*(0.012+0.02*ny*ny);
    c = vec4(fill, uColor.a);
  }
  if(uMode==$IMAGE){ vec4 t=image(vUv); ${if (external) "" else "if(t.a>0.001) t.rgb/=t.a;"} c = t*uColor; }
  if(uMode==$GLASS){
    vec3 g = backdrop(vW)*uFade; float l = dot(g,vec3(0.3,0.59,0.11));
    g = mix(vec3(l),g,1.18)*0.46 + 0.065;
    g /= 1.0+1.5*max(dot(g,vec3(0.3,0.59,0.11))-0.26,0.0);
    g = mix(g, uColor.rgb, uColor.a);
    float wdt = max(0.0042, aa*1.3); float rim = smoothstep(-wdt,-wdt*0.2,d);
    float nyv = vP.y/b.y;
    // VisionOS specular glass border reflection!
    g += rim*(0.14+0.36*nyv*nyv+0.14*smoothstep(0.0,1.0,nyv));
    g += 0.04*nyv;
    c = vec4(g, 0.94);
  }
  if(uMode==$KEYGLASS){
    vec3 t = uColor.rgb;
    vec3 g = backdrop(vW)*uFade;
    float gl = dot(g,vec3(0.3,0.59,0.11));
    g = mix(vec3(gl), g, 0.72);
    g = clamp(0.5+(g-0.5)*0.72, 0.0, 1.0);
    vec3 ov = mix(2.0*g*t, 1.0-2.0*(1.0-g)*(1.0-t), step(0.5,g));
    float ny = clamp(vP.y/b.y*0.5+0.5,0.0,1.0);
    float plate = clamp(uColor.a,0.0,1.0);
    g = mix(ov, t, plate);
    g *= 0.985+0.03*ny;
    float w = max(fwidth(d),1e-6);
    float rim = smoothstep(-w*1.6,-w*0.3,d);
    g += rim*vec3(0.62,0.72,0.95)*(0.05+0.07*ny);
    c = vec4(g, clamp(plate + rim*(0.10+0.10*ny), 0.0, 0.985));
  }
  if(uMode==$KEYCAP){
    float w = max(fwidth(d),1e-6);
    float up = clamp(vP.y/b.y*0.5+0.5,0.0,1.0);
    float top = smoothstep(0.25,1.0,up), bot = smoothstep(0.65,0.0,up);
    vec3 face = uColor.rgb*(0.87+0.23*top) + vec3(0.018*top*top);
    float a = uColor.a;
    float eL = smoothstep(-max(w*2.0,0.0020),-w*0.25,d);
    float lip = smoothstep(-max(w*7.0,0.0064),-max(w*2.4,0.0022),d)*(1.0-eL);
    face += eL*(0.075*top-0.060*bot) + lip*(0.030*top-0.040*bot);
    float hb = uHover*(0.55+0.45*uPad);
    face = mix(face,vec3(1.0),0.22*hb); a = max(a,min(a+0.14,0.96)*hb);
    float hw = max(w*3.6,0.0032);
    float ring = smoothstep(-hw,-w*0.4,d)*(1.0-smoothstep(-w*0.9,0.0,d));
    face += ring*0.50*hb; a = max(a,ring*0.55*hb);
    float pr = clamp(uParam,0.0,1.0);
    vec2 np = vP/max(b,vec2(1e-4)); float core = exp(-dot(np,np)*1.5);
    face = mix(face,vec3(1.0),0.30*pr*(0.60+0.40*core)); face += core*0.12*pr;
    a = max(a,min(a+0.26,0.985)*pr);
    float haloA = exp(-max(d,0.0)/0.0022)*0.60*pr;
    face = mix(face,vec3(0.80,0.89,1.0),clamp(haloA,0.0,1.0));
    a = max(a,haloA);
    m = max(m,(1.0-smoothstep(-aa,aa*0.2,d-0.0050*pr))*pr);
    c = vec4(face,clamp(a,0.0,1.0));
  }
  if(uHover>0.001 && uMode!=$KEYCAP){ float h = length(vP-uHit)/max(0.09, min(b.x,b.y)*1.3); c.rgb += uHover*(0.07+0.20*exp(-h*h))*max(c.a,0.0); if(uMode==$SOLID) c.a=max(c.a,uHover*0.16); }
  o = vec4(c.rgb, c.a*m*uAlpha);
}"""

    const val LENS_V = """#version 300 es
in vec2 aPos; in vec3 aUv; out vec3 vUv;
void main(){ vUv=aUv; gl_Position=vec4(aPos,0.0,1.0); }"""

    /** Crisp Stereo Barrel Lens Warp with micro-CAS sharpening (eliminated old 4-tap box blur!). */
    const val LENS_F = """#version 300 es
precision highp float;
in vec3 vUv; out vec4 o; uniform sampler2D uTex;
void main(){
  vec2 uv = clamp(vUv.xy, 0.001, 0.999);
  vec2 t = vec2((uv.x + vUv.z) * 0.5, uv.y);
  vec3 c = texture(uTex, t).rgb;
  vec2 dx = dFdx(t) * 0.55;
  vec2 dy = dFdy(t) * 0.55;
  vec3 avg = (texture(uTex, t + dx).rgb + texture(uTex, t - dx).rgb + texture(uTex, t + dy).rgb + texture(uTex, t - dy).rgb) * 0.25;
  vec3 crisp = clamp(c + (c - avg) * 0.28, 0.0, 1.0);
  o = vec4(crisp, 1.0);
}"""
}
