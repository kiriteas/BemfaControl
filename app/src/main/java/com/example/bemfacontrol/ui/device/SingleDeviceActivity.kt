package com.example.bemfacontrol.ui.device

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.BemfaApi
import com.example.bemfacontrol.data.BemfaCommandHelper
import com.example.bemfacontrol.data.BemfaDeviceManager
import com.example.bemfacontrol.model.BemfaDevice
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class SingleDeviceActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var btnRefresh: ImageButton
    private lateinit var tvDeviceName: TextView
    private lateinit var tvDeviceStatus: TextView
    private lateinit var btnBigPower: Button
    private lateinit var btnGroup: Button
    private lateinit var btnRename: Button
    private lateinit var btnTimer: Button
    private lateinit var btnHistory: Button

    private val handler = Handler(Looper.getMainLooper())

    private var deviceTopic: String? = null
    private var device: BemfaDevice? = null

    // 自动刷新参数（从 APP 参数设置页面读取）
    private val PREF_NAME = "bemfa_prefs"
    private val KEY_DEVICE_INTERVAL = "device_auto_refresh_sec"
    private val DEFAULT_INTERVAL_SEC = 30

    /**
     * 自动刷新：
     *  - 不再发送 CheckState
     *  - 只调用 /va/online 接口查询当前设备是否在线
     */
    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            refreshOnlineStatus(showToast = false)

            val sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
            val sec = sp.getInt(KEY_DEVICE_INTERVAL, DEFAULT_INTERVAL_SEC)
            val safeSec = if (sec <= 0) DEFAULT_INTERVAL_SEC else sec
            handler.postDelayed(this, safeSec * 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()
        setContentView(R.layout.activity_single_device)

        btnBack = findViewById(R.id.btnBack)
        btnRefresh = findViewById(R.id.btnRefresh)
        tvDeviceName = findViewById(R.id.tvDeviceName)
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
        btnBigPower = findViewById(R.id.btnBigPower)
        btnGroup = findViewById(R.id.btnGroup)
        btnRename = findViewById(R.id.btnRename)
        btnTimer = findViewById(R.id.btnTimer)
        btnHistory = findViewById(R.id.btnHistory)

        deviceTopic = intent.getStringExtra("device_topic")
        if (deviceTopic.isNullOrBlank()) {
            Toast.makeText(this, "无效设备", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // 从全局管理器获取设备，如果没有则临时构建一个
        device = BemfaDeviceManager.getDevice(deviceTopic!!)
        if (device == null) {
            device = BemfaDevice(
                topic = deviceTopic!!,
                name = deviceTopic!!,
                online = false,
                msg = ""
            )
        }

        updateUI()

        btnBack.setOnClickListener { finish() }

        // 刷新按钮：发送 CheckState 并更新完整状态
        btnRefresh.setOnClickListener {
            refreshSingleDevice(showToast = true)
        }

        // 大电源按钮：丢包重试 + 状态更新逻辑
        btnBigPower.setOnClickListener {
            handlePowerClick()
        }

        // 设备分组（本地分组）
        btnGroup.setOnClickListener {
            showGroupDialog()
        }

        // 修改名称（调用云端 modifyName）
        btnRename.setOnClickListener {
            showRenameDialog()
        }

        btnTimer.setOnClickListener {
            Toast.makeText(this, "定时设置：暂无功能", Toast.LENGTH_SHORT).show()
        }

        // 历史消息：跳转到单独的历史页面（不再弹出对话框）
        btnHistory.setOnClickListener {
            val t = deviceTopic ?: return@setOnClickListener
            val name = device?.name ?: t

            val intent = Intent(this, DeviceHistoryActivity::class.java)
            intent.putExtra("device_topic", t)
            intent.putExtra("device_name", name)
            startActivity(intent)
        }

        // 进入页面时先查一次在线状态
        refreshOnlineStatus(showToast = false)
    }

    override fun onStart() {
        super.onStart()
        // 启动自动刷新（只查在线状态）
        val sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
        val sec = sp.getInt(KEY_DEVICE_INTERVAL, DEFAULT_INTERVAL_SEC)
        val safeSec = if (sec <= 0) DEFAULT_INTERVAL_SEC else sec
        handler.postDelayed(autoRefreshRunnable, safeSec * 1000L)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(autoRefreshRunnable)
    }

    /**
     * 根据当前 device 信息刷新 UI（按钮颜色 + 状态文字）
     */
    private fun updateUI() {
        val d = device ?: return

        tvDeviceName.text = d.name

        if (!d.online) {
            tvDeviceStatus.text = "设备离线"
            tvDeviceStatus.setTextColor(Color.RED)
            btnBigPower.text = "离线"
            btnBigPower.setBackgroundColor(Color.BLACK)
            btnBigPower.setTextColor(Color.WHITE)
            return
        }

        tvDeviceStatus.setTextColor(Color.BLACK)

        val stateText = when (d.state) {
            0 -> "已关闭"
            1 -> "动作中"
            2 -> "已开启"
            else -> "未知"
        }

        tvDeviceStatus.text = "状态：$stateText"

        when (d.state) {
            0 -> {
                btnBigPower.text = "关闭"
                btnBigPower.setBackgroundColor(Color.DKGRAY)
                btnBigPower.setTextColor(Color.WHITE)
            }
            1 -> {
                btnBigPower.text = "动作中"
                btnBigPower.setBackgroundColor(Color.YELLOW)
                btnBigPower.setTextColor(Color.BLACK)
            }
            2 -> {
                btnBigPower.text = "开启"
                btnBigPower.setBackgroundColor(Color.GREEN)
                btnBigPower.setTextColor(Color.WHITE)
            }
            else -> {
                btnBigPower.text = "未知"
                btnBigPower.setBackgroundColor(Color.GRAY)
                btnBigPower.setTextColor(Color.WHITE)
            }
        }
    }

    /**
     * ✅ 只查询设备在线状态（/va/online）
     * 自动刷新 & 进入页面时使用
     */
    private fun refreshOnlineStatus(showToast: Boolean = false) {
        val topic = deviceTopic ?: return

        val sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
        val uid = sp.getString("open_id", "") ?: ""
        val typeStr = sp.getString("device_type", "MQTT") ?: "MQTT"
        val typeCode = if (typeStr == "MQTT") 1 else 3

        if (uid.isBlank()) {
            if (showToast) {
                Toast.makeText(this, "请先在管理页面设置密钥(openID)", Toast.LENGTH_SHORT).show()
            }
            return
        }

        Thread {
            try {
                val urlStr =
                    "https://apis.bemfa.com/va/online?uid=$uid&topic=$topic&type=$typeCode"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                val code = conn.responseCode
                if (code != 200) {
                    if (showToast) {
                        runOnUiThread {
                            Toast.makeText(
                                this,
                                "查询在线状态失败，HTTP $code",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    conn.disconnect()
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val json = JSONObject(sb.toString())
                val resultCode = json.optInt("code", -1)
                if (resultCode != 0) {
                    val msg = json.optString("message", "未知错误")
                    if (showToast) {
                        runOnUiThread {
                            Toast.makeText(
                                this,
                                "在线查询错误：code=$resultCode, $msg",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    return@Thread
                }

                val dataNode = json.opt("data")
                val isOnline = when (dataNode) {
                    is Boolean -> dataNode
                    is String -> dataNode.equals("true", ignoreCase = true)
                    else -> false
                }

                val globalDev = BemfaDeviceManager.getDevice(topic)
                if (globalDev != null) {
                    globalDev.online = isOnline
                    device = globalDev
                } else {
                    device?.online = isOnline
                }

                runOnUiThread {
                    updateUI()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                if (showToast) {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "在线状态查询异常：${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }.start()
    }

    /**
     * 单设备刷新（点击右上角刷新按钮用）：
     *  - 向该 topic 发送 CheckState
     *  - 0.5s 后获取最新消息
     *  - 更新 BemfaDeviceManager + UI（完整状态）
     */
    private fun refreshSingleDevice(showToast: Boolean = true) {
        val topic = deviceTopic ?: return

        if (showToast) {
            Toast.makeText(this, "正在刷新设备状态...", Toast.LENGTH_SHORT).show()
        }

        Thread {
            BemfaApi.postMsg(this, topic, "CheckState") { ok, err ->
                if (!ok) {
                    if (showToast) {
                        runOnUiThread {
                            Toast.makeText(
                                this,
                                "发送刷新指令失败：${err ?: "未知错误"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    return@postMsg
                }

                Thread.sleep(500)

                BemfaApi.fetchLastMsg(this, topic, 1) { ok2, msg, time, unix ->
                    if (!ok2 || msg == null) {
                        if (showToast) {
                            runOnUiThread {
                                Toast.makeText(
                                    this,
                                    "获取设备状态失败",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        return@fetchLastMsg
                    }

                    BemfaDeviceManager.updateSingleDeviceMsg(topic, msg, time, unix)
                    device = BemfaDeviceManager.getDevice(topic) ?: device

                    runOnUiThread {
                        updateUI()
                    }
                }
            }
        }.start()
    }

    /**
     * 单设备页面电源按钮逻辑：
     * 使用 BemfaCommandHelper 实现“丢包重试 + 状态更新”
     */
    private fun handlePowerClick() {
        val topic = deviceTopic ?: return
        val d = device ?: return

        if (!d.online) {
            Toast.makeText(this, "设备离线，无法操作", Toast.LENGTH_SHORT).show()
            return
        }

        val currentState = d.state
        val sendMsg: String
        val targetFinalState: Int

        when (currentState) {
            0 -> {
                sendMsg = "on"
                targetFinalState = 2
            }
            2 -> {
                sendMsg = "off"
                targetFinalState = 0
            }
            1 -> {
                Toast.makeText(this, "设备正在动作中，请稍后再试", Toast.LENGTH_SHORT).show()
                return
            }
            else -> {
                sendMsg = "on"
                targetFinalState = 2
            }
        }

        BemfaCommandHelper.sendWithRetry(
            context = this,
            topic = topic,
            msgToSend = sendMsg,
            maxRetry = 3,
            onSuccess = { lastMsg, time, unix ->
                BemfaDeviceManager.updateSingleDeviceMsg(topic, lastMsg, time, unix)
                device = BemfaDeviceManager.getDevice(topic) ?: device

                runOnUiThread {
                    updateUI()
                }

                if (lastMsg.contains("开启中") ||
                    lastMsg.contains("关闭中") ||
                    lastMsg.contains("动作中") ||
                    lastMsg.contains("正在动作中")
                ) {
                    handler.postDelayed({
                        BemfaDeviceManager.setDeviceState(topic, targetFinalState)
                        device = BemfaDeviceManager.getDevice(topic) ?: device
                        runOnUiThread {
                            updateUI()
                        }
                    }, 18_000)
                }
            },
            onFail = { errMsg ->
                runOnUiThread {
                    Toast.makeText(this, errMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    /**
     * 本地分组设置
     */
    private fun showGroupDialog() {
        val d = device ?: return
        val topic = deviceTopic ?: return

        val editText = EditText(this)
        editText.hint = "请输入分组名称（留空表示取消分组）"
        editText.setText(d.localGroup ?: "")

        AlertDialog.Builder(this)
            .setTitle("设备分组")
            .setView(editText)
            .setPositiveButton("确定") { _, _ ->
                val groupName = editText.text.toString().trim()
                if (groupName.isEmpty()) {
                    BemfaDeviceManager.setLocalGroup(this, topic, null)
                    Toast.makeText(this, "已清除分组", Toast.LENGTH_SHORT).show()
                } else {
                    BemfaDeviceManager.setLocalGroup(this, topic, groupName)
                    Toast.makeText(this, "已设置分组：$groupName", Toast.LENGTH_SHORT).show()
                }
                device = BemfaDeviceManager.getDevice(topic) ?: device
                updateUI()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /**
     * 修改名称（调用云端 modifyName）
     */
    private fun showRenameDialog() {
        val d = device ?: return
        val topic = deviceTopic ?: return

        val editText = EditText(this)
        editText.hint = "请输入新名称"
        editText.setText(d.name)

        AlertDialog.Builder(this)
            .setTitle("修改名称")
            .setView(editText)
            .setPositiveButton("确定") { _, _ ->
                val newName = editText.text.toString().trim()
                if (newName.isEmpty()) {
                    Toast.makeText(this, "名称不能为空", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                BemfaApi.modifyName(this, topic, newName) { ok, msg ->
                    runOnUiThread {
                        if (!ok) {
                            Toast.makeText(
                                this,
                                "修改失败：${msg ?: "未知错误"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            BemfaDeviceManager.getDevice(topic)?.name = newName
                            device = BemfaDeviceManager.getDevice(topic) ?: device
                            updateUI()
                            Toast.makeText(this, "名称已修改", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
