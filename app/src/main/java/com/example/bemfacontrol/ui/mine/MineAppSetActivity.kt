package com.example.bemfacontrol.ui.mine

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.bemfacontrol.R

class MineAppSetActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton

    private lateinit var itemMainInterval: LinearLayout
    private lateinit var itemSingleInterval: LinearLayout
    private lateinit var itemRetryCount: LinearLayout
    private lateinit var itemRetryInterval: LinearLayout
    private lateinit var itemNotifySettings: LinearLayout

    private lateinit var tvMainIntervalValue: TextView
    private lateinit var tvSingleIntervalValue: TextView
    private lateinit var tvRetryCountValue: TextView
    private lateinit var tvRetryIntervalValue: TextView
    private lateinit var tvNotifySettingsSummary: TextView

    private val PREF_NAME = "bemfa_prefs"

    // 与其它页面保持一致的 key
    private val KEY_MAIN_INTERVAL = "main_auto_refresh_sec"
    private val KEY_DEVICE_INTERVAL = "device_auto_refresh_sec"

    // 新增的 key
    private val KEY_RETRY_COUNT = "packet_retry_count"
    private val KEY_RETRY_INTERVAL_SEC = "packet_retry_interval_sec"

    private val KEY_NOTIFY_REPLY_FAIL = "notify_reply_fail"
    private val KEY_NOTIFY_OFFLINE = "notify_device_offline"
    private val KEY_NOTIFY_ONLINE = "notify_device_online"
    private val KEY_NOTIFY_EXCEPTION = "notify_device_exception"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        setContentView(R.layout.activity_mine_app_set)

        btnBack = findViewById(R.id.btnBack)
        itemMainInterval = findViewById(R.id.itemMainInterval)
        itemSingleInterval = findViewById(R.id.itemSingleInterval)
        itemRetryCount = findViewById(R.id.itemRetryCount)
        itemRetryInterval = findViewById(R.id.itemRetryInterval)
        itemNotifySettings = findViewById(R.id.itemNotifySettings)

        tvMainIntervalValue = findViewById(R.id.tvMainIntervalValue)
        tvSingleIntervalValue = findViewById(R.id.tvSingleIntervalValue)
        tvRetryCountValue = findViewById(R.id.tvRetryCountValue)
        tvRetryIntervalValue = findViewById(R.id.tvRetryIntervalValue)
        tvNotifySettingsSummary = findViewById(R.id.tvNotifySettingsSummary)

        btnBack.setOnClickListener { finish() }

        val sp = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        // 读取并显示当前配置
        val mainSec = sp.getInt(KEY_MAIN_INTERVAL, 30)
        val deviceSec = sp.getInt(KEY_DEVICE_INTERVAL, 30)
        val retryCount = sp.getInt(KEY_RETRY_COUNT, 3)
        val retryIntervalSec = sp.getInt(KEY_RETRY_INTERVAL_SEC, 1)

        val notifyReplyFail = sp.getBoolean(KEY_NOTIFY_REPLY_FAIL, true)
        val notifyOffline = sp.getBoolean(KEY_NOTIFY_OFFLINE, false)
        val notifyOnline = sp.getBoolean(KEY_NOTIFY_ONLINE, false)
        val notifyException = sp.getBoolean(KEY_NOTIFY_EXCEPTION, false)

        tvMainIntervalValue.text = "${mainSec}s"
        tvSingleIntervalValue.text = "${deviceSec}s"
        tvRetryCountValue.text = "${retryCount}次"
        tvRetryIntervalValue.text = "${retryIntervalSec}s"
        tvNotifySettingsSummary.text = buildNotifySummary(
            notifyReplyFail,
            notifyOffline,
            notifyOnline,
            notifyException
        )

        // 主页面自动更新时间
        itemMainInterval.setOnClickListener {
            showNumberInputDialog(
                title = "主页面自动更新时间(秒)",
                defaultValue = mainSec
            ) { value ->
                sp.edit().putInt(KEY_MAIN_INTERVAL, value).apply()
                tvMainIntervalValue.text = "${value}s"
                Toast.makeText(this, "主页面自动更新时间已设置为 ${value}s", Toast.LENGTH_SHORT).show()
            }
        }

        // 设备页面自动更新时间
        itemSingleInterval.setOnClickListener {
            showNumberInputDialog(
                title = "设备页面自动更新时间(秒)",
                defaultValue = deviceSec
            ) { value ->
                sp.edit().putInt(KEY_DEVICE_INTERVAL, value).apply()
                tvSingleIntervalValue.text = "${value}s"
                Toast.makeText(this, "设备页面自动更新时间已设置为 ${value}s", Toast.LENGTH_SHORT).show()
            }
        }

        // 1. 设备丢包重试次数
        itemRetryCount.setOnClickListener {
            showNumberInputDialog(
                title = "设备丢包重试次数",
                defaultValue = retryCount
            ) { value ->
                val safe = if (value <= 0) 1 else value
                sp.edit().putInt(KEY_RETRY_COUNT, safe).apply()
                tvRetryCountValue.text = "${safe}次"
                Toast.makeText(this, "丢包重试次数已设置为 ${safe} 次", Toast.LENGTH_SHORT).show()
            }
        }

        // 2. 设备丢包重试时间(秒)
        itemRetryInterval.setOnClickListener {
            showNumberInputDialog(
                title = "设备丢包重试时间(秒)",
                defaultValue = retryIntervalSec
            ) { value ->
                val safe = if (value <= 0) 1 else value
                sp.edit().putInt(KEY_RETRY_INTERVAL_SEC, safe).apply()
                tvRetryIntervalValue.text = "${safe}s"
                Toast.makeText(this, "丢包重试时间已设置为 ${safe}s", Toast.LENGTH_SHORT).show()
            }
        }

        // 3. 通知设置
        itemNotifySettings.setOnClickListener {
            showNotifySettingsDialog(
                notifyReplyFail = notifyReplyFail,
                notifyOffline = notifyOffline,
                notifyOnline = notifyOnline,
                notifyException = notifyException
            )
        }
    }

    /**
     * 只允许输入整数的通用弹窗
     */
    private fun showNumberInputDialog(
        title: String,
        defaultValue: Int,
        onResult: (Int) -> Unit
    ) {
        val editText = EditText(this)
        editText.inputType = InputType.TYPE_CLASS_NUMBER
        editText.filters = arrayOf(InputFilter.LengthFilter(5))
        editText.setText(defaultValue.toString())
        editText.setSelection(editText.text.length)

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(editText)
            .setPositiveButton("确定") { _, _ ->
                val text = editText.text.toString().trim()
                if (text.isEmpty()) {
                    Toast.makeText(this, "输入不能为空", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val value = try {
                    text.toInt()
                } catch (e: Exception) {
                    Toast.makeText(this, "请输入有效整数", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                onResult(value)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /**
     * 通知设置弹窗
     */
    private fun showNotifySettingsDialog(
        notifyReplyFail: Boolean,
        notifyOffline: Boolean,
        notifyOnline: Boolean,
        notifyException: Boolean
    ) {
        val sp = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        val view = layoutInflater.inflate(R.layout.dialog_notify_settings, null)
        val cbReplyFail = view.findViewById<android.widget.CheckBox>(R.id.cbNotifyReplyFail)
        val cbOffline = view.findViewById<android.widget.CheckBox>(R.id.cbNotifyOffline)
        val cbOnline = view.findViewById<android.widget.CheckBox>(R.id.cbNotifyOnline)
        val cbException = view.findViewById<android.widget.CheckBox>(R.id.cbNotifyException)
        val btnConfirm = view.findViewById<android.widget.Button>(R.id.btnNotifyConfirm)

        cbReplyFail.isChecked = notifyReplyFail
        cbOffline.isChecked = notifyOffline
        cbOnline.isChecked = notifyOnline
        cbException.isChecked = notifyException

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .create()

        btnConfirm.setOnClickListener {
            val newReplyFail = cbReplyFail.isChecked
            val newOffline = cbOffline.isChecked
            val newOnline = cbOnline.isChecked
            val newException = cbException.isChecked

            sp.edit()
                .putBoolean(KEY_NOTIFY_REPLY_FAIL, newReplyFail)
                .putBoolean(KEY_NOTIFY_OFFLINE, newOffline)
                .putBoolean(KEY_NOTIFY_ONLINE, newOnline)
                .putBoolean(KEY_NOTIFY_EXCEPTION, newException)
                .apply()

            tvNotifySettingsSummary.text = buildNotifySummary(
                newReplyFail, newOffline, newOnline, newException
            )

            Toast.makeText(this, "通知设置已更新", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }

        dialog.show()
    }

    /**
     * 简单把开启的通知类型组合成一句话
     */

    private fun buildNotifySummary(
        replyFail: Boolean,
        offline: Boolean,
        online: Boolean,
        exception: Boolean
    ): String {

        val list = mutableListOf<String>()
        if (replyFail) list.add("回复失败")
        if (offline) list.add("掉线")
        if (online) list.add("上线")
        if (exception) list.add("异常")

        return if (list.isEmpty()) {
            "已关闭"
        } else {
            "已开启：${list.joinToString("、")}"
        }
    }

}
