# 03 — Meta Quest & Horizon OS Complete Experience Analysis

**Research Date:** 2027-01-02  
**Verified Official Sources Inspected Visually via Browser:**
- `https://developers.meta.com/vr/design/windows/`
- `https://developers.meta.com/vr/design/multi-window-layouts/`
- `https://developers.meta.com/vr/design/hands-gesture-design/`
- `https://developers.meta.com/vr/design/hands-interaction-types/`
- `https://www.meta.com/help/quest/133727602066940/` (Navigator UX)
- `https://www.meta.com/help/quest/172903867975450/` (Horizon OS Release Notes v2.6 – v2.10)

---

## 1. Horizon OS Navigator & System Shell Evolution (v2.6 – v2.10)

Meta replaced its legacy horizontal Universal Menu bar with **Navigator**, a calm, unified spatial dashboard that cold-boots straight into an organized workspace without Horizon Feed clutter:

- **Top Status Bar → Quick Controls:** Compact floating pill displaying Time, Battery, Wi-Fi, Bluetooth, and Tracking state. Selecting it opens Quick Controls: Volume, Brightness, Wi-Fi, Bluetooth, Mic mute, **VR / Passthrough toggle**, Window Manager, and Settings.
- **Bottom System Bar:** Anchors high-frequency entry points — **Search**, **App Library**, and **Notifications** — with the active immersive app's title and **Close** pill positioned cleanly right above it.
- **App Library Organization:** Grid/List views, category filters, Recently Used, Favorites/Pins, long-press drag reordering, and drag-onto-app **folder creation**.
- **Global Display Scaling (`v2.7`):** System-wide UI scaling presets (`Small`, `Medium`, `Large`, `Extra Large`) for comfort across different vision preferences.
- **Instant Hide/Show Windows:** Double-tap shortcut hides/restores the active window workspace immediately without losing app state.

---

## 2. Spatial Window Architecture & Multi-Window Manager (`v2.9`)

Direct inspection of `developers.meta.com/vr/design/windows/` and `multi-window-layouts/` revealed four crisp spatial affordances:

1. **Display Bar (Multi-Window Group Handle):** One centered horizontal white pill beneath a 3-panel layout moves all grouped windows together as a single curved arc.
2. **Control Bar (Per-Window Ornament):** A floating capsule (`border-radius: 9999px`) centered **below** each window — chosen deliberately for egocentric reach, handedness neutrality, and lower arm fatigue. Houses the app label, centered grab-handle dots, and compact icons (`Follow Me`, `Theater View`, `Pin to Space`, `Close`).
3. **Edge Handles & Curved Corner Resize Brackets:** Subtle glowing edge bars along all 4 sides for direct/ray dragging, plus 4 crisp white **curved corner brackets** appearing just outside corners on hover; dragging resizes symmetrically around the window center to minimize arm sweep.
4. **Window Manager (`v2.9`):** Dedicated workspace organizer supporting **Single**, **Dual**, **Triple side-by-side (angled inward around the viewer)**, and **Stacked** layouts (tapping a window's top edge cycles the stack), plus automatic **wall/surface snapping** when dragged near a surface.

---

## 3. Horizon OS Theater Mode (`v2.10`)

- Contextually triggered directly from any media window's **Control Bar → More options → Theater**.
- Expands playback onto a massive curved cinema-scale screen inside a darkened virtual theater while **automatically hiding all secondary multitasking windows** and casting subtle dynamic ambient light matching the playing video.
- Toggling Theater off seamlessly restores the previous multi-window spatial workspace.

---

## 4. Hand Tracking & Interaction Ergonomics

Verified from `hands-gesture-design/` and `hands-interaction-types/`:
- **Camera Visibility Rule:** Pinch and gesture poses must orient toward the camera without palm/finger self-occlusion — critical on single-rear-camera Android VR Box setups where users must be warned if the visor lid covers the lens.
- **Ray / Indirect Pinch (Primary Comfort Mode):** Circular white ring reticle at the hit point + bright highlight outline on the targeted card; pinch selects without requiring raised arms.
- **Direct Poke (Close-Range Controls / Keyboard):** Minimum **22 mm × 22 mm** hit target with **≥12 mm** separation; index finger only (avoid middle/ring/pinky); soft radial white proximity glow blooms under the fingertip to convey Z-distance before contact; touch-limiting prevents visual pass-through clipping.
- **Long Press & Distance Grab:** `0.5 s` hold delay (`0.25 s` cooldown); palm-up/pinch triggers system menu; magnetism + crisp audio click feedback compensate for zero physical haptics.

---

## 5. How JIM-VR Adapts Horizon OS Principles (Original Implementation)

JIM-VR never copies Meta logos, assets, or SDK binaries. Instead, JIM-VR independently engineers:
1. A clean **JIM-VR Universal Navigator** combining a top compact Status Pill (Time · Battery · Temp °C · Active Tracking Mode) with a bottom Spatial Dock (Home, App Library, Places, Arcade, Cinema, Phone Apps, Recording, User Manual, Quick Settings).
2. A full **Spatial Window Manager** with **Single, Dual, Triple, Stacked, Cinema, and Custom** layouts, bottom floating **Control Bar** (`Follow`, `Pin`, `Theater`, `Minimize`, `Maximize`, `Close`, grab pill), and hover-revealed **corner resize handles**.
3. **App Library Folders, Favorites, Recent Apps & Instant Search** usable with hand pinch, gaze dwell, touch, or gamepad.
4. **One-Tap Theater Mode** inside the new GLES 3.0 Cinema Renderer with reactive theater lighting.
