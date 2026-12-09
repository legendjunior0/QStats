#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
BIN_DIR="$HOME/.local/bin"
APP_DIR="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
UNIT_DIR="${XDG_CONFIG_HOME:-$HOME/.config}/systemd/user"

if ! command -v cargo >/dev/null 2>&1; then
    printf 'Rust/Cargo is required. Install rustup first.\n' >&2
    exit 1
fi

printf 'Building optimized Caelestia Lite...\n'
cargo build --manifest-path "$ROOT/Cargo.toml" --release
install -Dm755 "$ROOT/target/release/caelestia-lite" "$BIN_DIR/caelestia-lite"
install -Dm644 "$ROOT/caelestia-lite.desktop" "$APP_DIR/caelestia-lite.desktop"
install -Dm644 "$ROOT/systemd/caelestia-lite.service" "$UNIT_DIR/caelestia-lite.service"

printf '\nInstalled binary: %s/caelestia-lite\n' "$BIN_DIR"
printf 'Installed user service: %s/caelestia-lite.service\n' "$UNIT_DIR"
printf '\nAdd one compositor startup line from examples/ to start it automatically.\n'
printf 'Or use: systemctl --user daemon-reload && systemctl --user enable --now caelestia-lite.service\n'
printf 'The service option requires the systemd user environment to contain WAYLAND_DISPLAY.\n'
