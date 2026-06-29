<p align="center">
  <img src="app_logo.png" alt="AniMate Logo" width="120" />
</p>

<h1 align="center">AniMate</h1>

<p align="center">
  A powerful Android drawing and illustration app with a modern ibis Paint-inspired floating UI.<br/>
  Built natively in Java with a high-performance C++ brush engine.
</p>

<p align="center">
  <a href="https://github.com/ZENINXOP/Animate/blob/main/LICENSE">
    <img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-brightgreen.svg" alt="Min SDK" />
  <img src="https://img.shields.io/badge/Java-Native-orange.svg" alt="Language" />
</p>

---

## Screenshots

<p align="center">
  <img src="screenshots/brush_browser.png" alt="Brush Browser" width="250" />
  &nbsp;&nbsp;
  <img src="screenshots/layer_panel.png" alt="Layer Panel" width="250" />
  &nbsp;&nbsp;
  <img src="screenshots/canvas_ui.png" alt="Canvas UI" width="250" />
</p>

---

## About

AniMate is a full-featured digital art application designed for artists, hobbyists, and animators. It provides a smooth, professional drawing experience on Android with a clean translucent floating-panel design — pill-shaped toolbars, animated card menus, and a modern dark theme that keeps focus on the canvas.

---

## Features

### Drawing & Painting
- **12+ Brush Types** — Pen, pencil, marker, airbrush, watercolor, oil paint, charcoal, and more
- **150+ Preset Brushes** — Ready-to-use brushes across 15 categories with full customization
- **Pressure Simulation** — Velocity-based size and opacity variation for natural strokes
- **Stroke Stabilizer** — Real-time smoothing for clean, controlled lines
- **Eraser Tool** — Full brush engine support with size and flow control
- **Fill Tool** — Bucket fill with tolerance and reference layer support
- **Text Tool** — Place and style text on canvas with transform controls
- **Shape Tool** — Draw rectangles, circles, lines, and custom shapes
- **Eyedropper** — Sample color from canvas with precision

### Layers
- **Multi-Layer System** — Up to 8 layers with independent opacity and visibility
- **Layer Locking** — Protect layers from accidental edits
- **Alpha Lock** — Draw only on existing pixels
- **Clipping Masks** — Clip layers to the one below
- **Layer Controls** — Merge, move up/down, invert, delete, and rename

### Color
- **HSV Color Wheel** — Full-spectrum hue/saturation/brightness picker
- **RGB Sliders** — Fine-tune individual channels
- **Palette Swatches** — 24 curated colors in a quick-access grid
- **Hex Input** — Enter exact color codes
- **Color Opacity** — Adjust alpha with slider or +/- buttons

### Canvas & Viewport
- **Pan & Zoom** — Two-finger gestures for smooth navigation
- **Rotate & Flip** — Canvas rotation and mirror/flip controls
- **Grid Overlay** — Square and isometric grid with adjustable spacing
- **Safe Area Guides** — Visual boundaries for composition

### Selection & Transform
- **Lasso Selection** — Free-form pixel selection
- **Move, Scale, Rotate** — Transform selected regions with handles
- **Cut, Copy, Paste** — Clipboard operations on selections
- **Invert & Remove Selection** — Selection management tools

### Ruler & Symmetry
- **Ruler Modes** — Straight, circle, curve, and parallel rulers
- **Symmetry Guides** — Mirror drawing with configurable axes

### History
- **Undo/Redo** — Up to 200 steps of history
- **State Management** — Full command-based history with re-render support

### Export
- **SVG Export** — Save vector-quality drawings
- **PNG Export** — High-resolution raster output

### UI/UX
- **ibis Paint-Style UI** — Floating pill-shaped toolbars with smooth card animations
- **Outside-Click Dismiss** — Tap canvas to close menus
- **Tool Highlight** — Active tool indicator in toolbox
- **Animated Menus** — Scale and fade transitions on all panels
- **Dark Theme** — Easy on the eyes for long drawing sessions

---

## Tech Stack

| Component | Technology |
|-----------|-----------|
| Language | Java (Android) |
| Native Engine | C++ (NDK + CMake) |
| Min SDK | 24 (Android 7.0) |
| Target SDK | 34 |
| UI | Material Design 3, ViewBinding |
| Rendering | Custom View + Canvas API |
| Brush Engine | Native C++ via JNI |

---

## Project Structure

```
Animate/
├── app/src/main/
│   ├── java/com/animate/
│   │   ├── engine/          # Core drawing engine
│   │   │   ├── DrawCanvas.java       # Main canvas view
│   │   │   ├── DrawRenderer.java     # Layer rendering pipeline
│   │   │   ├── HistoryManager.java   # Undo/redo system
│   │   │   ├── NativeBrushEngine.java # JNI bridge to C++
│   │   │   └── tools/                # All drawing tools
│   │   ├── model/           # Data models (Brush, Layer, Point, etc.)
│   │   ├── ui/              # Activities, adapters, bottom sheets
│   │   ├── utils/           # Helpers (color, math, animation)
│   │   └── io/              # File I/O (SVG export)
│   ├── cpp/                 # Native brush engine (C++)
│   ├── res/                 # Layouts, drawables, values
│   └── assets/
│       ├── brushes/         # 150+ brush preset JSONs
│       └── textures/        # Brush texture PNGs
├── LICENSE                  # Apache License 2.0
└── README.md
```

---

## Getting Started

### Prerequisites
- Android Studio Hedgehog (2023.1) or later
- Android SDK 34
- NDK and CMake (for native brush engine)

### Build & Run

```bash
git clone https://github.com/ZENINXOP/Animate.git
cd Animate
```

Open in Android Studio → Sync Gradle → Run on device or emulator.

> **Note:** The app includes a C++ native brush engine. Make sure CMake is installed via SDK Manager → SDK Tools → CMake.

---

## Contributing

Contributions are welcome! Feel free to open issues for bug reports or feature requests. For pull requests:

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## License

```
Copyright 2026 ZENIN

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

---

<p align="center">Built with passion for digital art</p>
