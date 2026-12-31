use cloudflare_quick_tunnel::QuickTunnelManager;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use std::sync::{Mutex, OnceLock};
use tokio::runtime::Runtime;

struct TunnelState {
    runtime: Runtime,
    handle: cloudflare_quick_tunnel::QuickTunnelHandle,
}
static STATE: OnceLock<Mutex<Option<TunnelState>>> = OnceLock::new();

fn state() -> &'static Mutex<Option<TunnelState>> {
    STATE.get_or_init(|| Mutex::new(None))
}

#[no_mangle]
pub extern "system" fn Java_com_jarvis_installcounter_InstallReceiverService_nativeStart(
    mut env: JNIEnv,
    _class: JClass,
    port: jint,
) -> jstring {
    let result = (|| -> Result<String, String> {
        if !(1..=65535).contains(&port) {
            return Err("Invalid local port".into());
        }
        let mut slot = state().lock().map_err(|_| "Tunnel state unavailable")?;
        if let Some(current) = slot.as_ref() {
            return Ok(current.handle.url.clone());
        }
        let runtime = Runtime::Builder::new_multi_thread()
            .enable_all()
            .worker_threads(2)
            .build()
            .map_err(|e| e.to_string())?;
        let handle = runtime.block_on(QuickTunnelManager::new(port as u16).start())
            .map_err(|e| e.to_string())?;
        let url = handle.url.clone();
        *slot = Some(TunnelState { runtime, handle });
        Ok(url)
    })();

    match result {
        Ok(url) => env.new_string(url).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut()),
        Err(error) => {
            let _ = env.throw_new("java/lang/IllegalStateException", error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_jarvis_installcounter_InstallReceiverService_nativeStop(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut slot) = state().lock() {
        if let Some(current) = slot.take() {
            let _ = current.runtime.block_on(current.handle.shutdown());
        }
    }
}
