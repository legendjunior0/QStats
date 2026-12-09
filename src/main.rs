use std::env;
use std::process::ExitCode;

#[derive(Debug, Clone, Copy)]
enum Profile {
    LegacyLowMemory,
    Standard,
}

fn main() -> ExitCode {
    let profile = if env::var_os("CAELESTIA_LITE_LOW_END").is_some()
        || env::var("CAELESTIA_LITE_PROFILE").as_deref() == Ok("legacy")
    {
        Profile::LegacyLowMemory
    } else {
        Profile::Standard
    };

    println!("Caelestia Lite — native Wayland shell bootstrap");
    println!("Profile: {profile:?}");

    if env::var_os("WAYLAND_DISPLAY").is_none() {
        eprintln!("No WAYLAND_DISPLAY found. Start this client inside a Wayland session.");
        return ExitCode::FAILURE;
    }

    match wayland_client::Connection::connect_to_env() {
        Ok(connection) => {
            let display = connection.display();
            let _ = display;
            println!("Connected to the Wayland display.");
            println!("Shell surfaces and the event-driven UI are being built in subsequent milestones.");
            ExitCode::SUCCESS
        }
        Err(error) => {
            eprintln!("Could not connect to Wayland: {error}");
            ExitCode::FAILURE
        }
    }
}
