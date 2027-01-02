# 04 — Apple Vision Pro & visionOS Complete Analysis

**Research Date:** 2027-01-02  
**Verified Official Sources Inspected Visually via Browser:**
- `https://developer.apple.com/design/human-interface-guidelines/designing-for-visionos`
- `https://developer.apple.com/design/human-interface-guidelines/windows`
- `https://developer.apple.com/design/human-interface-guidelines/materials`
- `https://developer.apple.com/design/human-interface-guidelines/spatial-layout`
- `https://developer.apple.com/design/human-interface-guidelines/ornaments`
- `https://developer.apple.com/design/human-interface-guidelines/tab-bars`
- `https://developer.apple.com/design/human-interface-guidelines/buttons`
- `https://developer.apple.com/design/human-interface-guidelines/typography`
- `https://developer.apple.com/design/human-interface-guidelines/immersive-experiences`
- `https://www.apple.com/apple-vision-pro/` *(Note: hero marketing script timed out/blank; primary visual specs verified from Apple HIG photorealistic visionOS window/volume screenshots & diagrams)*

---

## 1. Glass Material, Lighting & Vibrancy Philosophy

1. **Adaptive Translucent Glass (No Harsh Solid-Black Boxes):** visionOS panels let the surrounding real room or 360° Environment softly refract and bleed through while dynamically clamping brightness so foreground text stays effortlessly readable even against bright sky or sunlight.
2. **Three Material Thickness Tiers:**
   - **Thin:** Interactive controls, chips, and hovered cards atop glass.
   - **Regular:** Structural regions (sidebars, navigation rails, grouped settings).
   - **Thick:** Deep recessed surfaces and floating modal sheets.
3. **Specular Edge Highlights & Depth Shadows:** A hairline top-lit bright rim (`~1px` specular sheen strongest along the top edge) paired with soft ambient depth shadows physically anchors panels in 3D space.
4. **Vibrancy Hierarchy:** Crisp pure white primary labels, softened translucent secondary subtitles, and muted tertiary captions — never raw colored neon text on dark mud.

---

## 2. Spatial Windows, Ornaments, Tab Bars & Typography

- **Window Geometry:** Generous rounded corners (`24–32 dp` equivalent), default aspect ratio `16:9` (`1280×720 pt`) placed comfortably at **`~1.5–2.0 m`** depth, with **Dynamic Scale** keeping apparent text legibility constant as windows are pushed farther or pulled closer.
- **Window Bar:** Minimalist centered horizontal grab handle + circular Close dot right beneath the window frame (Close dot swells gently into an `×` circle on hover/focus).
- **Ornaments:** Floating glass toolbars offset slightly forward along the Z-axis so navigation stays reachable while inner content scrolls cleanly underneath.
- **Vertical Leading Tab Bar:** Icons stacked vertically in a frosted capsule on the leading edge; expands/highlights cleanly on hover/selection without crowding window width.
- **Rounded Button Geometry:** Circular icon buttons and full capsule CTAs (minimum `44–52 pt` primary targets, **`≥60 pt` center-to-center spacing**, `≥16 pt` margin) prevent visual gaze distraction caused by sharp rectangle corners. High-contrast **white fill + dark glyph** unambiguously marks the active selected state.
- **Z-Axis Modal Recession:** When a modal dialog or sheet opens, parent content smoothly recedes along the Z-axis and dims slightly so attention locks immediately onto the active task.
- **Typography:** High-weight display titles, zero fuzzy drop shadows behind floating text, strict 2D legibility, and clear hierarchy.

---

## 3. Ergonomics, Immersion & Palm Menu

- **Indirect Gaze/Pointer + Subtle Pinch:** Keeps user hands relaxed at lap/chest height instead of forcing exhausting outstretched-arm poking.
- **Palm-Up System Gesture (visionOS 2+):** Looking at an open upward palm cleanly invokes Home View and Control Center.
- **Progressive Immersion Dial:** Smooth transitions between Passthrough / Shared Space and Full 360° Photorealistic Environments (`0%` → `100%` immersion fade) — never disorienting hard cuts.
- **Zero Head-Locked Windows by Default:** Primary panels stay gently anchored in space (`Recenter` brings them cleanly back in front of view) with explicit opt-in **Head-Follow** only when requested.

---

## 4. What JIM-VR Realistically Engineers for Android VR Box Hardware

| visionOS Concept | Realistic Android VR Box Engineering in JIM-VR |
|---|---|
| **Adaptive Frosted Glass** | Single-pass GLES 3.0 `textureLod` mipmap blur from active 360° environment/camera texture + luminance auto-darkening + directional top specular rim (zero extra blur pass, 60 FPS on mid-range Android!) + matching translucent elevated glass surfaces in 2D Compose Companion UI |
| **Generous Spacing & Rounded Targets** | `48–56 dp` minimum touch/gaze buttons, circular/capsule geometry, `≥12–16 dp` spacing so gaze dwell & mobile camera pinch never mis-tap adjacent controls |
| **Window Bar & Ornaments** | Floating bottom pill bar (`Grab Handle`, `Close`, `Pin/Follow`, `Theater`, `Distance -/+`) + subtle corner resize arcs + leading vertical pill rail |
| **Smooth Immersion Transitions** | Cross-faded 360° environment loading + smooth immersion dim (`0%–100%`) in Cinema & Passthrough |
| **Typography (No Proprietary SF Pro)** | Legally open **Space Grotesk** (display/numerals) + **Hind Siliguri** (crisp full Bangla + Latin body/headings) + **JetBrains Mono** (telemetry/FPS/IPD readouts) |
