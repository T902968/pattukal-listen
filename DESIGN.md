# Echo Music Design Guidelines

Echo Music follows a **custom, modern aesthetic** that blends some Material Design principles with unique, iOS-inspired patterns. 

This document is the definitive guide for designing and implementing UI in the Echo Music codebase. All new UI work and refactors must follow these custom principles rather than strictly adhering to Google's Material Design 3 spec.

---

## 1. Color System & Theming

We use a dynamic color system, but apply it in a custom way to achieve a unique look.

### Dynamic Color & Seed
*   **Dynamic First:** Colors must come from `MaterialTheme.colorScheme`. For devices running Android 12+, dynamic system colors are extracted. On older devices, the default theme seed `0xFFED5564` is used to generate the palette using `materialKolor`.
*   **Translucency:** A core part of the Echo Music look is translucent surfaces. For example, cards often use `surfaceVariant.copy(alpha = 0.3f)` rather than solid M3 container colors.

### Semantic Color Roles
Use the correct semantic color roles as defined by our theme:
*   **Primary (`primary` / `onPrimary`):** Used for the most prominent components across the app, active states, and filled buttons.
*   **Surface (`surface` / `onSurface`):** Backgrounds for the app and solid menus.
*   **Translucent Surfaces:** Custom translucent backgrounds (like `surfaceVariant.copy(alpha = 0.3f)`) are heavily used for cards, segmented buttons, and grouped lists to create a softer, layered aesthetic.

---

## 2. Liquid Glass System (Glassmorphism)

A signature part of Echo Music's design is the **Liquid Glass** effect, which provides high-quality blur, refraction, and translucency to navigation bars, headers, and media players.

### Core Implementation
The Liquid Glass effect is driven by a custom `Modifier.liquidGlass()` extension found in `GlassEffect.kt`. It utilizes a heavily customized RenderEffect pipeline (available on Android 12 / API 31+) over a recorded `Backdrop`.

```kotlin
// Basic Usage
Modifier.liquidGlass(
    config = LocalGlassEffectConfig.current,
    shape = RoundedCornerShape(24.dp),
    applyEdgeEffects = true // Set to false for full-screen surfaces
)
```

### Technical Details & Parameters

1. **Backdrop Resolution Scaling:** To maintain high performance, the glass surface records and processes its backdrop at a lower resolution (down to `33%`), relying on the blur to hide the upscaling. The `glassResolutionScale` function dynamically adjusts this based on the requested blur radius.
2. **API Requirements:** Glass requires Android 12 (`Build.VERSION_CODES.S`). Devices on older versions gracefully fall back to solid/standard transparency by checking `isGlassSupported()`.
3. **Lens Refraction (Edge Effects):** Small pills (like floating bottom bars) read as physical glass by applying edge effects. These include lens refraction (`lensHeight`, `lensAmount`), a specular highlight rim (`Highlight.Default`), and a drop shadow (`Shadow.Default`). **Note:** These are enabled via `applyEdgeEffects = true` and rely on `CornerBasedShape`s. (Using a non-corner-based shape throws `UnsupportedOperationException`).
4. **Full-Screen Blur Tuning:** For large surfaces like the full-screen player background, edge effects should be disabled (`applyEdgeEffects = false`) to avoid a stray band of light. Instead, they use a `PLAYER_BLUR_MULTIPLIER` (4x the standard pill blur) to match the deep-blurred material seen in Apple Music.

### Color and Vibrancy
*   **Vibrancy:** Configurable saturation multiplier (default `1.5x` saturation) applies directly via `colorControls` RenderEffect.
*   **Surface Tint:** Apple's glass is typically a light material on light content and dark on dark. If `surfaceTintColor` is unspecified, it defaults to `0xFFFAFAFA` for light mode and `0xFF121212` for dark mode, layered with a typical `surfaceOpacity` of `0.4f`.
*   **Flat Integration:** Action buttons (like FABs or overflow menus) placed on top of Liquid Glass surfaces must use flat elevations (`elevation = 0.dp`). M3 drop shadows interact poorly with translucent layers and will render as ugly dark blobs beneath the component.

---

## 3. Components in Detail

Do NOT strictly force Material 3 components if they break the app's custom aesthetic. Match the existing components found in the app.

### Buttons & Controls
*   **Segmented Controls:** We frequently use custom segmented buttons (e.g., Row with rounded buttons) rather than M3 standard tabs or segmented buttons.
*   **Rounded Shapes:** Elements heavily lean towards large corner radii (`RoundedCornerShape(24.dp)` or `CircleShape`), providing a friendlier, softer UI.
*   **Settings Groups:** We use a grouped-list style (similar to iOS Settings) by encapsulating lists within a `surfaceContainerHighest` card with `24.dp` corners, rather than separate pill cards.

### Cards & Surfaces
*   **Custom Cards:** Unlike standard M3 cards (which use solid `surfaceContainer` colors), Echo Music cards typically use:
    *   *Container:* `surfaceVariant.copy(alpha = 0.3f)`
    *   *Shape:* `RoundedCornerShape(24.dp)` or `28.dp`
    *   *Elevation:* 0.dp (flat, translucent look).
*   Grouped items within cards are a common pattern.

### Navigation & Headers
*   **Top App Bars:** We often use custom implementations or standard `TopAppBar` rather than `LargeTopAppBar`. Headers are sometimes manually placed over scrolling content with custom fade-in animations rather than using standard M3 `Scaffold` scroll behaviors.
*   **Bottom Navigation Bar:** Custom floating tab bars (`ui/component/floatingtabbar/`) are preferred over the standard M3 `NavigationBar`.

---

## 4. Typography & Iconography

*   **Typography:** Always use `MaterialTheme.typography` but respect the app's established font weights and sizes. Echo Music leans towards bold, expressive headers and softer, highly legible body text.
*   **Iconography:** We use a mix of Material Symbols/Icons Extended (`androidx.compose.material.material-icons-extended`) and custom SVG drawables. Check `scripts/compose_svg_drawable.py` and existing drawables before importing new vector assets to avoid duplication.

---

## 5. Extending the Design System

Before adding a brand new UI component, always check `ui/component/` to see if an existing one already implements our conventions.

**Key Rule:** When working on UI, **look at the existing screens** (like the original Listen Together or Settings screens) and copy their specific visual style, spacing, and modifier chains. Do NOT refactor existing screens to match standard Material 3 unless explicitly requested. Our custom aesthetic takes precedence over M3 guidelines.


## Ambient Mode Canvas

Ambient Mode may layer muted Canvas video artwork inside the existing album-art square. Keep the original square size, rounded clipping, and interaction surface unchanged; Canvas is a non-interactive visual layer above the normal album art and follows playback state. The existing glow background remains separate underneath the screen.


## Sliding Liquid-Glass Navigation
The bottom navigation is a medium-sized floating liquid-glass bar (`ui/component/floatingtabbar/`, ported from BitChord) with five tabs: Home, Explore, Podcasts, Library, Search. One lens-style selection pill slides between tabs. Pressing and holding a tab turns the pill into a bubble that follows the finger across the bar and selects the tab under it on release; a haptic tick marks each tab crossed. Sizing: 4dp pill inset, 24dp icons, 10sp labels, max width 520dp. The pill is plain (no lens) when glass is unsupported, on lite-performance mode, or below Android 13. Do not add a second selection indicator.

## Video Cinema Controls
The Watch Video dialog expands to the available full-screen window in either portrait or landscape orientation. Keep playback controls overlaid at the bottom of the video: a seek timeline, current/total time, play/pause, and ten-second backward/forward actions. These controls stay synchronized with Pattukal's existing audio player.


## Cinema Mode inline video stage

The first Cinema Mode stage is Video and fills the existing central artwork stage; it must not open as a floating bubble or dialog. The original artwork presentation remains available as the final stage. Video playback remains muted and synchronized to Pattukal's existing audio player, with seek and transport controls synchronized to that player. The stage adapts to portrait or landscape available space and uses a fit resize mode.


## Audio-only Podcasts

The Podcasts destination is a dedicated discovery and listening screen, separate from the YouTube Music Home feed. Use a compact typography-led header, search field, horizontally grouped language/topic filters, and flat translucent show/episode rows. Publisher artwork is preferred; when absent, draw a title-led square fallback in Compose using the app's active accent and a dark neutral base. Episode taps must pass the RSS enclosure URL and episode metadata into the existing Media3 player connection. Do not add a video surface or a second player for podcasts.


## Pattukal Recap

Recap is a full-screen story (`RecapScreen.kt`, `RecapSlides.kt`, `RecapShare.kt`): segmented progress at the top, tap right or left to move, hold to pause, an animated drifting gradient background, and one large statistic per page. Pages are built from a list, and a page with no data behind it is left out rather than filled with placeholders. Genres appear only when Last.fm tags exist and say so on the page. The last page is the playable top-11 grid. Share renders a card from the same real numbers. The name is always "Pattukal Recap"; never show other apps' names in this UI.

## Christmas startup and greetings

From 1 December to 6 January (India time) the startup screen is `CinematicIntroView`, a native Canvas view hosted by `PattukalStartupOverlay`: pure black, 3D extruded gold-and-red PATTUKAL, a Santa hat on the P, red beams, snow, sparks, a golden flare, dark trees with red lights. The opening is fixed choreography that then holds; the closing (glow, particle dissolve, contracting light, reveal) starts only after the app reports ready. Outside that window, or with reduce-motion on, the original letter loader runs. No text other than the logo may appear on it. `SeasonalGreetingHost` shows a one-time Happy Christmas card on 25 December and Happy New Year card from 00:00 on 1 January (IST), after the startup screen is gone.

## Vinyl Turntable player style

`PlayerBackgroundStyle.VINYL_TURNTABLE` is an optional Now Playing style (`VinylTurntable.kt`, `VinylSmokeBackground.kt`). In the artwork carousel the current song is drawn as a turntable: a black record (the shared `VinylDisc` from `Thumbnail.kt`, also used by the Edit Thumbnail disc) with the artwork as its label, a platter ring with strobe dots, a fixed glossy reflection and a tonearm. Behind it runs dark liquid smoke (an AGSL shader on Android 13+, drifting radial glows below that) in blue and cyan with purple and magenta highlights, fading to AMOLED black at the edges.

The record spins clockwise at 33 1/3 rpm only while the one existing player is playing, and eases to a stop when it pauses. The tonearm rests beside the platter when paused, swings onto the groove area when playing and moves towards the label as the real playback position advances; on a song change the new record slides in and the arm lowers again. Turning the record with a finger seeks the existing player (clockwise forwards, anticlockwise backwards, 20 s per turn for normal songs, longer for very long audio). A touch must start on the record and move around it, and nothing happens until it has travelled 8 degrees, so taps, double-taps and swipes that start elsewhere keep working. Swipes that start on the record turn it instead of changing song; swipe on the margin, or use next/previous. Rules for changes here: no second player and no audio code in these files, nothing that recomposes per frame (read animated values only in `graphicsLayer` or draw lambdas), no continuous blur, and everything stops while the player is collapsed.
