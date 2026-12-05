/*
 * Moshi data models and domain enums for Samsung Modes & Routines (`.rtn`) share files,
 * mirroring the schema and class names in `com.samsung.android.app.routines`
 * (`domainmodel.share.file.data.*` and `domainmodel.data.*`).
 *
 * Container layout:
 * A `.rtn` file is a ZIP archive containing a `routine_<uuid>` entry (e.g. `routine_0`) with:
 *   [512-byte zero-padded RoutineFileHeader JSON]
 *   [JsonRoutine JSON body: AES-256-GCM encrypted in v2.0, or UTF-8 plaintext in v1.0]
 *   [RoutineFileFooter JSON]
 *
 * Serialization & R8 notes:
 * - Data classes use `@JsonClass(generateAdapter = true)` for compile-time Moshi KSP codegen;
 *   null optional properties are omitted when serialized, matching Samsung's share export output.
 * - Moshi-serialized enums use `@JsonClass(generateAdapter = false)` so Moshi's consumer
 *   ProGuard rules preserve enum constants and `values()` under R8 minification.
 */
package com.topjohnwu.dndsync

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
internal enum class RoutineFileVersion {
    @Json(name = "1.0")
    V1_0,

    @Json(name = "2.0")
    V2_0,
}

@Suppress("unused")
@JsonClass(generateAdapter = false)
internal enum class DataFormatType {
    UNKNOWN,
    SHARE,
    BACKUP,
}

@Suppress("unused")
@JsonClass(generateAdapter = false)
internal enum class ConditionCombinationType {
    AND,
    OR,
}

@Suppress("unused")
@JsonClass(generateAdapter = false)
internal enum class ScheduledEndTimeType {
    UNTIL_STOP_MANUALLY,
    ASK_EACH_TIME,
    SPECIFIC_TIME,
    AFTER_SPECIFIC_DURATION_ALWAYS,
    UNTIL_SPECIFIC_TIME_ONCE,
    UNTIL_LEAVING_LOCATION_ONCE,
}

@Suppress("unused")
@JsonClass(generateAdapter = false)
internal enum class ValueType {
    UNKNOWN,
    BOOLEAN,
    NUMBER,
    STRING,

    @Json(name = "LIST{BOOLEAN}")
    LIST_BOOLEAN,

    @Json(name = "LIST{NUMBER}")
    LIST_NUMBER,

    @Json(name = "LIST{STRING}")
    LIST_STRING,
}

/**
 * Full catalog of condition tags extracted from `com.samsung.android.app.routines`
 * (One UI 9.0 / Modes and Routines v5.1.02.9).
 *
 * Unused entries are commented out because Moshi's consumer ProGuard rules (`moshi.pro`)
 * retain every enum constant on `@JsonClass(generateAdapter = false)` enums under R8,
 * so keeping unused entries active bloats the release DEX and `EnumJsonAdapter` scan.
 * Uncomment any entry as needed.
 */
@JsonClass(generateAdapter = false)
internal enum class ConditionTag(
    val packageName: String = SamsungRoutineHelper.SAMSUNG_ROUTINES_PACKAGE,
) {
    // @Json(name = "airplane_mode_v3") AirplaneMode(),
    // @Json(name = "alarms_dismissed") AlarmsDismissed("com.sec.android.app.clockpackage"),
    // @Json(name = "android_auto_mode") AndroidAuto(),
    // @Json(name = "launch_app_v3") AppOpened(),
    // @Json(name = "battery_condition_v3") BatteryLevel(),
    // @Json(name = "specify_bluetooth_v3") BluetoothDevice(),
    // @Json(name = "specify_bluetooth_only_connected_v3") BluetoothDeviceConnected(),
    // @Json(name = "ended_call") CallEnded(),
    // @Json(name = "plugged_battery_v3") ChargingStatus(),
    // @Json(name = "runestone_time_occasion/context_before_bed_time") ContextBeforeBed(),
    // @Json(name = "context/get_off_work") ContextCommuteToHome(),
    // @Json(name = "context/before_go_to_work") ContextCommuteToWork(),
    // @Json(name = "runestone_time_occasion/context_car_place") ContextDriving(),
    // @Json(name = "runestone_time_occasion/context_finish_car_place") ContextDrivingEnded(),
    // @Json(name = "runestone_time_occasion/context_probably_asleep") ContextSleeping(),
    // @Json(name = "runestone_time_occasion/context_foreign_country_place") ContextTravelingAbroad(),
    // @Json(name = "runestone_time_occasion/context_wake_up") ContextWakeUp(),
    // @Json(name = "cover_status") CoverStatus(),
    // @Json(name = "night_mode_v3") DarkMode(),
    // @Json(name = "during_call_v3") DuringCall(),
    // @Json(name = "samsung_health_during_exercise_v3") DuringExercise(),
    // @Json(name = "samsung_health_exercise_ended") ExerciseEnded(),
    // @Json(name = "samsung_health_during_exercise_when_starting_v3") ExerciseStarted(),
    // @Json(name = "fold_state_v3") FoldingStatus(),
    // @Json(name = "launch_game_v3") GamePlayed(),
    // @Json(name = "calling_v3") IncomingCall(),
    // @Json(name = "plugin_gps_location_v3") Location(),
    // @Json(name = "media_played") MediaPlayed(),
    // @Json(name = "message_received") MessageReceived(),
    // @Json(name = "mobile_data") MobileData(),
    // @Json(name = "mode_condition") ModeActive(),
    // @Json(name = "nfc_tagged_v3") NfcTagged(),
    @Json(name = "notification_with_keyword_v3") NotificationReceived,
    // @Json(name = "sleep_schedule") SleepSchedule(),
    // @Json(name = "ringer_mode_v3") SoundMode(),
    // @Json(name = "specific_time_v3") SpecificTime(),
    // @Json(name = "start_from_share_panel") StartFromSharePanel(),
    // @Json(name = "manual_execute") StartManually(),
    // @Json(name = "time_v3") TimePeriod(),
    // @Json(name = "unlock_with_finger_print") UnlockWithFingerprint(),
    // @Json(name = "wifi_on_sdk3") Wifi(),
    // @Json(name = "specify_wifi_v3") WifiNetwork(),
    // @Json(name = "wifi_rssi_v3") WifiStrength(),
    // @Json(name = "connected_headset_v3") WiredHeadphones(),
    // @Json(name = "watch_wearing_status_any") WatchWearingStatus("com.samsung.wearable.watchuniteplugin"),
    // @Json(name = "launch_app") LegacyAppOpened(),
    // @Json(name = "plugged_battery") LegacyBatteryPlugged(),
    // @Json(name = "calling") LegacyCalling(),
    // @Json(name = "runestone_time_occasion/context_home_place") LegacyContextHome(),
    // @Json(name = "runestone_time_occasion/context_work_place") LegacyContextWork(),
    // @Json(name = "plugin_gps_location_only_arrived") LegacyLocationArrived(),
    // @Json(name = "message_from_someone") LegacyMessageFromSomeone(),
    // @Json(name = "message_include_keyword") LegacyMessageIncludingKeywords(),
    // @Json(name = "condition_tag_ltw_connected") LinkToWindow("com.samsung.android.mdx"),
    // @Json(name = "dex_mode_on_v3") LegacySamsungDex(),
    // @Json(name = "samsung_dex_condition") SamsungDesktopWindowing("com.sec.android.app.launcher"),
    // @Json(name = "mode_and_routine_condition_tag_event_ticket") SamsungPayEventTicket("com.samsung.android.spay"),
    // @Json(name = "hotspot_condition_tag") HotspotActive("com.android.settings"),
    // @Json(name = "") Unknown(""),
}

/**
 * Full catalog of action tags extracted from `com.samsung.android.app.routines`
 * (One UI 9.0 / Modes and Routines v5.1.02.9).
 *
 * Unused entries are commented out because Moshi's consumer ProGuard rules (`moshi.pro`)
 * retain every enum constant on `@JsonClass(generateAdapter = false)` enums under R8,
 * so keeping unused entries active bloats the release DEX and `EnumJsonAdapter` scan.
 * Uncomment any entry as needed.
 */
@JsonClass(generateAdapter = false)
internal enum class ActionTag(
    val packageName: String = SamsungRoutineHelper.SAMSUNG_ROUTINES_PACKAGE,
) {
    // @Json(name = "adaptive_brightness") AdaptiveBrightness(),
    // @Json(name = "adjust_date_time") AdjustDataAndTime(),
    // @Json(name = "app_settings_control") AppSettingsControl(),
    // @Json(name = "ai_summary_text") AiTextSummary(),
    // @Json(name = "ai_translate_text") AiTextTranslate(),
    // @Json(name = "ai_correction_text") AiTextCorrection(),
    // @Json(name = "ai_converting_tone_text") AiTextConvertTone(),
    // @Json(name = "ai_text_to_sticker") AiTextToImage(),
    // @Json(name = "airplane_mode_on_v3") AirplaneMode(),
    // @Json(name = "auto_data_sync_v3") AutoSyncData(),
    // @Json(name = "sound_sdk3") BeepOnce(),
    // @Json(name = "bixby_quick_command_v3") BixbyQuickCommand(),
    // @Json(name = "bixby_text_command_v3") BixbyTextCommand(),
    // @Json(name = "bixby_voice_wake_up_v3") BixbyWakeUp(),
    // @Json(name = "bluetooth_on_v3") Bluetooth(),
    // @Json(name = "brightness_v3") Brightness(),
    // @Json(name = "close_app_v3") CloseApp(),
    // @Json(name = "confirmation_action") ConfirmBeforeNextAction(),
    // @Json(name = "connect_bluetooth") ConnectBluetooth(),
    // @Json(name = "control_smartthings_not_reversible") ControlSmartThings(),
    // @Json(name = "control_smartthings") ControlSmartThingsForMode(),
    // @Json(name = "copy_to_clipboard_text") CopyToClipboardText(),
    // @Json(name = "cover_screen_adaptive_brightness") CoverScreenAdaptiveBrightness(),
    // @Json(name = "cover_screen_brightness") CoverScreenBrightness(),
    // @Json(name = "cover_screen_motion_smoothness_v3") CoverScreenMotionSmoothness("com.android.settings"),
    // @Json(name = "dark_mode_v3") DarkMode(),
    // @Json(name = "wallpaper_apply_dark_mode") DimWallpaperWhenDarkModeIsOn(),
    // @Json(name = "disconnect_bluetooth") DisconnectBluetooth(),
    // @Json(name = "dnd_mode_on_v3") Dnd(),
    // @Json(name = "flashlight") Flashlight(),
    // @Json(name = "font_size_v3") FontSize(),
    // @Json(name = "get_airplane_mode_status") GetAirplaneModeStatus(),
    // @Json(name = "get_android_auto_connection_status") GetAndroidAutoConnectionStatus(),
    // @Json(name = "get_auto_rotation_status") GetAutoRotationStatus(),
    // @Json(name = "get_battery_level") GetBatteryLevel(),
    // @Json(name = "get_bluetooth_status") GetBluetoothStatus(),
    // @Json(name = "get_charging_status") GetChargingStatus(),
    // @Json(name = "get_clipboard_text") GetClipboardText(),
    // @Json(name = "get_available_memory") GetAvailableMemory(),
    // @Json(name = "get_available_storage") GetAvailableStorage(),
    // @Json(name = "get_connected_bluetooth_device") GetConnectedBluetoothDevice(),
    // @Json(name = "get_connected_device_battery_level") GetConnectedDeviceBatteryLevel(),
    // @Json(name = "get_connected_device_charging_status") GetConnectedDeviceChargingStatus(),
    // @Json(name = "get_current_context_status") GetCurrentContext(),
    // @Json(name = "get_current_mode") GetCurrentMode(),
    // @Json(name = "get_currently_running_routine") GetCurrentlyRunningRoutine(),
    // @Json(name = "get_d_day") GetDDay(),
    // @Json(name = "get_daily_activity_calorie") GetDailyActivityCalorie(),
    // @Json(name = "get_daily_step_count") GetDailyStepCount(),
    // @Json(name = "get_dark_mode_status") GetDarkModeStatus(),
    // @Json(name = "get_current_date_time") GetDateAndTime(),
    // @Json(name = "get_details") GetDetailsFromData(),
    // @Json(name = "get_eta_to_location") GetEtaToLocation(),
    // @Json(name = "get_exercise_calorie") GetExerciseCalorie(),
    // @Json(name = "get_exercise_status") GetExerciseStatus(),
    // @Json(name = "get_fine_particulate_matter") GetFineParticulateMatter(),
    // @Json(name = "get_fine_particulate_matter_level") GetFineParticulateMatterLevel(),
    // @Json(name = "get_humidity") GetHumidity(),
    // @Json(name = "get_mobile_data_status") GetMobileDataStatus(),
    // @Json(name = "get_mobile_data_usage") GetMobileDataUsage(),
    // @Json(name = "get_mobile_hotspot_status") GetMobileHotspotStatus(),
    // @Json(name = "get_particulate_matter") GetParticulateMatter(),
    // @Json(name = "get_particulate_matter_level") GetParticulateMatterLevel(),
    // @Json(name = "get_power_saving_status") GetPowerSavingStatus(),
    // @Json(name = "get_precipitation_probability") GetPrecipitationProbability(),
    // @Json(name = "get_screenshot") GetRecentScreenshots(),
    // @Json(name = "get_shared_content") GetSharedContent(),
    // @Json(name = "get_smart_view_connection_status") GetSmartViewConnectionStatus(),
    // @Json(name = "get_snowfall_probability") GetSnowfallProbability(),
    // @Json(name = "get_sound_mode_status") GetSoundModeStatus(),
    // @Json(name = "get_temperature") GetTemperature(),
    // @Json(name = "get_data_from_external") GetDataFromExternal(),
    // @Json(name = "get_weather_narrative") GetWeatherNarrative(),
    // @Json(name = "get_weather_status") GetWeatherStatus(),
    // @Json(name = "get_wifi_connection_info") GetWifiConnectionInfo(),
    // @Json(name = "get_wifi_status") GetWifiStatus(),
    // @Json(name = "get_wifi_strength") GetWifiStrength(),
    // @Json(name = "get_wired_headphone_status") GetWiredHeadphoneStatus(),
    // @Json(name = "connect_url_sdk3") GoToWebsite(),
    // @Json(name = "gray_scale") GrayScale(),
    // @Json(name = "hard_key_v3") HardKey(),
    // @Json(name = "hotspot_on_v3") Hotspot(),
    // @Json(name = "if_action") IfAction(),
    // @Json(name = "if_action_sub_else") IfActionSubElse(),
    // @Json(name = "if_action_sub_end_if") IfActionSubEndIf(),
    // @Json(name = "trust_lock") KeepYourPhoneUnlocked(),
    // @Json(name = "gps_on_v3") Location(),
    // @Json(name = "lockscreen_shortcut_v3") LockscreenShortcut(),
    // @Json(name = "mobile_data_on_v3") MobileData(),
    // @Json(name = "motion_smoothness_v3") MotionSmoothness("com.android.settings"),
    // @Json(name = "motion_smoothness_and_screen_resolution_v3") MotionSmoothnessAndScreenResolution(),
    // @Json(name = "move_to_trash") MoveToTrash(),
    // @Json(name = "multi_window_tray_v3") MultiWindowTray(),
    // @Json(name = "instant_session_v3") MusicShare(),
    // @Json(name = "mobile_network_mode_setting_v3") NetworkMode(),
    // @Json(name = "nfc_on_off") Nfc(),
    // @Json(name = "launch_app_v3") OpenApp(),
    // @Json(name = "app_pair") OpenAppPair(),
    // @Json(name = "parse_json_string") ParseJsonString(),
    // @Json(name = "play_media_v3") PlayMedia(),
    // @Json(name = "quick_decline_message_v3") QuickDeclineMessage(),
    // @Json(name = "read_notifications") ReadNotificationAloud(),
    // @Json(name = "text_to_speech") ReadTextAloud(),
    // @Json(name = "suspend_app") RestrictAppUsage(),
    // @Json(name = "screen_layout_and_zoom_v3") ScreenLayoutAndZoom(),
    // @Json(name = "rotation_screen_v3") ScreenOrientation(),
    // @Json(name = "screen_resolution_v3") ScreenResolution("com.android.settings"),
    // @Json(name = "screen_timeout_v3") ScreenTimeout(),
    // @Json(name = "screen_zoom_v3") ScreenZoom(),
    // @Json(name = "send_message") SendMessage(),
    // @Json(name = "separate_app_sound_v3") SeparateAppSound(),
    // @Json(name = "share_image") ShareImage(),
    // @Json(name = "show_action_list") ShowActionList(),
    // @Json(name = "custom_notification_v3") ShowCustomNotification(),
    // @Json(name = "show_custom_popup") ShowCustomPopup(),
    // @Json(name = "show_image") ShowImage(),
    // @Json(name = "show_wifi_qr_code") ShowWifiQrCode(),
    // @Json(name = "spotify_playlist_v3") SpotifyPlaylists(),
    @Json(name = "mode_action") TurnOnMode,
    // @Json(name = "vibrate_once") VibrateOnce(),
    // @Json(name = "video_enhancer_v3") VideoBrightness(),
    // @Json(name = "delay_action") WaitBeforeNextAction(),
    // @Json(name = "wear|dnd") WearDnd(),
    // @Json(name = "wear|power_saving") WearPowerSaving(),
    // @Json(name = "wifi_on_sdk3") Wifi(),
    // @Json(name = "ride_request") RideRequest(),
    // @Json(name = "capture_view_hierarchy") CaptureViewHierarchy(),
    // @Json(name = "auto_fill") AutoFill(),
    // @Json(name = "gemini_nano_model_download") GeminiNanoModelDownload(),
    // @Json(name = "find_and_tap_item") FindAndTapItem(),
    // @Json(name = "motion_smoothness_v3") LegacyMotionSmoothnessV3(),
    // @Json(name = "cover_screen_motion_smoothness_v3") LegacyCoverScreenMotionSmoothness(),
    // @Json(name = "aod_on") LegacyAod(),
    // @Json(name = "blue_light_filter_on") LegacyBlueLightFilter(),
    // @Json(name = "preload_close_app") LegacyCloseApp(),
    // @Json(name = "color_adjustment") LegacyColorAdjustment(),
    // @Json(name = "dialing_keypad_tones") LegacyDialingKeypadTone(),
    // @Json(name = "flash") LegacyFlashlight(),
    // @Json(name = "keyboard_sound") LegacyKeyboardSound(),
    // @Json(name = "keyboard_vibration") LegacyKeyboardVibration(),
    // @Json(name = "launch_app") LegacyLaunchApp(),
    // @Json(name = "lockscreen_shortcut") LegacyLockScreenShortcut(),
    // @Json(name = "media_volume") LegacyMediaVolume(),
    // @Json(name = "motion_smoothness") LegacyMotionSmoothness(),
    // @Json(name = "nfc_on") LegacyNfc(),
    // @Json(name = "notification_tts") LegacyReadNotificationAloud(),
    // @Json(name = "rotation_screen") LegacyScreenOrientation(),
    // @Json(name = "screen_timeout") LegacyScreenTimeout(),
    // @Json(name = "device_control") LegacySmartThingsControlDevice(),
    // @Json(name = "run_a_scene") LegacySmartThingsRunScene(),
    // @Json(name = "volume") LegacySoundModeAndVolume(),
    // @Json(name = "dolby_atmos") LegacyDolbyAtmos(),
    // @Json(name = "legacy_preload_color_adjustment_v3") LegacyPreloadColorAdjustmentV3(),
    // @Json(name = "com.samsung.android.app.routineplus/shortcut") TouchMacro("com.samsung.android.app.routineplus"),
    // @Json(name = "aod_main_setting") AlwaysOnDisplay("com.samsung.android.app.aodservice"),
    // @Json(name = "answer_using_speaker_toggle") AnswerUsingSpeaker("com.samsung.android.app.telephonyui"),
    // @Json(name = "sec_unlock_with_biometrics") Biometrics("com.android.settings"),
    // @Json(name = "routine_action_cmc") CallAndTextOnOtherDevices("com.samsung.android.mdecservice"),
    // @Json(name = "action_change_watchface") ChangeWatchFace(""),
    // @Json(name = "samsung_keyboard_clear_clipboard") ClearClipboard("com.samsung.android.honeyboard"),
    // @Json(name = "dolby") DolbyAtmos("com.sec.android.app.soundalive"),
    // @Json(name = "edge_lighting_v3") EdgeLighting("com.android.systemui"),
    // @Json(name = "action_tag_ltw_connection") LinkToWindows("com.samsung.android.mdx"),
    // @Json(name = "live_translate") LiveTranslate("com.samsung.android.incallui"),
    // @Json(name = "Secure Wi-Fi") SecureWifi("com.samsung.android.fast"),
    // @Json(name = "edge_panel") OldEdgePanel("com.samsung.android.app.cocktailbarservice"),
    // @Json(name = "qs_visibility_state") QuickShare("com.samsung.android.app.sharelive"),
    // @Json(name = "as_vibrate_while_ringing") VibrateWhileRinging("com.android.settings"),
    // @Json(name = "accessibility_amplify_ambient_sound") AmplifyAmbientSoundAccessibility("com.samsung.accessibility"),
    // @Json(name = "screen_resolution_v3") LegacyScreenResolution(),
    // @Json(name = "accessibility_color_correction") LegacyColorCorrection("com.samsung.accessibility"),
    // @Json(name = "accessibility_extra_dim") LegacyExtraDim("com.samsung.accessibility"),
    // @Json(name = "accessibility_sound_balance") LegacySoundBalance("com.samsung.accessibility"),
    // @Json(name = "command://com.samsung.accessibility.command/AmplifyAmbientSoundRoutine") LegacyCommandAmplifyAmbientSound(),
    // @Json(name = "command://com.samsung.accessibility.command/camera_light") LegacyCommandCameraFlash(),
    // @Json(name = "command://com.samsung.accessibility.command/ColorCorrectionRoutine") LegacyCommandColorCorrection(),
    // @Json(name = "command://com.samsung.accessibility.command/ColorLensRoutine") LegacyCommandColorFilter(),
    // @Json(name = "command://com.samsung.accessibility.command/toggle_inversion_preference") LegacyCommandColorInversion(),
    // @Json(name = "command://com.samsung.accessibility.command/LiveCaptionRoutine") LegacyCommandLiveCaption(),
    // @Json(name = "command://com.samsung.accessibility.command/mono_audio_support_dual_spk_key") LegacyCommandMonoAudio(),
    // @Json(name = "command://com.samsung.accessibility.command/MuteAllSoundsRoutine") LegacyCommandMuteAllSound(),
    // @Json(name = "command://com.samsung.accessibility.command/screen") LegacyCommandScreenFlash(),
    // @Json(name = "aircommand_open_with_pen") OpenWithPen("com.samsung.android.service.aircommand"),
    // @Json(name = "spen_digitizer") SPen("com.samsung.android.service.aircommand"),
    // @Json(name = "start_stopwatch") StartStopWatch("com.sec.android.app.clockpackage"),
    // @Json(name = "start_timer") StartTimer("com.sec.android.app.clockpackage"),
    // @Json(name = "turn_on") TurnOnAlarm("com.sec.android.app.clockpackage"),
    // @Json(name = "turn_off") TurnOffAlarm("com.sec.android.app.clockpackage"),
    // @Json(name = "dc_power_mode_action") PowerSavingMode("com.samsung.android.lool"),
    // @Json(name = "dc_fast_cable_charging") FastWiredCharging("com.samsung.android.lool"),
    // @Json(name = "dc_super_fast_cable_charging") SuperFastWiredCharging("com.samsung.android.lool"),
    // @Json(name = "dc_fast_wireless_charging") FastWirelessCharging("com.samsung.android.lool"),
    // @Json(name = "dc_enhanced_processing") EnhancedProcessing("com.samsung.android.lool"),
    // @Json(name = "dc_processing_speed") ProcessingSpeed("com.samsung.android.lool"),
    // @Json(name = "dc_protect_battery") ProtectBattery("com.samsung.android.lool"),
    // @Json(name = "dc_optimize_now") Optimize("com.samsung.android.lool"),
    // @Json(name = "dc_perf_profile") PerformanceProfile("com.samsung.android.lool"),
    // @Json(name = "upsm_on") LegacyPowerSavingMode("com.samsung.android.lool"),
    // @Json(name = "fast_cable_charging") LegacyFastWiredCharging("com.samsung.android.lool"),
    // @Json(name = "super_fast_cable_charging") LegacySuperFastWiredCharging("com.samsung.android.lool"),
    // @Json(name = "fast_wireless_charging") LegacyFastWirelessCharging("com.samsung.android.lool"),
    // @Json(name = "enhanced_processing") LegacyEnhancedProcessing("com.samsung.android.lool"),
    // @Json(name = "processing_speed") LegacyProcessingSpeed("com.samsung.android.lool"),
    // @Json(name = "protect_battery") LegacyProtectBattery("com.samsung.android.lool"),
    // @Json(name = "samsung_dex") LegacyDex("com.sec.android.desktopmode.uiservice"),
    // @Json(name = "samsung_dex") LegacyNewDex("com.sec.android.app.launcher"),
    // @Json(name = "dc_power_mode_action") ChnPowerSavingMode("com.samsung.android.sm_cn"),
    // @Json(name = "dc_fast_cable_charging") ChnFastWiredCharging("com.samsung.android.sm_cn"),
    // @Json(name = "dc_super_fast_cable_charging") ChnSuperFastWiredCharging("com.samsung.android.sm_cn"),
    // @Json(name = "dc_fast_wireless_charging") ChnFastWirelessCharging("com.samsung.android.sm_cn"),
    // @Json(name = "dc_enhanced_processing") ChnEnhancedProcessing("com.samsung.android.sm_cn"),
    // @Json(name = "dc_processing_speed") ChnProcessingSpeed("com.samsung.android.sm_cn"),
    // @Json(name = "dc_protect_battery") ChnProtectBattery("com.samsung.android.sm_cn"),
    // @Json(name = "upsm_on") ChnLegacyPowerSavingMode("com.samsung.android.sm_cn"),
    // @Json(name = "fast_cable_charging") ChnLegacyFastWiredCharging("com.samsung.android.sm_cn"),
    // @Json(name = "super_fast_cable_charging") ChnLegacySuperFastWiredCharging("com.samsung.android.sm_cn"),
    // @Json(name = "fast_wireless_charging") ChnLegacyFastWirelessCharging("com.samsung.android.sm_cn"),
    // @Json(name = "enhanced_processing") ChnLegacyEnhancedProcessing("com.samsung.android.sm_cn"),
    // @Json(name = "processing_speed") ChnLegacyProcessingSpeed("com.samsung.android.sm_cn"),
    // @Json(name = "protect_battery") ChnLegacyProtectBattery("com.samsung.android.sm_cn"),
    // @Json(name = "edge_panel_routine_v3") EdgePanel("com.sec.android.app.launcher"),
    // @Json(name = "samsung_external_dex_action") SamsungWirelessDesktopWindowing("com.sec.android.app.launcher"),
    // @Json(name = "samsung_internal_dex_action") SamsungInternalDesktopWindowing("com.sec.android.app.launcher"),
    // @Json(name = "change_home_screen_wallpaper") ChangeHomeScreenWallpaper("com.samsung.android.app.dressroom"),
    // @Json(name = "change_home_screen_wallpaper_main") ChangeHomeScreenWallpaperFoldMain("com.samsung.android.app.dressroom"),
    // @Json(name = "change_lock_screen_wallpaper") ChangeLockScreenWallpaper("com.samsung.android.app.dressroom"),
    // @Json(name = "change_lock_screen_wallpaper_main") ChangeLockScreenWallpaperFoldMain("com.samsung.android.app.dressroom"),
    // @Json(name = "change_lock_screen_wallpaper_profile") ChangeLockScreenProfile("com.samsung.android.app.dressroom"),
    // @Json(name = "change_lock_screen_wallpaper_profile_main") ChangeLockScreenProfileFoldMain("com.samsung.android.app.dressroom"),
    // @Json(name = "change_cover_screen_clockface") ChangeCoverScreenWallpaper("com.samsung.android.app.dressroom"),
    // @Json(name = "accessibility_amplify_ambient_sound") AmplifyAmbientSound("com.android.settings"),
    // @Json(name = "accessibility_camera_flash") CameraFlash("com.android.settings"),
    // @Json(name = "accessibility_color_correction") ColorCorrection("com.android.settings"),
    // @Json(name = "accessibility_color_filter") ColorFilter("com.android.settings"),
    // @Json(name = "accessibility_color_inversion") ColorInversion("com.android.settings"),
    // @Json(name = "connect_vpn") ConnectVpn("com.android.settings"),
    // @Json(name = "disconnect_vpn") DisconnectVpn("com.android.settings"),
    // @Json(name = "data_saver_routine") DataSaver("com.android.settings"),
    // @Json(name = "as_dialing_keypad_tones") DialingKeypadTone("com.android.settings"),
    // @Json(name = "accessibility_extra_dim") ExtraDim("com.android.settings"),
    // @Json(name = "sec_eye_comfort_shield_routine") EyeComfortShield("com.android.settings"),
    // @Json(name = "routine_font_style_tag") FontStyle("com.android.settings"),
    // @Json(name = "as_keyboard_sound") KeyboardSound("com.android.settings"),
    // @Json(name = "as_keyboard_vibration") KeyboardVibration("com.android.settings"),
    // @Json(name = "LifeStyle/DND") LifestyleDnd("com.android.settings"),
    // @Json(name = "accessibility_live_caption") LiveCaption("com.android.settings"),
    // @Json(name = "as_media_volume") MediaVolume("com.android.settings"),
    // @Json(name = "accessibility_mono_audio") MonoAudio("com.android.settings"),
    // @Json(name = "accessibility_mute_all_sounds") MuteAllSound("com.android.settings"),
    // @Json(name = "accessibility_screen_flash") ScreenFlash("com.android.settings"),
    // @Json(name = "accessibility_sound_balance") SoundBalance("com.android.settings"),
    // @Json(name = "as_volume") SoundModeAndVolume("com.android.settings"),
    // @Json(name = "sec_touch_sensitivity") TouchSensitivity("com.android.settings"),
    // @Json(name = "pd_settings") PrivacyDisplaySettings("com.android.settings"),
    // @Json(name = "ambient") BudsAmbient("com.samsung.accessory.popcornmgr"),
    // @Json(name = "equalizer") BudsEqualizer("com.samsung.accessory.popcornmgr"),
    // @Json(name = "gaming_mode") BudsGamingMode("com.samsung.accessory.popcornmgr"),
    // @Json(name = "notifications") BudsNotifications("com.samsung.accessory.popcornmgr"),
    // @Json(name = "neobean_equalizer") BudsLiveEqualizer("com.samsung.accessory.neobeanmgr"),
    // @Json(name = "neobean_noise_reduction") BudsLiveNoiseReduction("com.samsung.accessory.neobeanmgr"),
    // @Json(name = "attic_equalizer") BudsProEqualizer("com.samsung.accessory.atticmgr"),
    // @Json(name = "attic_gaming_mode") BudsProGamingMode("com.samsung.accessory.atticmgr"),
    // @Json(name = "attic_noise_controls") BudsProNoiseControls("com.samsung.accessory.atticmgr"),
    // @Json(name = "berry_equalizer") Buds2Equalizer("com.samsung.accessory.berrymgr"),
    // @Json(name = "berry_gaming_mode") Buds2GamingMode("com.samsung.accessory.berrymgr"),
    // @Json(name = "berry_noise_controls") Buds2NoiseControls("com.samsung.accessory.berrymgr"),
    // @Json(name = "zenith_gaming_mode") Buds2ProGamingMode("com.samsung.accessory.zenithmgr"),
    // @Json(name = "zenith_noise_controls") Buds2ProNoiseControls("com.samsung.accessory.zenithmgr"),
    // @Json(name = "jelly_equalizer") Buds3Equalizer("com.samsung.accessory.jellymgr"),
    // @Json(name = "jelly_noise_controls") Buds3NoiseControls("com.samsung.accessory.jellymgr"),
    // @Json(name = "paran_equalizer") Buds3ProEqualizer("com.samsung.accessory.paranmgr"),
    // @Json(name = "paran_noise_controls") Buds3ProNoiseControls("com.samsung.accessory.paranmgr"),
    // @Json(name = "handel_equalizer") Buds4Equalizer("com.samsung.accessory.budsunitemgr"),
    // @Json(name = "handel_noise_controls") Buds4NoiseControls("com.samsung.accessory.budsunitemgr"),
    // @Json(name = "bach_equalizer") Buds4ProEqualizer("com.samsung.accessory.budsunitemgr"),
    // @Json(name = "bach_noise_controls") Buds4ProNoiseControls("com.samsung.accessory.budsunitemgr"),
    // @Json(name = "appfunction://com.samsung.android.app.calendar.crossapp#CrossAppEvent_createEvent") LegacyCreateEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.app.calendar.crossapp#CrossAppEvent_updateEvent") LegacyUpdateEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.app.calendar.crossapp#CrossAppEvent_findEvents") LegacyFindEvents("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.app.calendar.crossapp#CrossAppEvent_showEvent") LegacyShowEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.calendar#calendar_createEvent") CreateEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.calendar#calendar_updateEvent") UpdateEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.calendar#calendar_showEvent") ShowEvent("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.samsung.android.calendar#calendar_findEvents") FindEvents("com.samsung.android.calendar"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_createAlarm") CreateAlarm("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_updateAlarm") UpdateAlarm("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_findAlarms") FindAlarms("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_startStopwatch") StartStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_stopStopwatch") StopStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage#clock_resetStopwatch") ResetStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage.crossappactions#StopwatchCrossAppFunctions_startStopwatch") LegacyStartStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage.crossappactions#StopwatchCrossAppFunctions_stopStopwatch") LegacyStopStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.app.clockpackage.crossappactions#StopwatchCrossAppFunctions_resetStopwatch") LegacyResetStopWatchAppFunction("com.sec.android.app.clockpackage"),
    // @Json(name = "appfunction://com.sec.android.gallery3d#photos_findMediaItems") FindMediaItems("com.sec.android.gallery3d"),
    // @Json(name = "appfunction://com.samsung.android.app.notes#notes_createNote") CreateNote("com.samsung.android.app.notes"),
    // @Json(name = "appfunction://com.samsung.android.app.notes#notes_updateNote") UpdateNote("com.samsung.android.app.notes"),
    // @Json(name = "appfunction://com.samsung.android.app.notes#notes_showNote") ShowNote("com.samsung.android.app.notes"),
    // @Json(name = "appfunction://com.samsung.android.app.notes#notes_findNotes") FindNotes("com.samsung.android.app.notes"),
    // @Json(name = "appfunction://com.samsung.android.app.reminder#tasks_createTask") CreateTask("com.samsung.android.app.reminder"),
    // @Json(name = "appfunction://com.samsung.android.app.reminder#tasks_updateTask") UpdateTask("com.samsung.android.app.reminder"),
    // @Json(name = "appfunction://com.samsung.android.app.reminder#tasks_showTask") ShowTask("com.samsung.android.app.reminder"),
    // @Json(name = "appfunction://com.samsung.android.app.reminder#tasks_findTasks") FindTasks("com.samsung.android.app.reminder"),
    // @Json(name = "start_now_brief_action") START_NOW_BRIEF(),
    // @Json(name = "start_audio_brief_action") START_AUDIO_BRIEF(),
    // @Json(name = "") Unknown(""),
}

@JsonClass(generateAdapter = false)
internal enum class ParamKey {
    @Json(name = "keyword_match_operator")
    KEYWORD_MATCH_OPERATOR,

    @Json(name = "packages_parameter")
    PACKAGES_PARAMETER,

    @Json(name = "keyword")
    KEYWORD,

    @Json(name = "mode_id")
    MODE_ID,

    @Json(name = "mode_status")
    MODE_STATUS,

    // Unused so Samsung Modes & Routines resolves the localized mode name from `mode_id`,
    // and commented out to prevent R8 retention via Moshi's consumer ProGuard rules.
    // @Json(name = "mode_name") MODE_NAME,
}

@Suppress("unused")
internal enum class KeywordMatchOperator(val value: String) {
    ANY("any_match_operator"),
    ALL("all_match_operator"),
}

@Suppress("unused")
internal enum class PresetModeUuid(val id: Long) {
    BEDTIME(100L),
    DRIVING(101L),
    WORKOUT(102L),
    HOME(103L),
    WORK(104L),
    THEATER(105L),
    GAME(106L);

    val idString: String
        get() = id.toString()
}

internal enum class ModeStatus(val value: String) {
    OFF("0"),
    ON("1"),
}

@JsonClass(generateAdapter = true)
internal data class RoutineFileHeader(
    val version: RoutineFileVersion,
    @param:Json(name = "valid_state") val validState: String,
    @param:Json(name = "body_size") val bodySize: Int,
    @param:Json(name = "footer_size") val footerSize: Int,
    val description: String = "tempDescription",
)

@JsonClass(generateAdapter = true)
internal data class RoutineFileFooter(
    @param:Json(name = "resource_table") val resourceTable: List<ShareResourceTableItem> = emptyList(),
)

@JsonClass(generateAdapter = true)
internal data class ShareResourceTableItem(
    @param:Json(name = "resource_key") val resourceKey: String,
    @param:Json(name = "resource_extension") val resourceExtension: String,
    @param:Json(name = "resource_byte_array_string") val resourceByteArrayString: String,
)

@JsonClass(generateAdapter = true)
internal data class JsonRoutine(
    @param:Json(name = "data_format_type") val dataFormatType: DataFormatType? = null,
    val version: String = SCHEMA_VERSION,
    val uuid: String = "0",
    val name: String,
    val icon: Int = DEFAULT_ICON,
    @param:Json(name = "icon_color") val iconColor: Int? = DEFAULT_ICON_COLOR,
    @param:Json(name = "icon_image") val iconImage: String? = NO_ICON_IMAGE,
    @param:Json(name = "icon_emoji") val iconEmoji: String? = "",
    @param:Json(name = "is_recovery_off") val isRecoveryOff: Boolean? = false,
    @param:Json(name = "scheduled_end_time") val scheduledEndTime: JsonScheduleEndTime? = null,
    @param:Json(name = "condition_combination_type")
    val conditionCombinationType: ConditionCombinationType? = null,
    val conditions: List<JsonCondition> = emptyList(),
    val actions: List<JsonAction> = emptyList(),
    val attributes: JsonRoutineAttributes? = JsonRoutineAttributes(),
    val tag: String? = null,
    @param:Json(name = "is_enabled") val isEnabled: Boolean? = null,
    val extra: String? = null,
    @param:Json(name = "toggle_time") val toggleTime: Long? = null,
    @param:Json(name = "show_notification") val showNotification: Int? = null,
) {
    companion object {
        const val SCHEMA_VERSION = "1.0.0"
        const val DEFAULT_ICON = 24
        const val DEFAULT_ICON_COLOR = -10302790
        const val NO_ICON_IMAGE = "-1_icon_key"
    }
}

@JsonClass(generateAdapter = true)
internal data class JsonCondition(
    val tag: ConditionTag,
    @param:Json(name = "package") val packageName: String = tag.packageName,
    val uuid: Long = 0L,
    val label: String? = null,
    @param:Json(name = "intent_param") val intentParam: List<JsonParam> = emptyList(),
    @param:Json(name = "is_negative") val isNegative: Int = NOT_NEGATIVE,
    @param:Json(name = "instance_extra") val instanceExtra: String? = "",
    @param:Json(name = "extra_info") val extraInfo: String? = null,
    val version: Int? = null,
) {
    companion object {
        const val NOT_NEGATIVE = -1
    }
}

@JsonClass(generateAdapter = true)
internal data class JsonAction(
    val tag: ActionTag,
    @param:Json(name = "package") val packageName: String = tag.packageName,
    val uuid: Long = 0L,
    val label: String? = null,
    @param:Json(name = "intent_param") val intentParam: List<JsonParam> = emptyList(),
    @param:Json(name = "recovery_param") val recoveryParam: List<JsonParam>? = null,
    @param:Json(name = "is_negative") val isNegative: Int = JsonCondition.NOT_NEGATIVE,
    @param:Json(name = "instance_extra") val instanceExtra: String? = null,
    @param:Json(name = "extra_info") val extraInfo: String? = null,
    val version: Int? = null,
)

@JsonClass(generateAdapter = true)
internal data class JsonParam(
    @param:Json(name = "KEY") val key: ParamKey,
    @param:Json(name = "TYPE") val type: ValueType,
    @param:Json(name = "VALUE") val value: String,
)

@JsonClass(generateAdapter = true)
internal data class JsonRoutineAttributes(
    val type: String? = null,
    val disposable: String? = null,
    @param:Json(name = "raw_data") val rawData: String? = null,
)

@JsonClass(generateAdapter = true)
internal data class JsonScheduleEndTime(
    val type: ScheduledEndTimeType,
    val timeout: Long = 0L,
    val location: String? = null,
    val locationName: String? = null,
)
