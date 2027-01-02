# 05 — Visual Reference Analysis & JIM-VR Original Design System Specification

**Analysis Date:** 2027-01-02  
**Visual Inspection Method:** Every reference image below was directly opened and visually inspected (via `read_file` for local reference media and live browser screenshots for Meta/Apple official documentation).

---

## 1. Visually Inspected Reference Catalog

| Source & Inspected Asset | What Was Visually Observed | Why It Works | JIM-VR Original Adaptation |
|---|---|---|---|
| **Meta Horizon OS Windows (`developers.meta.com/vr/design/windows/`)** | Rounded slate panels on dark `#1c232e` void; centered white **Control Bar** pill below window with drag dots + icons; 4 subtle outer **edge drag bars**; 4 crisp curved white **corner resize brackets**; 3-window inward-angled arc with unified bottom **Display Bar** | Instant discoverability of move/resize/theater/pin without cluttering window content | JIM-VR floating window bottom Control Bar + hover corner resize brackets + Single/Dual/Triple/Stacked Window Manager |
| **Meta Hand Interaction (`.../hands-interaction-types/`)** | Translucent hand silhouette; crisp **white circular ring reticle** + tile border outline for ray select; **soft white radial proximity halo** blooming on dark surface under index finger for direct poke | Communicates exact depth and selection target before click fires | JIM-VR cursor ring filling smoothly during dwell/pinch + proximity glow on direct poke + crisp audio click |
| **Apple visionOS Windows (`developer.apple.com/.../windows`)** | Generous corner radius (~28dp), smoky neutral frosted glass over sunlit room, crisp hairline top specular rim, soft ambient shadow behind card, white vibrant typography, floating centered horizontal drag bar + circular close dot below | Effortless calm, high figure-ground clarity, tactile depth | JIM-VR **Aurora-Obsidian Glass** panels (single-pass mipmap blur in GLES 3.0; layered translucent cards with top specular highlight & subtle elevation in Compose) |
| **Batash VR (`reference-projects/Batash-VR/media/{banner,menu,places}.jpg`)** | Curved dark glass `Jayga` Places grid & categorized `Aro` drawer (`Kaj/Dekha/Phone`) over real 360° Milky Way & wooden sunlit room; vibrant 7-icon bottom dock; floating clock card on left; moonlit Bangladeshi river Kopa scene with sky lanterns & `Jotil!` feedback | Warm, accessible, culturally resonant for Bangla/English users; instantly scannable even for first-time VR Box owners | Clean categorized App/Places drawers, floating clock/status ornament, full **English ↔ বাংলা** UI + rich moonlit river **Kopa Katana** rebuilt cleanly in JIM-VR Arcade |
| **Loomis VR (`reference-projects/Loomis-VR/assets/readme/{vr-apps-grid,pc-stream-beach,pc-tab-sunset,demo-window,demo-windows,demo-lake}.jpg`)** | Real photorealistic 360° lupine meadow & rocky ocean beach backdrops; left vertical dark glass pill rail with glowing circular active indicator; top compact floating status pill (`1:12 pm · 95% · 36°C · Finding room`); crisp rounded streaming desktop window with bottom control ornament (`×`, apps, cinema, rotate, drag pill, `-`/`+`); compact 4-icon palm menu pill; glowing fingertip dots | Eliminates heavy borders & chrome; puts the photorealistic environment and user's content front and center | Compact top **Telemetry Status Pill** (Time · Battery · Temp °C · Tracking Mode), left vertical spatial rail + bottom quick dock, palm-triggered 4-action radial/pill menu, clean bottom window ornament |
| **HyperXR (`reference-projects/HyperXR/docs/images/ocean_preview.jpg`)** | 4-mood real-time GLSL animated ocean (blue day, golden sunset specular path, starry night moonlight, overcast rain storm with streaks) | Proves real-time procedural shaders elevate static skyboxes into living, breathing environments | Combine **26 real photorealistic 360° equirectangular panoramas** with **real-time GLES 3.00 animated environmental layers** (ocean waves, falling snow, rain streaks, lightning, aurora curtains, fireplace embers, underwater bubbles, rotating cosmic dust) |

---

## 2. Original JIM-VR Visual Identity & Design Token System

To guarantee JIM-VR looks unmistakably **original** (never a clone of Meta, Apple, Batash, HyperMagic, or generic AI templates):

### A. Brand Aesthetic Thesis: **"Optic Obsidian & Astral Glass"**
Grounded in precision optical lenses and serene nocturnal spatial computing — deep atmospheric obsidian surfaces illuminated by calibrated cyan-ice optical refraction and warm amber cinema accents, letting photorealistic 360° worlds breathe behind every floating panel.

### B. Color Palette (Named Tokens)
- `ObsidianVoid` (`#070B12`) — Deep spatial backdrop canvas (high OLED contrast, reduced VR glare).
- `GlassSlate` (`#111827` @ `76%–86%` alpha) — Primary frosted spatial panel fill with adaptive luminance protection.
- `ElevatedGlass` (`#1A2438` @ `82%` alpha) — Interactive cards, dock capsules, and hover-lifted surfaces.
- `OpticCyan` (`#38BDF8`) — Signature brand refraction accent (primary focus rings, active tracking indicator, gaze reticle fill, primary CTAs).
- `PrismIndigo` (`#6366F1`) — Secondary spatial depth accent (VR optics gradients, spatial badges, creative studio highlights).
- `CinemaAmber` (`#F59E0B`) — Warm hospitality accent reserved for Cinema Theater lighting, Fireplace/Sunset warmth, XP/Achievements, and thermal/warning indicators.
- `SignalEmerald` (`#10B981`) — Ready/Connected/6DoF/Calibrated confirmation state.
- `SpecularRim` (`#FFFFFF` @ `18%` top → `6%` bottom) — Directional top-lit hairline glass edge border.
- `TextPrimary` (`#F8FAFC`), `TextSecondary` (`#CBD5E1`), `TextMuted` (`#94A3B8`) — Crisp WCAG AAA/AA contrast across dark glass and bright 360° skies.

### C. Typography Pairing (Open-Licensed, Full Bangla + Latin Coverage)
- **Display & Numeric Telemetry:** `Space Grotesk` (Latin titles & brand lockups) paired automatically with **`Hind Siliguri` Bold/Medium** whenever Bangla script is active so Bengali headlines NEVER fall back to mismatched system fonts!
- **Body, Menus, Dialogs & User Manual:** **`Hind Siliguri`** (unified Regular/Medium/Bold coverage for both English and বাংলা with clean conjunct rendering, generous `1.45×` line height to prevent Bangla matra/sub-script clipping).
- **Optical / Performance Telemetry:** `JetBrains Mono` (FPS, ms frame time, IPD mm, °C temperature, LAN IP/PIN).

### D. Signature Brand Element — Original **JIM-VR** Logo & Icon
- **Visual Symbol:** A precision-engineered **Dual-Optic Horizon Prism** — two subtly intersecting stereoscopic optical lens arcs forming an abstract **"J / Infinity Visor"** silhouette cradling a luminous cyan spatial focal star inside a deep obsidian squircle with top-down specular glass rim.
- **Deliverables Stored in Repo:**
  - Editable master vector sources in `branding/` (`jimvr_logo_master.svg`, `jimvr_wordmark.svg`, `jimvr_monochrome.svg`)
  - Android Adaptive Launcher Icons (`mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`, vector foreground + background + monochrome) + crisp multi-density PNG exports (`mdpi` through `xxxhdpi`)
  - Dedicated animated Launch / Splash Screen identity displaying the new JIM-VR Optic Prism mark.
