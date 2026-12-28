//! Launches apps with their own profile, separate from the user's desktop.
//!
//! Browsers and Electron apps only allow a single instance per profile. If an
//! instance is already running on the desktop, a newly launched one only asks
//! it to open another window and exits, so the window never appears in-game.

use std::env;
use std::ffi::OsString;
use std::fs::DirBuilder;
use std::os::unix::fs::DirBuilderExt;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Family {
    Firefox,
    // Includes Electron apps
    Chromium,
    Discord,
}

// How the app is packaged. Sandboxed apps can't access arbitrary directories.
#[derive(Debug, PartialEq, Eq)]
enum Package {
    Native,
    Flatpak(String),
    Snap(String),
}

#[derive(Debug, PartialEq, Eq)]
struct App {
    family: Family,
    package: Package,
    // Index in the command line where additional arguments can be inserted
    insert_at: usize,
}

const FIREFOX_NAMES: &[&str] = &[
    "firefox",
    "firefox-bin",
    "firefox-beta",
    "firefox-developer-edition",
    "firefox-devedition",
    "firefox-esr",
    "firefox-nightly",
    "floorp",
    "librewolf",
    "thunderbird",
    "thunderbird-bin",
    "thunderbird-esr",
    "waterfox",
    "zen",
    "zen-bin",
    "zen-browser",
];

// Most natively installed Electron apps are detected by is_chromium_dir(), so
// this mainly has to contain browsers, snaps and apps that use a system-wide
// Electron or a wrapper script.
const CHROMIUM_NAMES: &[&str] = &[
    "brave",
    "brave-browser",
    "brave-browser-beta",
    "brave-browser-nightly",
    "brave-browser-stable",
    "chrome",
    "chromium",
    "chromium-browser",
    "code",
    "code-insiders",
    "code-oss",
    "codium",
    "cursor",
    "element-desktop",
    "google-chrome",
    "google-chrome-beta",
    "google-chrome-stable",
    "google-chrome-unstable",
    "microsoft-edge",
    "microsoft-edge-beta",
    "microsoft-edge-dev",
    "microsoft-edge-stable",
    "obsidian",
    "opera",
    "signal-desktop",
    "slack",
    "ungoogled-chromium",
    "vesktop",
    "vivaldi",
    "vivaldi-snapshot",
    "vivaldi-stable",
    "vscodium",
];

const DISCORD_NAMES: &[&str] = &[
    "discord",
    "discord-canary",
    "discord-ptb",
    "discordcanary",
    "discordptb",
];

const FIREFOX_FLATPAKS: &[&str] = &[
    "app.zen_browser.zen",
    "io.gitlab.librewolf-community",
    "net.waterfox.waterfox",
    "one.ablaze.floorp",
    "org.mozilla.firefox",
    "org.mozilla.thunderbird",
];

const CHROMIUM_FLATPAKS: &[&str] = &[
    "com.brave.browser",
    "com.google.chrome",
    "com.google.chromedev",
    "com.microsoft.edge",
    "com.opera.opera",
    "com.slack.slack",
    "com.visualstudio.code",
    "com.vivaldi.vivaldi",
    "com.vscodium.codium",
    "dev.vencord.vesktop",
    "im.riot.riot",
    "io.github.ungoogled_software.ungoogled_chromium",
    "md.obsidian.obsidian",
    "org.chromium.chromium",
    "org.signal.signal",
];

const DISCORD_FLATPAKS: &[&str] = &[
    "com.discordapp.discord",
    "com.discordapp.discordcanary",
    "com.discordapp.discordptb",
];

/// Modify the command line and environment of an app so that it uses its own
/// profile. Apps that aren't known to support this are left unchanged.
pub fn isolate(
    app_id: &str,
    argv: &mut Vec<String>,
    env: &mut Vec<(OsString, OsString)>,
) {
    let Some(app) = detect(argv) else {
        return;
    };
    let Some(dir) = profile_dir(app_id, &app.package) else {
        return;
    };

    // Firefox refuses to start if the directory doesn't exist
    if let Err(e) = DirBuilder::new().recursive(true).mode(0o700).create(&dir) {
        eprintln!("Failed to create app profile {}: {e}", dir.display());
        return;
    }

    apply(&app, &dir, argv, env);
}

fn apply(
    app: &App,
    dir: &Path,
    argv: &mut Vec<String>,
    env: &mut Vec<(OsString, OsString)>,
) {
    // The path only consists of UTF-8 in practice, everything else was already
    // rejected when reading the environment
    let dir_str = dir.to_string_lossy().into_owned();
    let args = match app.family {
        Family::Firefox => vec!["--profile".into(), dir_str],
        Family::Chromium => vec![format!("--user-data-dir={dir_str}")],
        Family::Discord => {
            // Discord overrides the path set by the command line argument
            env.push(("DISCORD_USER_DATA_DIR".into(), dir.into()));
            vec![format!("--user-data-dir={dir_str}")]
        }
    };
    argv.splice(app.insert_at..app.insert_at, args);
}

fn detect(argv: &[String]) -> Option<App> {
    if has_own_profile(argv) {
        return None;
    }

    // Skip "env NAME=value ..."
    let mut index = 0;
    if basename(argv.first()?) == "env" {
        index = 1 + argv[1..]
            .iter()
            .position(|a| !a.starts_with('-') && !a.contains('='))?;
    }

    let program = &argv[index];
    let name = basename(program).to_lowercase();

    if name == "flatpak" {
        if argv.get(index + 1)? != "run" {
            return None;
        }
        let id_index = index
            + 2
            + argv[index + 2..].iter().position(|a| !a.starts_with('-'))?;
        let id = &argv[id_index];

        return Some(App {
            family: flatpak_family(id)?,
            package: Package::Flatpak(id.clone()),
            insert_at: id_index + 1,
        });
    }

    let is_snap = Path::new(program)
        .parent()
        .is_some_and(|p| p.ends_with("snap/bin"));
    if is_snap {
        // Snap commands are called "snap" or "snap.command"
        let snap = name.split('.').next()?;
        return Some(App {
            family: name_family(snap)?,
            package: Package::Snap(snap.into()),
            insert_at: index + 1,
        });
    }

    let family = name_family(&name).or_else(|| {
        let path = find_executable(program)?;
        is_chromium_dir(path.parent()?).then_some(Family::Chromium)
    })?;

    Some(App {
        family,
        package: Package::Native,
        insert_at: index + 1,
    })
}

// Check if the desktop entry already selects a profile. This also includes
// installed web apps, which only exist in the profile they're installed in.
fn has_own_profile(argv: &[String]) -> bool {
    argv.iter().any(|a| {
        let name = a.split('=').next().unwrap_or(a);
        matches!(
            name,
            "--user-data-dir"
                | "--app-id"
                | "--profile"
                | "-profile"
                | "-P"
                | "--ProfileManager"
                | "-ProfileManager"
        )
    })
}

fn basename(path: &str) -> &str {
    path.rsplit('/').next().unwrap_or(path)
}

fn name_family(name: &str) -> Option<Family> {
    if FIREFOX_NAMES.contains(&name) {
        Some(Family::Firefox)
    } else if CHROMIUM_NAMES.contains(&name) {
        Some(Family::Chromium)
    } else if DISCORD_NAMES.contains(&name) {
        Some(Family::Discord)
    } else {
        None
    }
}

fn flatpak_family(id: &str) -> Option<Family> {
    let id = id.to_lowercase();
    let id = id.as_str();
    if FIREFOX_FLATPAKS.contains(&id) {
        Some(Family::Firefox)
    } else if CHROMIUM_FLATPAKS.contains(&id) {
        Some(Family::Chromium)
    } else if DISCORD_FLATPAKS.contains(&id) {
        Some(Family::Discord)
    } else {
        None
    }
}

// Get the real path of an executable the same way that a shell would find it
fn find_executable(program: &str) -> Option<PathBuf> {
    if program.contains('/') {
        return Path::new(program).canonicalize().ok();
    }
    env::split_paths(&env::var_os("PATH")?)
        .map(|dir| dir.join(program))
        .find(|path| path.is_file())?
        .canonicalize()
        .ok()
}

// Check if a directory contains the files that every Chromium or Electron build
// is shipped with. Apps based on CEF (like Spotify) have the same files, but
// don't understand the command line arguments.
fn is_chromium_dir(dir: &Path) -> bool {
    dir.join("icudtl.dat").is_file()
        && dir.join("resources.pak").is_file()
        && dir.join("chrome_100_percent.pak").is_file()
        && !dir.join("libcef.so").exists()
}

fn profile_dir(app_id: &str, package: &Package) -> Option<PathBuf> {
    let home = env::var("HOME").ok().map(PathBuf::from)?;

    Some(match package {
        Package::Native => env::var("XDG_DATA_HOME")
            .ok()
            .map(PathBuf::from)
            .filter(|p| p.is_absolute())
            .unwrap_or_else(|| home.join(".local/share"))
            .join("waylandcraft/profiles")
            .join(app_id.replace('/', "_")),
        Package::Flatpak(id) => home
            .join(".var/app")
            .join(id)
            .join("data/waylandcraft-profile"),
        Package::Snap(name) => home
            .join("snap")
            .join(name)
            .join("common/waylandcraft-profile"),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn run(cmd: &str) -> Option<(String, Vec<(OsString, OsString)>)> {
        let mut argv: Vec<String> = cmd.split(' ').map(String::from).collect();
        let mut env = vec![];
        let app = detect(&argv)?;
        apply(&app, Path::new("/p"), &mut argv, &mut env);
        Some((argv.join(" "), env))
    }

    fn cmdline(cmd: &str) -> Option<String> {
        run(cmd).map(|(cmd, _)| cmd)
    }

    #[test]
    fn native() {
        assert_eq!(
            cmdline("/usr/lib/firefox/firefox --new-window").unwrap(),
            "/usr/lib/firefox/firefox --profile /p --new-window"
        );
        assert_eq!(
            cmdline("google-chrome-stable --incognito").unwrap(),
            "google-chrome-stable --user-data-dir=/p --incognito"
        );
        assert_eq!(
            cmdline("env GTK_THEME=x /usr/share/code/code").unwrap(),
            "env GTK_THEME=x /usr/share/code/code --user-data-dir=/p"
        );
    }

    #[test]
    fn discord() {
        let (cmd, env) = run("/usr/share/discord/Discord").unwrap();
        assert_eq!(cmd, "/usr/share/discord/Discord --user-data-dir=/p");
        assert_eq!(env, [("DISCORD_USER_DATA_DIR".into(), "/p".into())]);
    }

    #[test]
    fn flatpak() {
        assert_eq!(
            cmdline(
                "/usr/bin/flatpak run --branch=stable --command=firefox \
                 --file-forwarding org.mozilla.firefox @@u @@"
            )
            .unwrap(),
            "/usr/bin/flatpak run --branch=stable --command=firefox \
             --file-forwarding org.mozilla.firefox --profile /p @@u @@"
        );
        assert_eq!(cmdline("flatpak run org.gnome.Calculator"), None);
        assert_eq!(cmdline("flatpak"), None);
        assert_eq!(cmdline("flatpak run"), None);
    }

    #[test]
    fn snap() {
        let argv = [
            "env",
            "BAMF_DESKTOP_FILE_HINT=/x.desktop",
            "/snap/bin/firefox",
        ]
        .map(String::from);
        assert_eq!(
            detect(&argv),
            Some(App {
                family: Family::Firefox,
                package: Package::Snap("firefox".into()),
                insert_at: 3,
            })
        );
    }

    #[test]
    fn unchanged() {
        assert_eq!(cmdline("foot"), None);
        assert_eq!(cmdline("env"), None);
        assert_eq!(cmdline("env A=B"), None);
        assert_eq!(cmdline("firefox -P work"), None);
        assert_eq!(cmdline("firefox --profile /x"), None);
        assert_eq!(cmdline("chromium --user-data-dir=/x"), None);
        assert_eq!(
            cmdline("google-chrome --profile-directory=Default --app-id=abc"),
            None
        );
    }

    #[test]
    fn electron_files() {
        let dir = env::temp_dir()
            .join(format!("waylandcraft-test-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        for file in [
            "app",
            "icudtl.dat",
            "resources.pak",
            "chrome_100_percent.pak",
        ] {
            std::fs::write(dir.join(file), "").unwrap();
        }
        let app = dir.join("app").to_string_lossy().into_owned();

        let electron = cmdline(&app);
        std::fs::write(dir.join("libcef.so"), "").unwrap();
        let cef = cmdline(&app);
        std::fs::remove_dir_all(&dir).unwrap();

        assert_eq!(electron.unwrap(), format!("{app} --user-data-dir=/p"));
        assert_eq!(cef, None);
    }
}
