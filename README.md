# Caelestia Lite

Caelestia Lite is a ground-up, low-overhead Wayland shell inspired by the visual direction and feature set of [Caelestia Shell](https://github.com/caelestia-dots/shell). It is a native Rust client, not a Qt/Quickshell port.

## Current implementation

- Native Wayland client using `wayland-client` and `wlr-layer-shell`.
- Top panel rendered into Wayland shared-memory buffers.
- Event-driven rendering: no idle frame loop, no animation timer, no compositor polling.
- Application index built once from XDG `.desktop` entries; launcher supports typing, selection, and direct process launch.
- Workspace switching for Hyprland and Sway.
- Media transport via `playerctl`.
- Quick actions for Wi-Fi, Bluetooth and audio via `nmcli`, `bluetoothctl`, and `pactl`.
- Notification history/clear actions for Dunst.
- Basic persisted reduced-motion preference.

## Design constraints

- No Qt 6, Quickshell, QML, GTK, Electron, or embedded web runtime.
- No required OpenGL ES, OpenGL, or Vulkan renderer. The first backend is CPU-rendered ARGB shared memory, so it does not assume unsupported acceleration on legacy Radeon hardware.
- No idle polling or continuous redraw; redraws happen on compositor configure/input/buffer-release events.
- No process-per-widget architecture. System commands are spawned only after a user action.
- Application discovery runs once at startup; the launcher filters the in-memory index.
- Animation, blur, shadows and expensive transparency are intentionally excluded from the low-end profile.

## Build

Required: Rust stable, a Wayland compositor with `wlr-layer-shell-unstable-v1`, and Wayland development/runtime support.

```sh
cargo build --release
cargo test
cargo run --release
```

Optional system integrations: `playerctl`, `nmcli`, `bluetoothctl`, `pactl`, and `dunstctl`. They are invoked only when their corresponding controls are clicked.

## Controls

- Click **Apps**, type to filter, use Up/Down and Enter to launch, Escape to close.
- Click **Spaces** to switch Hyprland/Sway workspaces.
- **Media**, **Quick**, **Alerts**, and **Settings** open their respective control drawers.
- The shell does not replace a display manager, compositor, lock screen, notification daemon, or audio/network service.

## Roadmap

This is the first functional shell slice, not feature parity with Caelestia yet. Still planned: native D-Bus notification ownership, media metadata/artwork, output-aware multi-monitor surfaces, widget/IPC API, richer settings and workspace state, OSDs, dashboard/overview, and automated performance instrumentation.

## License and upstream

The original Caelestia Shell is GPL-3.0. This branch currently contains a clean-room implementation and feature references, not copied upstream source. Future upstream-derived code must retain its GPL-3.0 notices and be marked as modified.
