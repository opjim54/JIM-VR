package com.jimvr.xr

object Shaders {
    const val SCREEN_V = """#version 300 es
in vec2 aPos; out vec2 vP;
void main(){ vP = aPos*2.0; gl_Position = vec4(aPos*2.0, 0.0, 1.0); }"""

    private const val EQUIRECT = """
const float PI = 3.14159265;
vec2 equirect(vec3 d){ return vec2(atan(d.x, -d.z)/(2.0*PI)+0.5, asin(clamp(d.y,-1.0,1.0))/PI+0.5); }
"""

    // Animation modes for live GPU-animated 360 photorealistic environments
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

    /**
     * Equirectangular 360 panorama + real-time 60 FPS GPU atmospheric animations
     * (Aurora curtains, twinkling stars, falling snow, rain/thunder, water shimmer,
     * underwater caustics, floating lanterns, and dynamic Luxury Cinema Hall theater glow).
     */
    const val SKY_F = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o;
uniform sampler2D uEnv; uniform mat4 uHead; uniform vec4 uTan; uniform float uFade; uniform int uCamera; uniform vec2 uCamTan;
uniform mat4 uCamRel; uniform float uTime; uniform int uAnimMode; uniform float uCinemaGlow;
$EQUIRECT
float hash21(vec2 p){ p = fract(p*vec2(123.34, 456.21)); p += dot(p, p+45.32); return fract(p.x*p.y); }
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
    vec4 c = textureLod(uEnv, sampUv, 0.0);
    if(uCamera==2 && c.a<0.99){
      for(float l=4.0;l<11.5;l+=1.5){ vec4 s = textureLod(uEnv, uv, l); c += (1.0-c.a)*s*min(1.0,0.35+s.a); }
      c.rgb = mix(vec3(0.16,0.165,0.18), c.rgb/max(c.a,0.004), smoothstep(0.0,0.05,c.a));
    }
    vec3 col = c.rgb;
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
        vec2 cell = floor(uv * vec2(180.0, 90.0));
        vec2 f = fract(uv * vec2(180.0, 90.0)) - 0.5;
        float h = hash21(cell);
        if(h > 0.965){
          float tw = 0.45 + 0.55*sin(uTime*(2.5 + h*5.0) + h*30.0);
          float dotS = smoothstep(0.18, 0.02, length(f)) * tw * smoothstep(-0.1, 0.25, el);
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
        col += vec3(0.18, 0.78, 0.92) * caust * 0.22;
      } else if(uAnimMode==$ANIM_CINEMA){
        // Dynamic Luxury Cinema Hall screen-bounce glow + subtle ceiling ambient warmth
        float frontFacing = smoothstep(-0.2, 0.95, -d.z);
        float pulse = 0.75 + 0.25 * sin(uTime * 1.4) * sin(uTime * 0.63);
        float glow = frontFacing * (0.14 + 0.22 * uCinemaGlow) * pulse;
        col += vec3(0.35, 0.52, 0.88) * glow * smoothstep(-0.55, 0.45, el);
        // Subtle warm cinema aisle sconce breathing along side walls
        float sideWarm = (1.0 - abs(d.z)) * smoothstep(-0.4, 0.15, el) * (1.0 - smoothstep(0.15, 0.55, el));
        col += vec3(0.45, 0.18, 0.08) * sideWarm * (0.06 + 0.03*sin(uTime*0.9));
      } else if(uAnimMode==$ANIM_LANTERNS){
        vec2 p = vec2(uv.x*26.0 + sin(uTime*0.35 + uv.y*4.0)*0.25, uv.y*13.0 - uTime*0.28);
        vec2 id = floor(p); vec2 f = fract(p) - 0.5;
        float h = hash21(id);
        if(h > 0.72 && el > -0.05 && el < 0.75){
          float g = exp(-dot(f, f)*26.0) * (0.75 + 0.25*sin(uTime*3.0 + h*20.0));
          col += vec3(1.0, 0.64, 0.22) * g * 0.85;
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
      }
    }
    o = vec4(col*uFade, 1.0);
  }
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

    const val VIDEO_F = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vP; out vec4 o; uniform samplerExternalOES uTex; uniform mat4 uTexM;
void main(){ vec2 uv = (uTexM*vec4(vP*0.5+0.5,0.0,1.0)).xy; o = vec4(texture(uTex,uv).rgb,1.0); }"""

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

    /**
     * True 3D PBR-inspired Blinn-Phong Lit Mesh Shader for JIM-VR Real 3D VR Games
     * (3D Katana Sword, 3D Flying Cubes, Sliced Halves, Bombs, Sky Lanterns, Space Ships, Rings, Arrows).
     */
    const val MESH_V = """#version 300 es
in vec3 aPos;
in vec3 aNorm;
out vec3 vNormal;
out vec3 vWorldPos;
uniform mat4 uModel;
uniform mat4 uViewProj;
void main(){
  vec4 wp = uModel * vec4(aPos, 1.0);
  vWorldPos = wp.xyz;
  vNormal = normalize(mat3(uModel) * aNorm);
  gl_Position = uViewProj * wp;
}"""

    const val MESH_F = """#version 300 es
precision highp float;
in vec3 vNormal;
in vec3 vWorldPos;
out vec4 o;
uniform vec4 uColor;
uniform vec3 uEye;
uniform float uMetallic;
uniform float uEmissive;
void main(){
  vec3 N = normalize(vNormal);
  vec3 V = normalize(uEye - vWorldPos);
  vec3 L1 = normalize(vec3(0.45, 0.85, 0.55));
  vec3 L2 = normalize(vec3(-0.6, 0.35, -0.5));
  float diff1 = max(dot(N, L1), 0.0);
  float diff2 = max(dot(N, L2), 0.0) * 0.45;
  vec3 H = normalize(L1 + V);
  float specPow = mix(24.0, 96.0, uMetallic);
  float spec = pow(max(dot(N, H), 0.0), specPow) * mix(0.35, 1.25, uMetallic);
  float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.42;
  vec3 amb = uColor.rgb * 0.28;
  vec3 lit = amb + uColor.rgb * (diff1 * 0.85 + diff2) + vec3(1.0, 0.96, 0.90) * spec + uColor.rgb * rim;
  vec3 finalCol = mix(lit, uColor.rgb * 1.45 + vec3(0.25), uEmissive);
  o = vec4(finalCol, uColor.a);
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
  vec2 dx=dFdx(uv), dy=dFdy(uv); vec4 s=vec4(0.0);
  s+=texture(uTex,(uTexM*vec4(clamp(uv+dx*0.125+dy*0.375,0.0,1.0),0.0,1.0)).xy);
  s+=texture(uTex,(uTexM*vec4(clamp(uv-dx*0.125-dy*0.375,0.0,1.0),0.0,1.0)).xy);
  s+=texture(uTex,(uTexM*vec4(clamp(uv+dx*0.375-dy*0.125,0.0,1.0),0.0,1.0)).xy);
  s+=texture(uTex,(uTexM*vec4(clamp(uv-dx*0.375+dy*0.125,0.0,1.0),0.0,1.0)).xy);
  return vec4(s.rgb*0.25,1.0);"""
        else "return texture(uTex, vec2(uv.x,1.0-uv.y), -0.6);"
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
    g = mix(vec3(l),g,1.15)*0.48 + 0.065;
    g /= 1.0+1.6*max(dot(g,vec3(0.3,0.59,0.11))-0.26,0.0);
    g = mix(g, uColor.rgb, uColor.a);
    float wdt = max(0.0038, aa*1.25); float rim = smoothstep(-wdt,-wdt*0.2,d);
    float nyv = vP.y/b.y;
    g += rim*(0.10+0.32*nyv*nyv+0.10*smoothstep(0.0,1.0,nyv));
    g += 0.035*nyv;
    c = vec4(g, 0.93);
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

    const val LENS_F = """#version 300 es
precision highp float;
in vec3 vUv; out vec4 o; uniform sampler2D uTex;
void main(){
  vec2 uv = clamp(vUv.xy,0.001,0.999);
  vec2 t = vec2((uv.x+vUv.z)*0.5,uv.y);
  vec2 dx = dFdx(t)*0.25, dy = dFdy(t)*0.25;
  vec3 c = texture(uTex,t+dx+dy).rgb+texture(uTex,t-dx-dy).rgb+texture(uTex,t+dx-dy).rgb+texture(uTex,t-dx+dy).rgb;
  o = vec4(c*0.25,1.0);
}"""
}
