pub mod cert;
pub mod chat;
pub mod db;
pub mod discovery;
pub mod os_integration;
pub mod paths;
pub mod server;
pub mod settings;
pub mod transfer;
pub mod updater;

use cert::TlsCertificate;
use db::Database;
use discovery::{DiscoveryManager, Peer};
use settings::{AppSettings, SettingsState};
use std::sync::Arc;
#[cfg(desktop)]
use tauri::menu::{Menu, MenuItem};
#[cfg(desktop)]
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{Manager, State, WindowEvent};
use transfer::TransferManager;

#[tauri::command]
fn get_device_info(state: State<'_, Arc<SettingsState>>) -> AppSettings {
    state.get_settings()
}

#[tauri::command]
fn get_settings(state: State<'_, Arc<SettingsState>>) -> AppSettings {
    state.get_settings()
}

#[tauri::command]
fn get_nearby_devices(state: State<'_, Arc<DiscoveryManager>>) -> Vec<Peer> {
    state.get_peers()
}

#[tauri::command]
async fn rescan_network(state: State<'_, Arc<DiscoveryManager>>) -> Result<Vec<Peer>, String> {
    state.rescan().await;
    Ok(state.get_peers())
}

#[tauri::command]
fn update_alias(
    settings_state: State<'_, Arc<SettingsState>>,
    discovery_mgr: State<'_, Arc<DiscoveryManager>>,
    alias: String,
) -> Result<AppSettings, String> {
    let updated = settings_state.update_alias(alias)?;
    discovery_mgr.update_alias(updated.alias.clone());
    Ok(updated)
}

#[tauri::command]
async fn set_presence(
    settings_state: State<'_, Arc<SettingsState>>,
    discovery_mgr: State<'_, Arc<DiscoveryManager>>,
    status: String,
    message: String,
    clear_after: String,
) -> Result<AppSettings, String> {
    let valid_statuses = ["available", "busy", "away", "offline"];
    if !valid_statuses.contains(&status.as_str()) {
        return Err(format!(
            "Invalid status: {}. Allowed values: available, busy, away, offline",
            status
        ));
    }

    let trimmed_msg = message.trim();
    let truncated_msg = if trimmed_msg.chars().count() > 80 {
        trimmed_msg.chars().take(80).collect::<String>()
    } else {
        trimmed_msg.to_string()
    };

    let now_secs = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs();

    let expires_at = match clear_after.as_str() {
        "1h" => Some(now_secs + 3600),
        "4h" => Some(now_secs + 4 * 3600),
        "today" => {
            let now_local = chrono::Local::now();
            let midnight = now_local
                .date_naive()
                .and_hms_opt(23, 59, 59)
                .and_then(|t| t.and_local_timezone(chrono::Local).single());
            if let Some(m) = midnight {
                Some(m.timestamp() as u64)
            } else {
                Some(now_secs + 24 * 3600)
            }
        }
        _ => None,
    };

    let updated = settings_state.set_presence(status.clone(), truncated_msg.clone(), expires_at)?;
    discovery_mgr.set_presence(status, truncated_msg, expires_at).await;
    Ok(updated)
}

#[tauri::command]
fn get_network_diagnostics(
    discovery_mgr: State<'_, Arc<DiscoveryManager>>,
) -> discovery::NetworkDiagnostics {
    discovery_mgr.get_network_diagnostics()
}

#[tauri::command]
async fn add_peer_by_ip(
    discovery_mgr: State<'_, Arc<DiscoveryManager>>,
    target: String,
) -> Result<Peer, String> {
    discovery_mgr.add_peer_by_ip(target).await
}

#[tauri::command]
fn update_download_dir(
    settings_state: State<'_, Arc<SettingsState>>,
    download_dir: String,
) -> Result<AppSettings, String> {
    settings_state.update_download_dir(download_dir)
}

#[tauri::command]
fn set_auto_accept(
    settings_state: State<'_, Arc<SettingsState>>,
    enabled: bool,
) -> Result<AppSettings, String> {
    settings_state.set_auto_accept(enabled)
}

#[tauri::command]
fn toggle_trusted_device(
    settings_state: State<'_, Arc<SettingsState>>,
    device_id: String,
) -> Result<AppSettings, String> {
    settings_state.toggle_trusted_device(device_id)
}

#[tauri::command]
fn set_device_nickname(
    state: State<'_, Arc<SettingsState>>,
    device_id: String,
    nickname: String,
) -> Result<AppSettings, String> {
    state.set_device_nickname(device_id, nickname)
}

#[tauri::command]
fn toggle_favorite_device(
    state: State<'_, Arc<SettingsState>>,
    device_id: String,
) -> Result<AppSettings, String> {
    state.toggle_favorite(device_id)
}

#[tauri::command]
fn toggle_blocked_device(
    state: State<'_, Arc<SettingsState>>,
    device_id: String,
) -> Result<AppSettings, String> {
    state.toggle_blocked(device_id)
}

#[tauri::command]
fn clear_chat_history(db: State<'_, Arc<Database>>, peer_id: String) -> Result<(), String> {
    db.clear_thread(&peer_id).map_err(|e| e.to_string())
}

#[tauri::command]
fn delete_peer(
    discovery_mgr: State<'_, Arc<DiscoveryManager>>,
    db: State<'_, Arc<Database>>,
    settings_state: State<'_, Arc<SettingsState>>,
    peer_id: String,
) -> Result<AppSettings, String> {
    let live_addr = discovery_mgr.remove_peer(&peer_id);
    let known_addr = if live_addr.is_none() {
        db.get_known_peers()
            .ok()
            .and_then(|list| list.into_iter().find(|p| p.device_id == peer_id))
            .map(|p| (p.ip, p.port))
    } else {
        None
    };
    let (ip_opt, port_opt) = match live_addr.or(known_addr) {
        Some((ip, port)) => (Some(ip), Some(port)),
        None => (None, None),
    };
    db.delete_peer(&peer_id).map_err(|e| e.to_string())?;
    settings_state.forget_device(&peer_id, ip_opt.as_deref(), port_opt)
}

#[tauri::command]
fn clear_all_transfers(db: State<'_, Arc<Database>>) -> Result<(), String> {
    db.clear_all_transfers().map_err(|e| e.to_string())
}

#[tauri::command]
fn open_downloads_folder(state: State<'_, Arc<SettingsState>>) -> Result<(), String> {
    let dir = state.get_settings().download_dir;
    let _ = std::fs::create_dir_all(&dir);
    #[cfg(target_os = "windows")]
    let program = "explorer";
    #[cfg(target_os = "macos")]
    let program = "open";
    #[cfg(all(not(target_os = "windows"), not(target_os = "macos")))]
    let program = "xdg-open";
    std::process::Command::new(program)
        .arg(dir)
        .spawn()
        .map(|_| ())
        .map_err(|e| e.to_string())
}

#[tauri::command]
fn open_log_folder() -> Result<(), String> {
    let dir = paths::data_dir();
    let _ = std::fs::create_dir_all(&dir);
    #[cfg(target_os = "windows")]
    {
        std::process::Command::new("explorer")
            .arg(&dir)
            .spawn()
            .map_err(|e| e.to_string())?;
    }
    #[cfg(target_os = "macos")]
    {
        std::process::Command::new("open")
            .arg(&dir)
            .spawn()
            .map_err(|e| e.to_string())?;
    }
    #[cfg(all(unix, not(target_os = "macos"), not(target_os = "android")))]
    {
        std::process::Command::new("xdg-open")
            .arg(&dir)
            .spawn()
            .map_err(|e| e.to_string())?;
    }
    Ok(())
}

#[tauri::command]
fn update_settings(
    state: State<'_, Arc<SettingsState>>,
    settings: AppSettings,
) -> Result<AppSettings, String> {
    state.update_settings(settings)
}

#[tauri::command]
fn consume_pending_send_files(
    pending: State<'_, Arc<server::PendingSendFilesState>>,
) -> Vec<String> {
    if let Ok(mut lock) = pending.0.lock() {
        let out = lock.clone();
        lock.clear();
        return out;
    }
    Vec::new()
}

#[tauri::command]
fn consume_pending_open_peer(
    pending: State<'_, Arc<os_integration::PendingOpenPeerState>>,
) -> Option<String> {
    if let Ok(mut lock) = pending.0.lock() {
        return lock.take();
    }
    None
}

#[tauri::command]
fn open_external_url(url: String) -> Result<(), String> {
    os_integration::open_url_in_browser(&url)
}

#[tauri::command]
fn set_launch_on_startup(
    state: State<'_, Arc<SettingsState>>,
    enabled: bool,
) -> Result<AppSettings, String> {
    let mut cfg = state.get_settings();
    cfg.launch_on_startup = enabled;
    let saved = state.update_settings(cfg)?;
    if saved.instance_id == "default" {
        os_integration::sync_startup_registration(enabled, saved.start_minimized);
    }
    Ok(saved)
}

#[tauri::command]
fn set_start_minimized(
    state: State<'_, Arc<SettingsState>>,
    enabled: bool,
) -> Result<AppSettings, String> {
    let mut cfg = state.get_settings();
    cfg.start_minimized = enabled;
    let saved = state.update_settings(cfg)?;
    if saved.instance_id == "default" {
        os_integration::sync_startup_registration(saved.launch_on_startup, enabled);
    }
    Ok(saved)
}

#[tauri::command]
fn set_send_to_menu(
    state: State<'_, Arc<SettingsState>>,
    enabled: bool,
) -> Result<AppSettings, String> {
    let mut cfg = state.get_settings();
    cfg.send_to_menu = enabled;
    let saved = state.update_settings(cfg)?;
    if saved.instance_id == "default" {
        os_integration::sync_send_to_shortcut(enabled);
    }
    Ok(saved)
}

#[tauri::command]
fn set_desktop_notifications(
    state: State<'_, Arc<SettingsState>>,
    enabled: bool,
) -> Result<AppSettings, String> {
    let mut cfg = state.get_settings();
    cfg.desktop_notifications = enabled;
    state.update_settings(cfg)
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    let _ = rustls::crypto::ring::default_provider().install_default();
    let args: Vec<String> = std::env::args().collect();
    let mut instance_override = None;
    let mut port_override = None;
    let mut raw_paths: Vec<String> = Vec::new();
    let launch_minimized = args.iter().any(|a| a == "--minimized");

    let mut i = 1;
    while i < args.len() {
        if args[i] == "--instance" && i + 1 < args.len() {
            instance_override = Some(args[i + 1].clone());
            i += 1;
        } else if args[i] == "--port" && i + 1 < args.len() {
            if let Ok(p) = args[i + 1].parse::<u16>() {
                port_override = Some(p);
            }
            i += 1;
        } else if !args[i].starts_with('-') {
            raw_paths.push(args[i].clone());
        }
        i += 1;
    }

    let settings_state = Arc::new(SettingsState::new(instance_override.clone(), port_override));
    let initial_settings = settings_state.get_settings();
    let cli_files = os_integration::expand_file_paths(raw_paths);

    // If launching the primary/default instance (e.g. from Explorer "Send to -> Xent" or desktop icon)
    // while Xent is already running, hand off any files + focus the running window and exit cleanly.
    if instance_override.is_none() && port_override.is_none() {
        if os_integration::try_handoff_to_running_instance(initial_settings.port, &cli_files) {
            return;
        }
    }

    let ipc_token = if initial_settings.instance_id == "default" {
        os_integration::load_or_create_ipc_token()
    } else {
        format!("inst-{}", initial_settings.instance_id)
    };
    let pending_send_files = Arc::new(server::PendingSendFilesState(std::sync::Mutex::new(cli_files)));
    let pending_open_peer = Arc::new(os_integration::PendingOpenPeerState(std::sync::Mutex::new(None)));
    let local_ipc_token = Arc::new(server::LocalIpcTokenState(ipc_token));

    let cert = TlsCertificate::generate().expect("Failed to generate TLS certificate");
    let database = Arc::new(Database::init(&initial_settings.instance_id).expect("Failed to initialize database"));

    let settings_state_for_setup = settings_state.clone();
    let cert_clone = cert.clone();
    let db_for_setup = database.clone();

    tauri::Builder::default()
        .manage(settings_state)
        .manage(cert)
        .manage(database)
        .manage(pending_send_files)
        .manage(pending_open_peer)
        .manage(local_ipc_token)
        .setup(move |app| {
            let handle = app.handle().clone();
            let mut current_settings = initial_settings.clone();
            if current_settings.instance_id == "default" {
                let startup_on = current_settings.launch_on_startup;
                let minimized_on = current_settings.start_minimized;
                let sendto_on = current_settings.send_to_menu;
                std::thread::spawn(move || {
                    os_integration::sync_startup_registration(startup_on, minimized_on);
                    os_integration::sync_send_to_shortcut(sendto_on);
                });
            }
            #[cfg(desktop)]
            if launch_minimized {
                if let Some(window) = app.get_webview_window("main") {
                    let _ = window.hide();
                }
            }
            let cert_for_server = cert_clone.clone();
            let db_for_server = db_for_setup.clone();
            let settings_state_for_server = settings_state_for_setup.clone();
            let handle_for_server = handle.clone();

            let transfer_mgr = Arc::new(TransferManager::new(
                Some(handle.clone()),
                Some(db_for_server.clone()),
            ));
            handle.manage(transfer_mgr.clone());
            chat::start_queue_flusher(handle.clone());

            let transfer_mgr_for_server = transfer_mgr.clone();

            // Tray setup (desktop only: Android has no system tray)
            #[cfg(desktop)]
            {
                let quit_i = MenuItem::with_id(app, "quit", "Quit Xent", true, None::<&str>)?;
                let show_i = MenuItem::with_id(app, "show", "Open Xent", true, None::<&str>)?;
                let menu = Menu::with_items(app, &[&show_i, &quit_i])?;

                if let Some(icon) = app.default_window_icon() {
                    let _tray = TrayIconBuilder::new()
                        .icon(icon.clone())
                        .menu(&menu)
                        .show_menu_on_left_click(false)
                        .on_menu_event(|app, event| match event.id.as_ref() {
                            "quit" => {
                                let app_handle = app.clone();
                                tauri::async_runtime::spawn(async move {
                                    if let Some(mgr) = app_handle.try_state::<Arc<DiscoveryManager>>() {
                                        mgr.send_bye().await;
                                    }
                                    app_handle.exit(0);
                                });
                            }
                            "show" => {
                                if let Some(window) = app.get_webview_window("main") {
                                    let _ = window.show();
                                    let _ = window.set_focus();
                                }
                            }
                            _ => {}
                        })
                        .on_tray_icon_event(|tray, event| {
                            if let TrayIconEvent::Click {
                                button: MouseButton::Left,
                                button_state: MouseButtonState::Up,
                                ..
                            } = event
                            {
                                let app = tray.app_handle();
                                if let Some(window) = app.get_webview_window("main") {
                                    if window.is_visible().unwrap_or(false) {
                                        let _ = window.hide();
                                    } else {
                                        let _ = window.show();
                                        let _ = window.set_focus();
                                    }
                                }
                            }
                        })
                        .build(app)?;
                }
            }

            tauri::async_runtime::spawn(async move {
                match server::start_server(
                    current_settings.clone(),
                    cert_for_server.clone(),
                    db_for_server.clone(),
                    transfer_mgr_for_server,
                    Some(handle_for_server),
                    Some(settings_state_for_server.clone()),
                )
                .await
                {
                    Ok(bound_port) => {
                        if bound_port != current_settings.port {
                            current_settings.port = bound_port;
                            let _ = settings_state_for_server.update_settings(current_settings.clone());
                        }
                        println!("[Server] HTTPS server running on port {}", bound_port);
                    }
                    Err(e) => {
                        eprintln!("[Server] Failed to start HTTPS server: {}", e);
                    }
                }

                let discovery_mgr = Arc::new(DiscoveryManager::new(
                    current_settings,
                    cert_for_server.fingerprint,
                    Some(handle.clone()),
                    Some(settings_state_for_server.clone()),
                    Some(db_for_server),
                ));

                handle.manage(discovery_mgr.clone());
                discovery_mgr.start();
            });

            Ok(())
        })
        .on_window_event(|window, event| {
            if let WindowEvent::CloseRequested { api, .. } = event {
                let _ = window.hide();
                api.prevent_close();
            }
        })
        .invoke_handler(tauri::generate_handler![
            get_device_info,
            get_settings,
            get_nearby_devices,
            rescan_network,
            update_alias,
            update_settings,
            consume_pending_send_files,
            consume_pending_open_peer,
            open_external_url,
            set_launch_on_startup,
            set_start_minimized,
            set_send_to_menu,
            set_desktop_notifications,
            chat::export_chat_history,
            set_presence,
            get_network_diagnostics,
            add_peer_by_ip,
            update_download_dir,
            set_auto_accept,
            toggle_trusted_device,
            set_device_nickname,
            toggle_favorite_device,
            toggle_blocked_device,
            clear_chat_history,
            delete_peer,
            clear_all_transfers,
            open_downloads_folder,
            open_log_folder,
            chat::send_chat_message,
            chat::retry_chat_message,
            chat::get_chat_history,
            chat::mark_thread_read,
            chat::get_unread_badges,
            chat::get_known_peers,
            chat::send_typing_indicator,
            chat::edit_chat_message,
            chat::delete_chat_message,
            chat::react_chat_message,
            transfer::pick_file_to_send,
            transfer::pick_files_to_send,
            transfer::pick_folder_to_send,
            transfer::get_files_metadata,
            transfer::pick_download_dir,
            transfer::open_file,
            transfer::show_in_folder,
            transfer::save_clipboard_image,
            transfer::get_chat_timeline,
            transfer::send_file_request,
            transfer::respond_file_transfer,
            transfer::start_file_upload,
            transfer::pause_file_transfer,
            transfer::resume_file_transfer,
            transfer::cancel_file_transfer,
            transfer::get_transfer_history,
            updater::check_for_updates,
            updater::start_update_download,
            updater::install_update,
            updater::open_release_page
        ])
        .run(tauri::generate_context!())
        .expect("error while building tauri application");
}
