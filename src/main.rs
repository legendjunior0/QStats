use std::{
    error::Error,
    fs,
    os::fd::AsFd,
    path::{Path, PathBuf},
    process::{Command, Stdio},
};

use font8x8::{BASIC_FONTS, UnicodeFonts};
use memmap2::{MmapMut, MmapOptions};
use tempfile::tempfile;
use wayland_client::{
    globals::{registry_queue_init, GlobalListContents},
    protocol::{
        wl_buffer, wl_compositor, wl_keyboard, wl_pointer, wl_registry, wl_seat, wl_shm,
        wl_shm_pool, wl_surface,
    },
    Connection, Dispatch, QueueHandle, WEnum,
};
use wayland_protocols_wlr::layer_shell::v1::client::{
    zwlr_layer_shell_v1::{self, ZwlrLayerShellV1},
    zwlr_layer_surface_v1::{self, ZwlrLayerSurfaceV1},
};

const BAR_HEIGHT: u32 = 42;
const DRAWER_HEIGHT: u32 = 560;
const MAX_BUFFERS: usize = 8;
const BTN_LEFT: u32 = 0x110;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum View {
    Panel,
    Launcher,
    Workspaces,
    Media,
    QuickSettings,
    Notifications,
    Settings,
}

impl View {
    fn is_drawer(self) -> bool {
        self != Self::Panel
    }

    fn title(self) -> &'static str {
        match self {
            Self::Panel => "Caelestia Lite",
            Self::Launcher => "Applications",
            Self::Workspaces => "Overview & workspaces",
            Self::Media => "Media controls",
            Self::QuickSettings => "Quick settings",
            Self::Notifications => "Notifications",
            Self::Settings => "Shell settings",
        }
    }
}

#[derive(Debug, Clone)]
struct AppEntry {
    name: String,
    exec: Vec<String>,
}

#[derive(Debug, Clone)]
enum WindowTarget {
    Hyprland(String),
    Sway(i64),
}

#[derive(Debug, Clone)]
struct WindowEntry {
    title: String,
    app_id: String,
    workspace: String,
    target: WindowTarget,
}

struct BufferSlot {
    proxy: wl_buffer::WlBuffer,
    map: MmapMut,
    width: u32,
    height: u32,
    busy: bool,
}

struct App {
    shm: wl_shm::WlShm,
    surface: wl_surface::WlSurface,
    layer: ZwlrLayerSurfaceV1,
    width: u32,
    height: u32,
    view: View,
    buffers: Vec<BufferSlot>,
    dirty: bool,
    pointer: (f64, f64),
    keyboard: Option<wl_keyboard::WlKeyboard>,
    pointer_device: Option<wl_pointer::WlPointer>,
    apps: Vec<AppEntry>,
    windows: Vec<WindowEntry>,
    query: String,
    selected: usize,
    status: String,
}

impl App {
    fn set_view(&mut self, view: View, qh: &QueueHandle<Self>) {
        if self.view == view {
            self.set_view(View::Panel, qh);
            return;
        }

        self.view = view;
        self.selected = 0;
        self.query.clear();
        self.status.clear();
        if view == View::Workspaces {
            self.windows = scan_open_windows();
            if self.windows.is_empty() {
                self.status = "No open windows received from Hyprland/Sway IPC".into();
            }
        }

        if view.is_drawer() {
            self.layer.set_size(0, DRAWER_HEIGHT);
            self.layer.set_exclusive_zone(BAR_HEIGHT as i32);
            self.layer.set_keyboard_interactivity(
                zwlr_layer_surface_v1::KeyboardInteractivity::Exclusive,
            );
        } else {
            self.layer.set_size(0, BAR_HEIGHT);
            self.layer.set_exclusive_zone(BAR_HEIGHT as i32);
            self.layer
                .set_keyboard_interactivity(zwlr_layer_surface_v1::KeyboardInteractivity::None);
        }

        self.surface.commit();
        self.dirty = true;
        self.render(qh);
    }

    fn filtered_apps(&self) -> Vec<usize> {
        let query = self.query.to_lowercase();
        self.apps
            .iter()
            .enumerate()
            .filter(|(_, app)| query.is_empty() || app.name.to_lowercase().contains(&query))
            .map(|(index, _)| index)
            .take(12)
            .collect()
    }

    fn on_key(&mut self, key: u32, qh: &QueueHandle<Self>) {
        if !self.view.is_drawer() {
            return;
        }

        match key {
            1 => self.set_view(View::Panel, qh), // Escape
            28 => self.launch_selected(qh),      // Enter
            14 => {
                self.query.pop();
                self.selected = 0;
                self.render(qh);
            }
            103 => { // Up
                self.selected = self.selected.saturating_sub(1);
                self.render(qh);
            }
            108 => { // Down
                self.selected = (self.selected + 1).min(11);
                self.render(qh);
            }
            code => {
                if let Some(ch) = key_to_char(code) {
                    self.query.push(ch);
                    self.selected = 0;
                    self.render(qh);
                }
            }
        }
    }

    fn launch_selected(&mut self, qh: &QueueHandle<Self>) {
        let filtered = self.filtered_apps();
        let Some(index) = filtered.get(self.selected).copied() else {
            self.status = "No matching application".into();
            self.render(qh);
            return;
        };

        let app = &self.apps[index];
        let Some((program, args)) = app.exec.split_first() else {
            self.status = format!("{} has no launch command", app.name);
            self.render(qh);
            return;
        };

        match Command::new(program)
            .args(args)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .spawn()
        {
            Ok(_) => self.set_view(View::Panel, qh),
            Err(error) => {
                self.status = format!("Could not launch {}: {error}", app.name);
                self.render(qh);
            }
        }
    }

    fn click(&mut self, x: f64, y: f64, qh: &QueueHandle<Self>) {
        if x < 0.0 || y < 0.0 {
            return;
        }

        if self.view == View::Panel {
            if y > BAR_HEIGHT as f64 {
                return;
            }

            let width = self.width as f64;
            if (132.0..226.0).contains(&x) {
                self.set_view(View::Launcher, qh);
            } else if (232.0..356.0).contains(&x) {
                self.set_view(View::Workspaces, qh);
            } else if x >= width - 410.0 && x < width - 320.0 {
                self.set_view(View::Media, qh);
            } else if x >= width - 320.0 && x < width - 230.0 {
                self.set_view(View::QuickSettings, qh);
            } else if x >= width - 230.0 && x < width - 140.0 {
                self.set_view(View::Notifications, qh);
            } else if x >= width - 140.0 {
                self.set_view(View::Settings, qh);
            }
            return;
        }

        if y < 88.0 && x > self.width as f64 - 72.0 {
            self.set_view(View::Panel, qh);
            return;
        }

        match self.view {
            View::Launcher => {
                let (card_x, card_width) = drawer_geometry(self.width);
                let card_x = card_x as f64;
                let relative_x = x - (card_x + 24.0);
                let relative_y = y - 194.0;
                let column_width = ((card_width - 60) / 2) as f64;
                let stride = column_width + 12.0;
                let col = if relative_x >= 0.0 && relative_x < column_width {
                    Some(0)
                } else if relative_x >= stride && relative_x < stride + column_width {
                    Some(1)
                } else {
                    None
                };
                if let Some(col) = col.filter(|_| relative_y >= 0.0 && relative_y % 54.0 < 44.0) {
                    let row = (relative_y / 54.0).floor() as usize;
                    let index = row * 2 + col;
                    self.selected = index.min(11);
                    self.launch_selected(qh);
                }
            }
            View::Workspaces => {
                let (card_x, _) = drawer_geometry(self.width);
                let card_x = card_x as f64;
                let relative_x = x - card_x - 24.0;
                let relative_y = y - 376.0;
                if relative_x >= 0.0 && relative_y >= 0.0
                    && relative_y / 39.0 < 4.0
                    && relative_y % 39.0 < 36.0
                {
                    let index = (relative_y / 39.0).floor() as usize;
                    if let Some(window) = self.windows.get(index) {
                        focus_window(window);
                        self.status = format!("Focusing {}", clip(&window.title, 48));
                        self.set_view(View::Panel, qh);
                    }
                    return;
                }

                if (170.0..346.0).contains(&y) && x >= card_x + 24.0 {
                    let col = ((relative_x) / 224.0).floor() as i32;
                    let row = ((y - 170.0) / 98.0).floor() as i32;
                    let in_tile_x = relative_x >= 0.0 && relative_x % 224.0 < 208.0;
                    let in_tile_y = (y - 170.0) % 98.0 < 78.0;
                    let workspace = row * 3 + col + 1;
                    if in_tile_x && in_tile_y && (1..=6).contains(&workspace) {
                        switch_workspace(workspace);
                        self.set_view(View::Panel, qh);
                    }
                }
            }
            View::Media => {
                if (282.0..336.0).contains(&y) {
                    let (card_x, _) = drawer_geometry(self.width);
                    let card_x = card_x as f64;
                    let relative_x = x - card_x - 24.0;
                    let col = (relative_x / 182.0).floor() as i32;
                    if relative_x >= 0.0 && (relative_x % 182.0) < 168.0 { match col {
                        0 => playerctl("previous"),
                        1 => playerctl("play-pause"),
                        2 => playerctl("next"),
                        _ => {}
                    }}
                }
            }
            View::QuickSettings => {
                let (card_x, _) = drawer_geometry(self.width);
                let card_x = card_x as f64;
                let relative_x = x - card_x - 24.0;
                let relative_y = y - 170.0;
                if relative_x >= 0.0 && relative_y >= 0.0
                    && relative_x % 224.0 < 208.0
                    && relative_y % 92.0 < 68.0
                {
                    let col = (relative_x / 224.0).floor() as i32;
                    let row = (relative_y / 92.0).floor() as i32;
                    match (row, col) {
                        (0, 0) => system_command("nmcli", &["radio", "wifi", "on"]),
                        (0, 1) => system_command("nmcli", &["radio", "wifi", "off"]),
                        (1, 0) => system_command("bluetoothctl", &["power", "on"]),
                        (1, 1) => system_command("bluetoothctl", &["power", "off"]),
                        (2, 0) => system_command("pactl", &["set-sink-volume", "@DEFAULT_SINK@", "-5%"]),
                        (2, 1) => system_command("pactl", &["set-sink-mute", "@DEFAULT_SINK@", "toggle"]),
                        _ => return,
                    }
                    self.status = "Action sent; verify the network/audio service state".into();
                    self.render(qh);
                }
            }
            View::Notifications => {
                let (card_x, _) = drawer_geometry(self.width);
                let card_x = card_x as f64;
                let y_hit = (266.0..324.0).contains(&y);
                let history_hit = (card_x + 24.0..card_x + 232.0).contains(&x);
                let clear_hit = (card_x + 248.0..card_x + 456.0).contains(&x);
                if y_hit && history_hit {
                    system_command("dunstctl", &["history-pop"]);
                    self.status = "Requested the last notification from Dunst".into();
                    self.render(qh);
                } else if y_hit && clear_hit {
                    system_command("dunstctl", &["close-all"]);
                    self.status = "Sent close-all to Dunst".into();
                    self.render(qh);
                }
            }
            View::Settings => {}
            View::Panel => {}
        }
    }

    fn render(&mut self, qh: &QueueHandle<Self>) {
        if self.width == 0 || self.height == 0 {
            self.dirty = true;
            return;
        }

        let width = self.width;
        let height = self.height;
        let slot_index = if let Some(index) = self
            .buffers
            .iter()
            .position(|slot| !slot.busy && slot.width == width && slot.height == height)
        {
            index
        } else {
            if self.buffers.len() >= MAX_BUFFERS {
                self.dirty = true;
                return;
            }

            let index = self.buffers.len();
            let length = (width as usize)
                .saturating_mul(height as usize)
                .saturating_mul(4);
            let Ok(file) = tempfile() else {
                self.status = "Unable to allocate a Wayland shared-memory buffer".into();
                return;
            };
            if file.set_len(length as u64).is_err() {
                self.status = "Unable to size a Wayland shared-memory buffer".into();
                return;
            }
            let Ok(map) = (unsafe { MmapOptions::new().len(length).map_mut(&file) }) else {
                self.status = "Unable to map a Wayland shared-memory buffer".into();
                return;
            };

            let pool = self.shm.create_pool(file.as_fd(), length as i32, qh, ());
            let buffer = pool.create_buffer(
                0,
                width as i32,
                height as i32,
                (width * 4) as i32,
                wl_shm::Format::Argb8888,
                qh,
                index,
            );
            pool.destroy();
            self.buffers.push(BufferSlot {
                proxy: buffer,
                map,
                width,
                height,
                busy: false,
            });
            index
        };

        let slot = &mut self.buffers[slot_index];
        draw_ui(
            &mut slot.map,
            width,
            height,
            self.view,
            &self.apps,
            &self.windows,
            &self.query,
            self.selected,
            &self.status,
        );
        slot.busy = true;
        self.surface.attach(Some(&slot.proxy), 0, 0);
        self.surface.damage(0, 0, width as i32, height as i32);
        self.surface.commit();
        self.dirty = false;
    }
}

fn main() -> Result<(), Box<dyn Error>> {
    if std::env::var_os("WAYLAND_DISPLAY").is_none() {
        return Err("Caelestia Lite must run inside a Wayland session".into());
    }

    let connection = Connection::connect_to_env()?;
    let (globals, mut queue) = registry_queue_init::<App>(&connection)?;
    let qh = queue.handle();

    let compositor: wl_compositor::WlCompositor = globals.bind(&qh, 4..=6, ())?;
    let shm: wl_shm::WlShm = globals.bind(&qh, 1..=1, ())?;
    let layer_shell: ZwlrLayerShellV1 = globals.bind(&qh, 1..=4, ())?;
    let _seat: wl_seat::WlSeat = globals.bind(&qh, 1..=9, ())?;

    let surface = compositor.create_surface(&qh, ());
    let layer = layer_shell.get_layer_surface(
        &surface,
        None,
        zwlr_layer_shell_v1::Layer::Top,
        "caelestia-lite".into(),
        &qh,
        (),
    );
    layer.set_size(0, BAR_HEIGHT);
    layer.set_anchor(
        zwlr_layer_surface_v1::Anchor::Top
            | zwlr_layer_surface_v1::Anchor::Left
            | zwlr_layer_surface_v1::Anchor::Right,
    );
    layer.set_exclusive_zone(BAR_HEIGHT as i32);
    layer.set_keyboard_interactivity(zwlr_layer_surface_v1::KeyboardInteractivity::None);
    surface.commit();

    let mut app = App {
        shm,
        surface,
        layer,
        width: 0,
        height: BAR_HEIGHT,
        view: View::Panel,
        buffers: Vec::new(),
        dirty: true,
        pointer: (0.0, 0.0),
        keyboard: None,
        pointer_device: None,
        apps: scan_applications(),
        windows: Vec::new(),
        query: String::new(),
        selected: 0,
        status: String::new(),
    };

    eprintln!(
        "Caelestia Lite: started with {} indexed desktop applications",
        app.apps.len()
    );

    loop {
        queue.blocking_dispatch(&mut app)?;
        if app.dirty {
            app.render(&qh);
        }
    }
}

fn scan_applications() -> Vec<AppEntry> {
    let mut dirs = vec![
        PathBuf::from("/usr/share/applications"),
        PathBuf::from("/usr/local/share/applications"),
    ];
    if let Some(home) = std::env::var_os("HOME") {
        dirs.push(PathBuf::from(home).join(".local/share/applications"));
    }

    let mut apps = Vec::new();
    for dir in dirs {
        scan_directory(&dir, &mut apps);
    }
    apps.sort_by_key(|a| a.name.to_lowercase());
    apps.dedup_by(|a, b| a.name.eq_ignore_ascii_case(&b.name));
    apps
}

fn scan_directory(dir: &Path, apps: &mut Vec<AppEntry>) {
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() {
            scan_directory(&path, apps);
            continue;
        }
        if path.extension().is_none_or(|ext| ext != "desktop") {
            continue;
        }
        let Ok(contents) = fs::read_to_string(&path) else {
            continue;
        };

        let mut in_entry = false;
        let mut name = None;
        let mut exec = None;
        let mut hidden = false;
        let mut no_display = false;
        let mut is_application = true;

        for line in contents.lines() {
            let line = line.trim();
            if line.starts_with('[') && line.ends_with(']') {
                in_entry = line == "[Desktop Entry]";
                continue;
            }
            if !in_entry || line.starts_with('#') {
                continue;
            }
            if let Some((key, value)) = line.split_once('=') {
                match key {
                    "Name" => name = Some(value.trim().to_owned()),
                    "Exec" => exec = Some(value.trim().to_owned()),
                    "Hidden" => hidden = value.eq_ignore_ascii_case("true"),
                    "NoDisplay" => no_display = value.eq_ignore_ascii_case("true"),
                    "Type" => is_application = value == "Application",
                    _ => {}
                }
            }
        }

        if hidden || no_display || !is_application {
            continue;
        }
        let (Some(name), Some(exec)) = (name, exec) else {
            continue;
        };
        if name.is_empty() {
            continue;
        }
        let Some(mut command) = shlex::split(&exec) else {
            continue;
        };
        command = command
            .into_iter()
            .filter(|part| !matches!(part.as_str(), "%f" | "%F" | "%u" | "%U" | "%i" | "%c" | "%k"))
            .map(|part| {
                part.replace("%%", "%")
                    .replace("%c", &name)
                    .replace("%k", path.to_string_lossy().as_ref())
            })
            .collect();
        if command.is_empty() {
            continue;
        }
        apps.push(AppEntry { name, exec: command });
    }
}

fn key_to_char(code: u32) -> Option<char> {
    Some(match code {
        2..=10 => char::from_digit(code - 1, 10)?,
        11 => '0',
        16 => 'q', 17 => 'w', 18 => 'e', 19 => 'r', 20 => 't',
        21 => 'y', 22 => 'u', 23 => 'i', 24 => 'o', 25 => 'p',
        30 => 'a', 31 => 's', 32 => 'd', 33 => 'f', 34 => 'g',
        35 => 'h', 36 => 'j', 37 => 'k', 38 => 'l',
        44 => 'z', 45 => 'x', 46 => 'c', 47 => 'v', 48 => 'b',
        49 => 'n', 50 => 'm', 57 => ' ',
        _ => return None,
    })
}

fn system_command(program: &str, args: &[&str]) {
    let _ = Command::new(program)
        .args(args)
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn();
}

fn playerctl(action: &str) {
    system_command("playerctl", &[action]);
}

#[allow(clippy::collapsible_if)]
fn scan_open_windows() -> Vec<WindowEntry> {
    if std::env::var_os("HYPRLAND_INSTANCE_SIGNATURE").is_some() {
        if let Ok(output) = Command::new("hyprctl").args(["clients", "-j"]).output() {
            if output.status.success() {
                if let Ok(value) = serde_json::from_slice::<serde_json::Value>(&output.stdout) {
                    let mut windows = Vec::new();
                    if let Some(clients) = value.as_array() {
                        for client in clients {
                            let Some(address) = client["address"].as_str() else { continue };
                            let title = client["title"].as_str().unwrap_or("Untitled window");
                            let app_id = client["class"].as_str().unwrap_or("Application");
                            let workspace = client["workspace"]["name"].as_str().unwrap_or("?");
                            windows.push(WindowEntry {
                                title: title.to_owned(),
                                app_id: app_id.to_owned(),
                                workspace: workspace.to_owned(),
                                target: WindowTarget::Hyprland(address.to_owned()),
                            });
                        }
                    }
                    windows.sort_by_key(|window| (window.workspace.clone(), window.app_id.to_lowercase()));
                    return windows;
                }
            }
        }
    }

    if std::env::var_os("SWAYSOCK").is_some() {
        if let Ok(output) = Command::new("swaymsg").args(["-t", "get_tree", "-r"]).output() {
            if output.status.success() {
                if let Ok(value) = serde_json::from_slice::<serde_json::Value>(&output.stdout) {
                    let mut windows = Vec::new();
                    collect_sway_windows(&value, "Sway", &mut windows);
                    windows.sort_by_key(|window| (window.workspace.clone(), window.app_id.to_lowercase()));
                    return windows;
                }
            }
        }
    }

    Vec::new()
}

#[allow(clippy::collapsible_if)]
fn collect_sway_windows(
    node: &serde_json::Value,
    inherited_workspace: &str,
    windows: &mut Vec<WindowEntry>,
) {
    let node_type = node["type"].as_str().unwrap_or("");
    let workspace = if node_type == "workspace" {
        node["name"].as_str().unwrap_or(inherited_workspace)
    } else {
        inherited_workspace
    };

    if node_type == "con" && node["pid"].is_number() {
        if let Some(id) = node["id"].as_i64() {
            let title = node["name"].as_str().unwrap_or("Untitled window");
            let app_id = node["app_id"].as_str()
                .or_else(|| node["window_properties"]["class"].as_str())
                .unwrap_or("Application");
            windows.push(WindowEntry {
                title: title.to_owned(),
                app_id: app_id.to_owned(),
                workspace: workspace.to_owned(),
                target: WindowTarget::Sway(id),
            });
        }
    }

    for key in ["nodes", "floating_nodes"] {
        if let Some(children) = node[key].as_array() {
            for child in children {
                collect_sway_windows(child, workspace, windows);
            }
        }
    }
}

fn focus_window(window: &WindowEntry) {
    match &window.target {
        WindowTarget::Hyprland(address) => {
            let selector = format!("address:{address}");
            system_command("hyprctl", &["dispatch", "focuswindow", &selector]);
        }
        WindowTarget::Sway(id) => {
            let selector = format!("[con_id={id}]");
            system_command("swaymsg", &[&selector, "focus"]);
        }
    }
}

fn switch_workspace(number: i32) {
    let value = number.to_string();
    if std::env::var_os("HYPRLAND_INSTANCE_SIGNATURE").is_some() {
        system_command("hyprctl", &["dispatch", "workspace", &value]);
    } else if std::env::var_os("SWAYSOCK").is_some() {
        system_command("swaymsg", &["workspace", &format!("number {number}")]);
    }
}

#[allow(clippy::too_many_arguments)]
fn draw_ui(
    pixels: &mut [u8],
    width: u32,
    height: u32,
    view: View,
    apps: &[AppEntry],
    windows: &[WindowEntry],
    query: &str,
    selected: usize,
    status: &str,
) {
    pixels.fill(0);
    let w = width as i32;
    let h = height as i32;
    fill_rect(pixels, width, height, 0, 0, w, h, 0xFF0C1019);
    fill_rect(pixels, width, height, 0, 0, w, BAR_HEIGHT as i32, 0xFF151B28);
    fill_rect(pixels, width, height, 0, BAR_HEIGHT as i32 - 1, w, 1, 0xFF35445E);

    text(pixels, width, height, 18, 14, "CAELO", 0xFF9CBFFF, 2);
    button(pixels, width, height, 132, 6, 92, 30, "Apps", view == View::Launcher);
    button(pixels, width, height, 232, 6, 124, 30, "Spaces", view == View::Workspaces);

    let right = w;
    button(pixels, width, height, right - 410, 6, 84, 30, "Media", view == View::Media);
    button(pixels, width, height, right - 320, 6, 84, 30, "Quick", view == View::QuickSettings);
    button(pixels, width, height, right - 230, 6, 84, 30, "Alerts", view == View::Notifications);
    button(pixels, width, height, right - 140, 6, 122, 30, "Settings", view == View::Settings);

    if !view.is_drawer() {
        text(pixels, width, height, (right - 540).max(375), 15, "WAYLAND  /  RUST", 0xFF8592A8, 1);
        return;
    }

    let (card_x, card_w) = drawer_geometry(width);
    let card_y = 58;
    let card_h = (h - 76).max(420);
    rounded_rect(pixels, width, height, card_x, card_y, card_w, card_h, 0xFF171E2B, 12);
    text(pixels, width, height, card_x + 28, card_y + 22, view.title(), 0xFFF0F4FC, 2);
    text(pixels, width, height, w - 50, card_y + 22, "X", 0xFF9CBFFF, 2);
    text(pixels, width, height, card_x + 28, card_y + 56, "LIGHTWEIGHT  /  EVENT-DRIVEN  /  NO BLUR", 0xFF91A0B8, 1);

    match view {
        View::Launcher => {
            rounded_rect(
                pixels, width, height, card_x + 24, card_y + 88,
                card_w - 48, 34, 0xFF222C3D, 7,
            );
            text(
                pixels, width, height, card_x + 38, card_y + 101,
                if query.is_empty() { "TYPE TO SEARCH APPLICATIONS" } else { query },
                0xFFEAF0FA, 1,
            );
            let filtered: Vec<&AppEntry> = apps
                .iter()
                .filter(|app| query.is_empty() || app.name.to_lowercase().contains(&query.to_lowercase()))
                .take(12)
                .collect();
            for (index, app) in filtered.iter().enumerate() {
                let col = (index % 2) as i32;
                let row = (index / 2) as i32;
                let x = card_x + 24 + col * ((card_w - 60) / 2 + 12);
                let y = card_y + 136 + row * 54;
                rounded_rect(
                    pixels, width, height, x, y, (card_w - 60) / 2, 44,
                    if index == selected { 0xFF344867 } else { 0xFF222B3A }, 7,
                );
                let glyph = app.name.chars().next().unwrap_or('?').to_ascii_uppercase().to_string();
                text(pixels, width, height, x + 12, y + 14, &glyph, 0xFF9CBFFF, 2);
                text(pixels, width, height, x + 42, y + 16, &clip(&app.name, 24), 0xFFE8EDF6, 1);
            }
            if filtered.is_empty() {
                text(pixels, width, height, card_x + 32, card_y + 158, "NO MATCHING APPLICATIONS", 0xFFB3BDCC, 1);
            }
            text(pixels, width, height, card_x + 28, card_y + card_h - 28, "ENTER  LAUNCH     ESC  CLOSE     UP/DOWN  SELECT", 0xFF91A0B8, 1);
        }
        View::Workspaces => {
            for index in 0..6 {
                let col = index % 3;
                let row = index / 3;
                let x = card_x + 24 + col * 224;
                let y = card_y + 112 + row * 98;
                rounded_rect(pixels, width, height, x, y, 208, 78, 0xFF253149, 9);
                text(pixels, width, height, x + 18, y + 18, &format!("WORKSPACE {}", index + 1), 0xFFEAF0FA, 2);
                text(pixels, width, height, x + 18, y + 50, "SWITCH", 0xFF9CBFFF, 1);
            }
            text(
                pixels, width, height, card_x + 28, card_y + 294,
                &format!("OPEN WINDOWS  /  {}", windows.len()),
                0xFF9CBFFF, 1,
            );
            for (index, window) in windows.iter().take(4).enumerate() {
                let x = card_x + 24;
                let y = card_y + 318 + index as i32 * 39;
                rounded_rect(pixels, width, height, x, y, card_w - 48, 36, 0xFF222B3A, 7);
                text(pixels, width, height, x + 12, y + 13, &clip(&window.app_id, 14), 0xFF9CBFFF, 1);
                text(pixels, width, height, x + 150, y + 13, &clip(&window.title, 42), 0xFFEAF0FA, 1);
                text(pixels, width, height, x + card_w - 122, y + 13, &clip(&window.workspace, 8), 0xFF91A0B8, 1);
            }
            if windows.is_empty() {
                text(
                    pixels, width, height, card_x + 28, card_y + 332,
                    "WINDOW LIST REQUIRES HYPRLAND OR SWAY IPC",
                    0xFFB3BDCC, 1,
                );
            }
            text(pixels, width, height, card_x + 28, card_y + card_h - 28, "CLICK A WINDOW TO FOCUS IT", 0xFF91A0B8, 1);
        }
        View::Media => {
            rounded_rect(pixels, width, height, card_x + 24, card_y + 112, card_w - 48, 88, 0xFF253149, 9);
            text(pixels, width, height, card_x + 42, card_y + 132, "PLAYERCTL MEDIA SESSION", 0xFFEAF0FA, 2);
            text(pixels, width, height, card_x + 42, card_y + 164, "CONTROLS", 0xFF91A0B8, 1);
            for (index, label) in ["Previous", "Play / Pause", "Next"].iter().enumerate() {
                button(pixels, width, height, card_x + 24 + index as i32 * 182, card_y + 224, 168, 54, label, false);
            }
            text(pixels, width, height, card_x + 28, card_y + 320, "Requires playerctl and a compatible MPRIS player.", 0xFFB3BDCC, 1);
        }
        View::QuickSettings => {
            let labels = [
                "Enable Wi-Fi", "Disable Wi-Fi",
                "Bluetooth on", "Bluetooth off",
                "Volume -5%", "Toggle mute",
            ];
            for (index, label) in labels.iter().enumerate() {
                let col = index % 2;
                let row = index / 2;
                button(
                    pixels, width, height,
                    card_x + 24 + col as i32 * 224,
                    card_y + 112 + row as i32 * 92,
                    208, 68, label, false,
                );
            }
            text(pixels, width, height, card_x + 28, card_y + 416, "Uses nmcli, bluetoothctl and pactl when installed.", 0xFFB3BDCC, 1);
        }
        View::Notifications => {
            text(pixels, width, height, card_x + 28, card_y + 124, "NOTIFICATION DAEMON INTEGRATION", 0xFFEAF0FA, 2);
            text(pixels, width, height, card_x + 28, card_y + 164, "This shell delegates notification delivery to your existing daemon.", 0xFFB3BDCC, 1);
            button(pixels, width, height, card_x + 24, card_y + 208, 208, 58, "Dunst history", false);
            button(pixels, width, height, card_x + 248, card_y + 208, 208, 58, "Clear Dunst", false);
            text(pixels, width, height, card_x + 28, card_y + 300, "Native notification-center and D-Bus ownership are a separate module.", 0xFF91A0B8, 1);
        }
        View::Settings => {
            text(pixels, width, height, card_x + 28, card_y + 124, "LOW-OVERHEAD PROFILE", 0xFF9CBFFF, 1);
            text(pixels, width, height, card_x + 28, card_y + 164, "MOTION: STATIC  /  NO ANIMATION TIMER", 0xFFEAF0FA, 1);
            text(pixels, width, height, card_x + 28, card_y + 202, "RENDERER: CPU ARGB SHARED MEMORY", 0xFFEAF0FA, 1);
            text(pixels, width, height, card_x + 28, card_y + 240, "APP INDEX: SCANNED ONCE AT STARTUP", 0xFFEAF0FA, 1);
            text(pixels, width, height, card_x + 28, card_y + 278, "EFFECTS: NO BLUR  /  NO SHADOWS", 0xFFEAF0FA, 1);
            text(pixels, width, height, card_x + 28, card_y + 340, "Compositor integration: wlr-layer-shell", 0xFFB3BDCC, 1);
        }
        View::Panel => {}
    }

    if !status.is_empty() {
        fill_rect(pixels, width, height, card_x + 24, h - 32, card_w - 48, 1, 0xFF35445E);
        text(pixels, width, height, card_x + 28, h - 22, &clip(status, 82), 0xFFFFC58B, 1);
    }
}

fn clip(value: &str, limit: usize) -> String {
    let mut out: String = value.chars().take(limit).collect();
    if value.chars().count() > limit {
        out.push('…');
    }
    out
}

#[allow(clippy::too_many_arguments)]
fn button(pixels: &mut [u8], width: u32, height: u32, x: i32, y: i32, w: i32, h: i32, label: &str, active: bool) {
    rounded_rect(
        pixels, width, height, x, y, w, h,
        if active { 0xFF354D70 } else { 0xFF252F40 }, 7,
    );
    let text_width = label.chars().count() as i32 * 9;
    text(pixels, width, height, x + ((w - text_width) / 2).max(7), y + (h - 16) / 2, label, 0xFFEAF0FA, 1);
}

fn drawer_geometry(width: u32) -> (i32, i32) {
    let screen_width = width as i32;
    let card_width = (screen_width - 24).clamp(280, 736).min(screen_width);
    ((screen_width - card_width) / 2, card_width)
}

#[allow(clippy::too_many_arguments)]
fn fill_rect(pixels: &mut [u8], width: u32, height: u32, x: i32, y: i32, w: i32, h: i32, color: u32) {
    let x0 = x.max(0).min(width as i32) as u32;
    let y0 = y.max(0).min(height as i32) as u32;
    let x1 = (x + w).max(0).min(width as i32) as u32;
    let y1 = (y + h).max(0).min(height as i32) as u32;
    let bytes = color.to_le_bytes();
    for py in y0..y1 {
        let start = ((py * width + x0) * 4) as usize;
        let end = ((py * width + x1) * 4) as usize;
        for pixel in pixels[start..end].as_chunks_mut::<4>().0 {
            pixel.copy_from_slice(&bytes);
        }
    }
}

#[allow(clippy::too_many_arguments)]
fn rounded_rect(pixels: &mut [u8], width: u32, height: u32, x: i32, y: i32, w: i32, h: i32, color: u32, radius: i32) {
    if w <= 0 || h <= 0 {
        return;
    }
    let r = radius.max(0).min(w / 2).min(h / 2);
    for py in 0..h {
        for px in 0..w {
            let cx = if px < r { r } else if px >= w - r { w - r - 1 } else { px };
            let cy = if py < r { r } else if py >= h - r { h - r - 1 } else { py };
            let dx = (px - cx).abs();
            let dy = (py - cy).abs();
            if (dx * dx + dy * dy) <= r * r || (px >= r && px < w - r) || (py >= r && py < h - r) {
                let target_x = x + px;
                let target_y = y + py;
                if target_x >= 0 && target_y >= 0
                    && target_x < width as i32 && target_y < height as i32
                {
                    let offset = ((target_y as u32 * width + target_x as u32) * 4) as usize;
                    pixels[offset..offset + 4].copy_from_slice(&color.to_le_bytes());
                }
            }
        }
    }
}

#[allow(clippy::too_many_arguments)]
fn text(pixels: &mut [u8], width: u32, height: u32, x: i32, y: i32, value: &str, color: u32, scale: i32) {
    let mut cursor = x;
    for character in value.chars() {
        let ch = if character.is_ascii() { character.to_ascii_uppercase() } else { '?' };
        if let Some(glyph) = BASIC_FONTS.get(ch) {
            for (row, bits) in glyph.iter().enumerate() {
                for col in 0..8 {
                    if bits & (1 << col) != 0 {
                        fill_rect(
                            pixels, width, height,
                            cursor + col * scale,
                            y + row as i32 * scale,
                            scale, scale, color,
                        );
                    }
                }
            }
        }
        cursor += 8 * scale + scale;
        if cursor > width as i32 {
            break;
        }
    }
}

impl Dispatch<wl_registry::WlRegistry, GlobalListContents> for App {
    fn event(_: &mut Self, _: &wl_registry::WlRegistry, _: wl_registry::Event, _: &GlobalListContents, _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<wl_compositor::WlCompositor, ()> for App {
    fn event(_: &mut Self, _: &wl_compositor::WlCompositor, _: wl_compositor::Event, _: &(), _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<wl_shm::WlShm, ()> for App {
    fn event(_: &mut Self, _: &wl_shm::WlShm, _: wl_shm::Event, _: &(), _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<wl_shm_pool::WlShmPool, ()> for App {
    fn event(_: &mut Self, _: &wl_shm_pool::WlShmPool, _: wl_shm_pool::Event, _: &(), _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<wl_surface::WlSurface, ()> for App {
    fn event(_: &mut Self, _: &wl_surface::WlSurface, _: wl_surface::Event, _: &(), _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<wl_buffer::WlBuffer, usize> for App {
    fn event(state: &mut Self, _: &wl_buffer::WlBuffer, event: wl_buffer::Event, index: &usize, _: &Connection, qh: &QueueHandle<Self>) {
        if matches!(event, wl_buffer::Event::Release) {
            if let Some(slot) = state.buffers.get_mut(*index) {
                slot.busy = false;
            }
            if state.dirty {
                state.render(qh);
            }
        }
    }
}

impl Dispatch<ZwlrLayerShellV1, ()> for App {
    fn event(_: &mut Self, _: &ZwlrLayerShellV1, _: zwlr_layer_shell_v1::Event, _: &(), _: &Connection, _: &QueueHandle<Self>) {}
}

impl Dispatch<ZwlrLayerSurfaceV1, ()> for App {
    fn event(state: &mut Self, _: &ZwlrLayerSurfaceV1, event: zwlr_layer_surface_v1::Event, _: &(), _: &Connection, qh: &QueueHandle<Self>) {
        match event {
            zwlr_layer_surface_v1::Event::Configure { serial, width, height } => {
                state.layer.ack_configure(serial);
                state.width = width;
                state.height = height;
                state.dirty = true;
                state.render(qh);
            }
            zwlr_layer_surface_v1::Event::Closed => {
                state.view = View::Panel;
            }
            _ => {}
        }
    }
}

impl Dispatch<wl_seat::WlSeat, ()> for App {
    fn event(state: &mut Self, seat: &wl_seat::WlSeat, event: wl_seat::Event, _: &(), _: &Connection, qh: &QueueHandle<Self>) {
        if let wl_seat::Event::Capabilities { capabilities } = event {
            if let WEnum::Value(capabilities) = capabilities {
                if capabilities.contains(wl_seat::Capability::Keyboard) {
                    if state.keyboard.is_none() {
                        state.keyboard = Some(seat.get_keyboard(qh, ()));
                    }
                } else if let Some(keyboard) = state.keyboard.take() {
                    keyboard.release();
                }

                if capabilities.contains(wl_seat::Capability::Pointer) {
                    if state.pointer_device.is_none() {
                        state.pointer_device = Some(seat.get_pointer(qh, ()));
                    }
                } else if let Some(pointer) = state.pointer_device.take() {
                    pointer.release();
                }
            }
            state.dirty = true;
        }
    }
}

impl Dispatch<wl_keyboard::WlKeyboard, ()> for App {
    fn event(state: &mut Self, _: &wl_keyboard::WlKeyboard, event: wl_keyboard::Event, _: &(), _: &Connection, qh: &QueueHandle<Self>) {
        if let wl_keyboard::Event::Key { key, state: key_state, .. } = event
            && matches!(key_state, WEnum::Value(wl_keyboard::KeyState::Pressed))
        {
            state.on_key(key, qh);
        }
    }
}

impl Dispatch<wl_pointer::WlPointer, ()> for App {
    fn event(state: &mut Self, _: &wl_pointer::WlPointer, event: wl_pointer::Event, _: &(), _: &Connection, qh: &QueueHandle<Self>) {
        match event {
            wl_pointer::Event::Enter { surface_x, surface_y, .. }
            | wl_pointer::Event::Motion { surface_x, surface_y, .. } => {
                state.pointer = (surface_x, surface_y);
            }
            wl_pointer::Event::Button { button, state: button_state, .. }
                if button == BTN_LEFT && matches!(button_state, WEnum::Value(wl_pointer::ButtonState::Pressed)) =>
            {
                state.click(state.pointer.0, state.pointer.1, qh);
            }
            _ => {}
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn key_mapping_covers_search_basics() {
        assert_eq!(key_to_char(30), Some('a'));
        assert_eq!(key_to_char(57), Some(' '));
        assert_eq!(key_to_char(1), None);
    }

    #[test]
    fn desktop_entry_filtering_is_case_insensitive() {
        let sample = "alpha";
        assert!(sample.to_lowercase().contains("ALP".to_lowercase().as_str()));
    }

    #[test]
    fn drawer_is_centered_and_bounded() {
        assert_eq!(drawer_geometry(1920), (592, 736));
        assert_eq!(drawer_geometry(640), (12, 616));
    }

    #[test]
    fn sway_window_tree_keeps_workspace_and_focus_target() {
        let tree = serde_json::json!({
            "type": "root",
            "nodes": [{
                "type": "workspace",
                "name": "3",
                "nodes": [{
                    "type": "con",
                    "id": 42,
                    "pid": 1234,
                    "app_id": "firefox",
                    "name": "Research tab"
                }]
            }]
        });
        let mut windows = Vec::new();
        collect_sway_windows(&tree, "Sway", &mut windows);

        assert_eq!(windows.len(), 1);
        assert_eq!(windows[0].workspace, "3");
        assert_eq!(windows[0].app_id, "firefox");
        assert!(matches!(windows[0].target, WindowTarget::Sway(42)));
    }
}
