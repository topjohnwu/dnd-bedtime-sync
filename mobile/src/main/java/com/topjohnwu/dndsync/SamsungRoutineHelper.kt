package com.topjohnwu.dndsync

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SamsungRoutineHelper {
    private const val TAG = "SamsungRoutineHelper"

    private object RoutineSerializer {
        val moshi: Moshi = Moshi.Builder().build()
        val headerAdapter = moshi.adapter(RoutineFileHeader::class.java)
        val footerAdapter = moshi.adapter(RoutineFileFooter::class.java)
        val routineAdapter = moshi.adapter(JsonRoutine::class.java)
        val stringListAdapter = moshi.adapter<List<String>>(
            Types.newParameterizedType(List::class.java, String::class.java),
        )
    }

    const val SAMSUNG_ROUTINES_PACKAGE = "com.samsung.android.app.routines"
    private const val ROUTINE_FILE_HANDLE_ACTIVITY =
        "com.samsung.android.app.routines.ui.share.RoutineFileHandleActivity"
    private const val ROUTINE_MIME_TYPE = "application/vnd.samsung.routines"

    const val SAMSUNG_MODE_ENABLED_KEY = "mode_enabled"
    const val SAMSUNG_MODE_ID_KEY = "mode_id"

    private const val KEYWORD_BEDTIME_ON = "Bedtime ON"
    private const val KEYWORD_BEDTIME_OFF = "Bedtime OFF"
    private const val ROUTINE_TRIGGER_CHANNEL_ID = "samsung_routine_trigger"
    private const val NOTIFICATION_ID_SLEEP_ON = 1001
    private const val NOTIFICATION_ID_SLEEP_OFF = 1002
    private const val NOTIFICATION_TIMEOUT_MS = 1_500L

    private const val HEADER_SIZE_BYTES = 512
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    val isSamsungDevice: Boolean
        get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun isSamsungRoutinesAvailable(context: Context): Boolean =
        isSamsungDevice &&
            runCatching {
                context.packageManager.getPackageInfo(SAMSUNG_ROUTINES_PACKAGE, 0)
            }.isSuccess

    fun isSamsungSleepModeActive(context: Context): Boolean =
        isSamsungDevice &&
            Settings.Global.getString(context.contentResolver, SAMSUNG_MODE_ENABLED_KEY) == "1" &&
            Settings.Global.getString(context.contentResolver, SAMSUNG_MODE_ID_KEY) ==
            PresetModeUuid.BEDTIME.idString

    fun hasPostNotificationsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    fun canPostTriggerNotifications(context: Context): Boolean {
        if (!hasPostNotificationsPermission(context)) return false
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.areNotificationsEnabled()) return false
        val channel = notificationManager.getNotificationChannel(ROUTINE_TRIGGER_CHANNEL_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun openNotificationSettings(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelBlocked = notificationManager.areNotificationsEnabled() &&
            notificationManager.getNotificationChannel(ROUTINE_TRIGGER_CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE

        val intent = if (channelBlocked) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, ROUTINE_TRIGGER_CHANNEL_ID)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }.apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }

    suspend fun launchRoutineImport(context: Context, enableSleep: Boolean): Boolean {
        return try {
            val uri = withContext(Dispatchers.IO) {
                val file = generateRoutineFile(context, enableSleep)
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
            }
            context.grantUriPermission(
                SAMSUNG_ROUTINES_PACKAGE,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )

            fun buildIntent(useExplicitComponent: Boolean): Intent =
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, ROUTINE_MIME_TYPE)
                    if (useExplicitComponent) {
                        setClassName(SAMSUNG_ROUTINES_PACKAGE, ROUTINE_FILE_HANDLE_ACTIVITY)
                    } else {
                        setPackage(SAMSUNG_ROUTINES_PACKAGE)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }

            try {
                context.startActivity(buildIntent(useExplicitComponent = true))
            } catch (_: ActivityNotFoundException) {
                context.startActivity(buildIntent(useExplicitComponent = false))
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to launch Samsung Routine import (enableSleep=$enableSleep)", e)
            false
        }
    }

    fun triggerSleepMode(context: Context, enableSleep: Boolean): Boolean {
        if (!canPostTriggerNotifications(context)) {
            Log.w(
                TAG,
                "Cannot trigger Samsung Sleep mode: notifications or trigger channel disabled",
            )
            return false
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            ROUTINE_TRIGGER_CHANNEL_ID,
            context.getString(R.string.samsung_routine_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)

        // Cancel both IDs so Samsung's NotificationListenerService always sees a fresh post event.
        notificationManager.cancel(NOTIFICATION_ID_SLEEP_ON)
        notificationManager.cancel(NOTIFICATION_ID_SLEEP_OFF)

        val keyword = if (enableSleep) KEYWORD_BEDTIME_ON else KEYWORD_BEDTIME_OFF
        val notification = NotificationCompat.Builder(context, ROUTINE_TRIGGER_CHANNEL_ID)
            .setSmallIcon(R.drawable.bedtime)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(keyword)
            .setSilent(true)
            .setLocalOnly(true)
            .setAutoCancel(true)
            .setTimeoutAfter(NOTIFICATION_TIMEOUT_MS)
            .build()

        val notificationId = if (enableSleep) NOTIFICATION_ID_SLEEP_ON else NOTIFICATION_ID_SLEEP_OFF
        notificationManager.notify(notificationId, notification)
        Log.d(TAG, "Posted silent routine trigger notification: $keyword")
        return true
    }

    private fun getRoutinesSigningKey(context: Context): String? =
        runCatching {
            val packageManager = context.packageManager
            val rawSignature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageManager.getPackageInfo(
                    SAMSUNG_ROUTINES_PACKAGE,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                ).signingInfo?.apkContentsSigners?.firstOrNull()?.toCharsString()
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    SAMSUNG_ROUTINES_PACKAGE,
                    PackageManager.GET_SIGNATURES,
                ).signatures?.firstOrNull()?.toCharsString()
            }
            rawSignature?.take(32)?.takeIf { it.length == 32 }
        }.getOrNull()

    private fun generateRoutineFile(context: Context, enableSleep: Boolean): File {
        val bodyJsonBytes = RoutineSerializer.routineAdapter
            .toJson(buildJsonRoutine(context, enableSleep))
            .toByteArray(Charsets.UTF_8)

        val keyString = getRoutinesSigningKey(context)
        val headerVersion: RoutineFileVersion
        val bodyBytes: ByteArray
        val validState: String

        if (keyString != null) {
            val keyBytes = keyString.toByteArray(Charsets.UTF_8)
            val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(
                    Cipher.ENCRYPT_MODE,
                    SecretKeySpec(keyBytes, "AES"),
                    GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
                )
            }
            val encrypted = cipher.doFinal(bodyJsonBytes)
            bodyBytes = iv + encrypted
            headerVersion = RoutineFileVersion.V2_0
            validState = hmacSha256Hex(bodyBytes, keyBytes)
        } else {
            // Fall back to v1.0 plaintext when the Routines signing cert cannot be queried.
            headerVersion = RoutineFileVersion.V1_0
            bodyBytes = bodyJsonBytes
            validState = ""
        }

        val footerBytes = RoutineSerializer.footerAdapter
            .toJson(RoutineFileFooter())
            .toByteArray(Charsets.UTF_8)
        val header = RoutineFileHeader(
            version = headerVersion,
            validState = validState,
            bodySize = bodyBytes.size,
            footerSize = footerBytes.size,
        )
        val headerJsonBytes = RoutineSerializer.headerAdapter
            .toJson(header)
            .toByteArray(Charsets.UTF_8)

        check(headerJsonBytes.size <= HEADER_SIZE_BYTES) {
            "Routine header exceeds $HEADER_SIZE_BYTES bytes (${headerJsonBytes.size})"
        }
        val headerBlock = ByteArray(HEADER_SIZE_BYTES)
        headerJsonBytes.copyInto(headerBlock)

        val routinesDir = File(context.cacheDir, "routines").apply { mkdirs() }
        val fileName = if (enableSleep) "dnd_sync_sleep_on.rtn" else "dnd_sync_sleep_off.rtn"
        val outFile = File(routinesDir, fileName)

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.putNextEntry(ZipEntry("routine_0"))
            zip.write(headerBlock)
            zip.write(bodyBytes)
            zip.write(footerBytes)
            zip.closeEntry()
        }
        return outFile
    }

    private fun buildJsonRoutine(context: Context, enableSleep: Boolean): JsonRoutine {
        val keyword = if (enableSleep) KEYWORD_BEDTIME_ON else KEYWORD_BEDTIME_OFF
        val component = ComponentName(context, MainActivity::class.java).flattenToShortString()
        val packagesValue = RoutineSerializer.stringListAdapter.toJson(listOf(component))
        val keywordValue = RoutineSerializer.stringListAdapter.toJson(listOf(keyword))

        val condition = JsonCondition(
            tag = ConditionTag.NotificationReceived,
            intentParam = listOf(
                JsonParam(
                    key = ParamKey.KEYWORD_MATCH_OPERATOR,
                    type = ValueType.STRING,
                    value = KeywordMatchOperator.ANY.value,
                ),
                JsonParam(
                    key = ParamKey.PACKAGES_PARAMETER,
                    type = ValueType.LIST_STRING,
                    value = packagesValue,
                ),
                JsonParam(
                    key = ParamKey.KEYWORD,
                    type = ValueType.LIST_STRING,
                    value = keywordValue,
                ),
            ),
        )

        val modeStatus = if (enableSleep) ModeStatus.ON else ModeStatus.OFF
        val action = JsonAction(
            tag = ActionTag.TurnOnMode,
            intentParam = listOf(
                JsonParam(
                    key = ParamKey.MODE_ID,
                    type = ValueType.STRING,
                    value = PresetModeUuid.BEDTIME.idString,
                ),
                JsonParam(
                    key = ParamKey.MODE_STATUS,
                    type = ValueType.STRING,
                    value = modeStatus.value,
                ),
            ),
            instanceExtra = "ORDERING_INDEX&0;OVERLAPPING_COUNT&1",
        )

        val nameRes = if (enableSleep) {
            R.string.samsung_routine_sleep_on_name
        } else {
            R.string.samsung_routine_sleep_off_name
        }
        return JsonRoutine(
            name = context.getString(nameRes),
            conditions = listOf(condition),
            actions = listOf(action),
        )
    }

    private fun hmacSha256Hex(data: ByteArray, key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(key, "HmacSHA256"))
        }
        return mac.doFinal(data).toHexString()
    }
}
