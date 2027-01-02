//! Linux MPRIS2 D-Bus C-ABI bridge reusing `sfy-plat-linux` (`zbus`).
//! Gracefully returns null when no D-Bus session bus is available (e.g. headless CI).

use crate::{cstr_to_string, guard_int, guard_ptr, string_to_cstr};
use sfy_plat_linux::{start_mpris, MprisCommand, MprisHandle, MprisState};
use std::os::raw::{c_char, c_int};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::ptr;
use std::sync::{Arc, Mutex};
use tokio::runtime::Runtime;
use tokio::sync::mpsc;

pub struct SfyMprisHandle {
    runtime: Runtime,
    mpris: MprisHandle,
    cmd_rx: Mutex<mpsc::Receiver<MprisCommand>>,
}

#[no_mangle]
pub extern "C" fn sfy_mpris_start() -> *mut SfyMprisHandle {
    guard_ptr(|| {
        let Ok(runtime) = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(1)
            .thread_name("sfy-mpris")
            .enable_all()
            .build()
        else {
            return ptr::null_mut();
        };
        let state = Arc::new(Mutex::new(MprisState {
            playback_status: "Stopped".into(),
            ..MprisState::default()
        }));
        let (tx, rx) = mpsc::channel::<MprisCommand>(32);
        let Ok(mpris) = runtime.block_on(start_mpris(state, tx)) else {
            return ptr::null_mut();
        };
        Box::into_raw(Box::new(SfyMprisHandle {
            runtime,
            mpris,
            cmd_rx: Mutex::new(rx),
        }))
    })
}

#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn sfy_mpris_update(
    handle: *const SfyMprisHandle,
    playback_status: *const c_char,
    title: *const c_char,
    artist: *const c_char,
    album: *const c_char,
    art_url: *const c_char,
    track_id: *const c_char,
    length_ms: i64,
    position_ms: i64,
) -> c_int {
    guard_int(|| {
        if handle.is_null() {
            return -1;
        }
        let h = unsafe { &*handle };
        let next = MprisState {
            playback_status: cstr_to_string(playback_status).unwrap_or_else(|| "Stopped".into()),
            title: cstr_to_string(title).unwrap_or_default(),
            artist: cstr_to_string(artist).unwrap_or_default(),
            album: cstr_to_string(album).unwrap_or_default(),
            art_url: cstr_to_string(art_url).unwrap_or_default(),
            track_id: cstr_to_string(track_id).unwrap_or_default(),
            length_micros: length_ms.max(0).saturating_mul(1_000),
            position_micros: position_ms.max(0).saturating_mul(1_000),
        };
        h.runtime.block_on(h.mpris.update(next));
        0
    })
}

#[no_mangle]
pub extern "C" fn sfy_mpris_poll_command_json(handle: *const SfyMprisHandle) -> *mut c_char {
    guard_ptr(|| {
        if handle.is_null() {
            return ptr::null_mut();
        }
        let h = unsafe { &*handle };
        let cmd = h
            .cmd_rx
            .lock()
            .ok()
            .and_then(|mut rx| rx.try_recv().ok());
        let Some(cmd) = cmd else {
            return ptr::null_mut();
        };
        let payload = match cmd {
            MprisCommand::Play => serde_json::json!({"cmd": "Play"}),
            MprisCommand::Pause => serde_json::json!({"cmd": "Pause"}),
            MprisCommand::PlayPause => serde_json::json!({"cmd": "PlayPause"}),
            MprisCommand::Next => serde_json::json!({"cmd": "Next"}),
            MprisCommand::Previous => serde_json::json!({"cmd": "Previous"}),
            MprisCommand::Stop => serde_json::json!({"cmd": "Stop"}),
            MprisCommand::Raise => serde_json::json!({"cmd": "Raise"}),
            MprisCommand::Quit => serde_json::json!({"cmd": "Quit"}),
            MprisCommand::SeekOffsetMicros(us) => {
                serde_json::json!({"cmd": "Seek", "offset_ms": us / 1_000})
            }
            MprisCommand::SetPositionMicros(us) => {
                serde_json::json!({"cmd": "SetPosition", "position_ms": us.max(0) / 1_000})
            }
        };
        string_to_cstr(payload.to_string())
    })
}

#[no_mangle]
pub extern "C" fn sfy_mpris_free(handle: *mut SfyMprisHandle) {
    if handle.is_null() {
        return;
    }
    let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
        drop(Box::from_raw(handle));
    }));
}
