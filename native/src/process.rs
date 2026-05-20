use std::ffi::OsString;
use std::path::Path;
use std::process::{Command, Stdio};

pub struct PrivateDBusSession {
    pub address: OsString,
    pid: libc::pid_t,
}

impl Drop for PrivateDBusSession {
    fn drop(&mut self) {
        unsafe {
            libc::kill(self.pid, libc::SIGTERM);
        }
    }
}

pub fn start_private_dbus_session(
    env: Vec<(OsString, OsString)>,
) -> Option<PrivateDBusSession> {
    if !executable_exists("dbus-daemon") {
        return None;
    }

    let mut command = Command::new("dbus-daemon");
    command
        .args(["--session", "--fork", "--print-address=1", "--print-pid=1"])
        .stdin(Stdio::null())
        .stderr(Stdio::null());

    sanitize_desktop_env(&mut command);
    command.envs(env);

    let output = command.output().ok()?;

    if !output.status.success() {
        return None;
    }

    let stdout = String::from_utf8(output.stdout).ok()?;
    let mut lines = stdout.lines();
    let address = lines.next()?.trim();
    let pid: u32 = lines.next()?.trim().parse().ok()?;

    Some(PrivateDBusSession {
        address: address.into(),
        pid: pid as libc::pid_t,
    })
}

fn sanitize_desktop_env(command: &mut Command) {
    command
        .env_remove("DISPLAY")
        .env_remove("WAYLAND_DISPLAY")
        .env_remove("DBUS_SESSION_BUS_ADDRESS")
        .env_remove("LD_LIBRARY_PATH");
}

pub fn spawn(
    cmd: String,
    args: Vec<String>,
    env: Vec<(OsString, OsString)>,
) -> Result<(), ()> {
    let has_dbus_session =
        env.iter().any(|(key, _)| key == "DBUS_SESSION_BUS_ADDRESS");
    let mut command = Command::new(cmd);
    command
        .args(args)
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null());

    // Remove evil environment variables of the devil
    sanitize_desktop_env(&mut command);

    command.envs(env);
    if !has_dbus_session {
        command.env(
            "DBUS_SESSION_BUS_ADDRESS",
            "unix:path=/run/waylandcraft-disabled-dbus",
        );
    }

    // Double-fork to run the executable.
    // Has to do with preventing zombie processes and such
    match unsafe { libc::fork() } {
        0 => {
            // child process
            unsafe {
                libc::setsid();
            }
            let _ = command.spawn();
            unsafe {
                libc::_exit(0);
            }
        }
        -1 => {
            // fork failed
            return Err(());
        }
        _ => { // parent process
        }
    }

    unsafe {
        libc::wait(std::ptr::null_mut());
    }

    Ok(())
}

fn executable_exists(command: &str) -> bool {
    let path = Path::new(command);
    if path.components().count() > 1 {
        return is_executable(path);
    }

    std::env::var_os("PATH")
        .map(|paths| {
            std::env::split_paths(&paths)
                .any(|dir| is_executable(&dir.join(command)))
        })
        .unwrap_or(false)
}

#[cfg(unix)]
fn is_executable(path: &Path) -> bool {
    use std::os::unix::fs::PermissionsExt;

    path.is_file()
        && path
            .metadata()
            .map(|m| m.permissions().mode() & 0o111 != 0)
            .unwrap_or(false)
}

#[cfg(not(unix))]
fn is_executable(path: &Path) -> bool {
    path.is_file()
}
