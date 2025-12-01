package com.example.bemfacontrol.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.bemfacontrol.R

/**
 * 用于处理你定义的“丢包重试逻辑”：
 * - 发送 msg
 * - 0.5s 后 getmsg 判断是否只是回显（时间戳和 msg 都等于发送的那次）
 * - 如丢包，等待一段时间后重发，最多 N 次（N 和等待时间从 APP 参数设置页读取）
 * - 若失败，回调 onFail，并在配置开启时发系统通知
 */
object BemfaCommandHelper {

    private val mainHandler = Handler(Looper.getMainLooper())

    private const val PREF_NAME = "bemfa_prefs"
    private const val KEY_RETRY_COUNT = "packet_retry_count"
    private const val KEY_RETRY_INTERVAL_SEC = "packet_retry_interval_sec"
    private const val KEY_NOTIFY_REPLY_FAIL = "notify_reply_fail"

    private const val DEFAULT_RETRY_COUNT = 3
    private const val DEFAULT_RETRY_INTERVAL_SEC = 1

    private const val CHANNEL_ID = "bemfa_device_notify"
    private const val NOTIFY_ID_REPLY_FAIL = 1001

    /**
     * 向 topic 发送 msgToSend，并按“丢包流程”重试：
     *
     * onSuccess：确认成功后调用（调用方自己更新状态）
     * onFail：重试多次仍失败
     *
     * maxRetry 参数现在可以传任意值，但真正生效的是 APP 参数设置页中的配置：
     * - 设备丢包重试次数
     * - 设备丢包重试时间(秒)
     */
    fun sendWithRetry(
        context: Context,
        topic: String,
        msgToSend: String,
        maxRetry: Int = 3,
        onSuccess: (lastMsg: String, time: String, unix: Long) -> Unit,
        onFail: (String) -> Unit
    ) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val configuredRetry = sp.getInt(KEY_RETRY_COUNT, DEFAULT_RETRY_COUNT)
        val configuredIntervalSec = sp.getInt(KEY_RETRY_INTERVAL_SEC, DEFAULT_RETRY_INTERVAL_SEC)

        // 最终使用的重试次数和间隔
        val finalMaxRetry = if (configuredRetry <= 0) DEFAULT_RETRY_COUNT else configuredRetry
        val retryDelayMs = (if (configuredIntervalSec <= 0) DEFAULT_RETRY_INTERVAL_SEC else configuredIntervalSec) * 1000L

        // 这里用发送时的“秒”时间戳近似当作发送时间戳（主要用来识别回显）
        val sendUnix = System.currentTimeMillis() / 1000

        fun tryOnce(tryIndex: Int) {
            BemfaApi.postMsg(context, topic, msgToSend) { ok, err ->
                if (!ok) {
                    if (tryIndex >= finalMaxRetry) {
                        mainHandler.post {
                            val msg = err ?: "发送失败"
                            onFail(msg)
                            notifyReplyFailIfEnabled(context, topic, msg)
                        }
                    } else {
                        // 等待一段时间后重发
                        mainHandler.postDelayed({
                            tryOnce(tryIndex + 1)
                        }, retryDelayMs)
                    }
                    return@postMsg
                }

                // 0.5s 后去拉取最新消息，判断是否只是回显
                mainHandler.postDelayed({
                    BemfaApi.fetchLastMsg(context, topic, 1) { ok2, lastMsg, time, unix ->
                        if (!ok2 || unix == null || lastMsg == null) {
                            if (tryIndex >= finalMaxRetry) {
                                mainHandler.post {
                                    val msg = "获取回执失败"
                                    onFail(msg)
                                    notifyReplyFailIfEnabled(context, topic, msg)
                                }
                            } else {
                                mainHandler.postDelayed({
                                    tryOnce(tryIndex + 1)
                                }, retryDelayMs)
                            }
                            return@fetchLastMsg
                        }

                        val equalTime = (unix == sendUnix)
                        val equalMsg = (lastMsg == msgToSend)

                        // 如果时间戳和 msg 都一样，视为“回显”，按丢包处理
                        if (equalTime && equalMsg) {
                            if (tryIndex >= finalMaxRetry) {
                                mainHandler.post {
                                    val msg = "信息发送失败，稍后再试"
                                    onFail(msg)
                                    notifyReplyFailIfEnabled(context, topic, msg)
                                }
                            } else {
                                mainHandler.postDelayed({
                                    tryOnce(tryIndex + 1)
                                }, retryDelayMs)
                            }
                        } else {
                            // 正常业务消息（如“水泵已开启”、“阀门开启中”等）
                            mainHandler.post {
                                onSuccess(lastMsg, time ?: "", unix)
                            }
                        }
                    }
                }, 500)
            }
        }

        tryOnce(1)
    }

    /**
     * 如果“设备回复失败通知”开关为 true，则在通知栏弹出一次通知
     */
    private fun notifyReplyFailIfEnabled(context: Context, topic: String, errMsg: String) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val enabled = sp.getBoolean(KEY_NOTIFY_REPLY_FAIL, true)
        if (!enabled) return

        ensureNotificationChannel(context)

        val devName = BemfaDeviceManager.getDevice(topic)?.name ?: topic

        val notifyText = "设备 $devName 操作失败，请稍后再试"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher) // 你可以换成自己的图标
            .setContentTitle("设备操作失败")
            .setContentText(notifyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notifyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            notify(NOTIFY_ID_REPLY_FAIL, builder.build())
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        if (channel != null) return

        val newChannel = NotificationChannel(
            CHANNEL_ID,
            "设备通知",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "设备操作失败、设备在线/离线等通知"
        }

        manager.createNotificationChannel(newChannel)
    }
}
