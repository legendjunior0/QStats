# Caelestia Lite

A ground-up, low-overhead Wayland shell inspired by the feature set and visual language of [Caelestia Shell](https://github.com/caelestia-dots/shell).

This branch intentionally replaces the Android QStats project tree with a separate Linux desktop-shell project. The `main` branch and other branches are unchanged.

## Hard constraints

- Rust core; C only for a measured, isolated low-level backend if needed.
- Wayland-native client; layer-shell surfaces for panel/launcher/OSD.
- No Qt 6, Quickshell, QML, GTK, Electron, or embedded web runtime.
- No mandatory Vulkan/OpenGL dependency. Prefer a small `wl_shm` renderer for the legacy AMD G-T48E/Radeon HD 6250 target; only enable a GPU backend after confirming real hardware acceleration.
- No idle polling or continuous redraw. Event-driven state and damage-only updates.
- Launcher must not block on disk scans, icon loading, subprocesses, or metadata.
- Feature modules are lazy and bounded in memory.

## Caelestia-inspired feature plan

Panel/status area, application launcher, overview/dashboard, quick settings, notifications, media controls, workspace indicators, OSDs, configurable widgets and shell IPC. The aim is to preserve useful shell behavior—not the original Qt/Quickshell implementation or its dependency graph.

## Build status

This branch is the clean native-shell bootstrap. It is not yet a complete replacement desktop shell. The next implementation steps are the Wayland connection/event loop, layer-shell surfaces, a damage-aware 2D renderer, then panel and launcher.

## Build

Install Rust and the system Wayland development packages, then:

```sh
cargo build --release
cargo run --release
```

The initial executable checks the Wayland session and prints the selected low-end profile; graphical surfaces are the next milestone.

## Hardware profile

Default low-end profile targets 4 GB RAM and legacy integrated graphics. It disables costly effects and prioritizes interaction latency over decorative animation. Temperature is not used as a performance proxy; actual frame/input latency and CPU/RAM measurements are.

## Upstream

Caelestia Shell is GPL-3.0. This branch currently contains a clean-room architecture/bootstrap and feature references, not copied upstream source. Any upstream code brought in later must retain its GPL-3.0 notices and be clearly marked as modified.
