# Caelestia Lite

Caelestia Lite is a ground-up, low-overhead Wayland desktop shell inspired by the feature set and visual direction of Caelestia Shell (https://github.com/caelestia-dots/shell). It is a native Rust client, not a Qt/Quickshell port.

## Implemented

- Native Wayland client using wayland-client and wlr-layer-shell-unstable-v1.
- Top panel rendered into ARGB Wayland shared-memory buffers.
- Event-driven rendering: no idle frame loop, animation timer, or compositor polling.
- Application launcher with a one-time XDG .desktop index, live name filtering, selection, and launching.
- Workspace overview, open-window listing, and click-to-focus for Hyprland and Sway.
- Media transport through playerctl.
- Wi-Fi, Bluetooth, volume, and mute actions through nmcli, bluetoothctl, and pactl.
- Dunst notification-history restore and clear-all actions.
- Low-overhead profile view documenting the active rendering and feature constraints.

## Performance design

- No Qt 6, Quickshell, QML, GTK, Electron, or embedded web runtime.
- No required OpenGL ES, OpenGL, or Vulkan renderer. The first backend is CPU-rendered ARGB shared memory and does not assume GPU acceleration on legacy Radeon hardware.
- No continuous redraw. Frames are rendered on compositor configure, input, and buffer-release events.
- No process-per-widget architecture. System commands launch only after a user action.
- Application discovery runs once at startup; launcher filtering uses the in-memory index.
- Blur, shadows, animated transitions, and expensive transparency are intentionally excluded.
- Shared-memory buffers are reused and bounded.

This is a usable first shell implementation, but it is not yet full Caelestia feature parity. Native D-Bus notification ownership, media metadata/artwork, multi-monitor output management, OSDs, configurable widgets and shell IPC remain planned.

## Requirements

- Rust stable and Cargo.
- A Wayland compositor exposing wlr-layer-shell-unstable-v1 (for example, Hyprland or Sway).
- Wayland client development/runtime libraries supplied by the distribution.

Optional integrations: playerctl, nmcli, bluetoothctl, pactl, and dunstctl. Missing optional tools only disable their corresponding action.

## Install

    git clone --branch caelestia-lite-wayland https://github.com/legendjunior0/QStats.git
    cd QStats
    ./install.sh

The installer builds the optimized release binary and installs it under ~/.local/bin, together with an optional user service and desktop entry. It does not enable or start anything automatically.

### Start with the compositor

For Hyprland, add this to your config:

    exec-once = caelestia-lite

For Sway, add:

    exec_always --no-startup-id caelestia-lite

Alternatively, when the compositor exports WAYLAND_DISPLAY into the systemd user environment:

    systemctl --user daemon-reload
    systemctl --user enable --now caelestia-lite.service

Click Apps to open the launcher. Type to filter, use Up/Down and Enter to launch, and Escape to close. The panel buttons open Spaces, Media, Quick settings, Alerts, and Settings.

## Build and verify

    cargo fmt --all
    cargo test
    cargo build --release
    cargo clippy --all-targets -- -D warnings

GitHub Actions runs the same checks on pushes and pull requests to caelestia-lite-wayland.

## Upstream and license

The original Caelestia Shell is GPL-3.0. This branch currently contains a clean-room implementation and feature references, not copied upstream source. Any upstream-derived code added later must retain its GPL-3.0 notices and be clearly marked as modified.
