package com.example.bemfacontrol.ui.device

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.BemfaApi
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 单设备历史消息页面：
 * - 顶部：返回 + 设备名称
 * - 中部：历史消息列表（时间：msg，最新在上）
 * - 底部：输入框 + 发送消息按钮
 *
 * 逻辑：
 * - 首次进入：num=20 拉取历史
 * - 然后每隔 1 秒：num=5 拉取最新，合并去重
 * - 发送消息：调用 BemfaApi.postMsg
 */
class DeviceHistoryActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var tvDeviceTitle: TextView
    private lateinit var rvHistory: RecyclerView
    private lateinit var etHistoryCommand: EditText
    private lateinit var btnHistorySend: Button

    // 历史消息列表 & 适配器
    private val historyList = mutableListOf<HistoryMessage>()
    private lateinit var historyAdapter: HistoryMessageAdapter

    // 定时刷新
    private val handler = Handler(Looper.getMainLooper())
    private var autoRefreshRunnable: Runnable? = null

    // 当前设备信息
    private var topic: String? = null
    private var deviceName: String? = null

    // SharedPreferences 名称（沿用其他页面的）
    private val PREF_NAME = "bemfa_prefs"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 不要 App 的标题栏
        supportActionBar?.hide()
        setContentView(R.layout.activity_device_history)

        // 绑定控件
        btnBack = findViewById(R.id.btnBack)
        tvDeviceTitle = findViewById(R.id.tvDeviceTitle)
        rvHistory = findViewById(R.id.rvHistory)
        etHistoryCommand = findViewById(R.id.etHistoryCommand)
        btnHistorySend = findViewById(R.id.btnHistorySend)

        // 从 Intent 里拿到 topic 和 name
        topic = intent.getStringExtra("device_topic")
        deviceName = intent.getStringExtra("device_name")

        if (topic.isNullOrBlank()) {
            Toast.makeText(this, "无效设备 topic", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        tvDeviceTitle.text = deviceName ?: topic

        // 返回按钮
        btnBack.setOnClickListener { finish() }

        // RecyclerView 设置
        rvHistory.layoutManager = LinearLayoutManager(this)
        historyAdapter = HistoryMessageAdapter(historyList)
        rvHistory.adapter = historyAdapter

        // ✅ 首次进入：拉 20 条历史消息
        fetchHistoryMessages(num = 20) { list ->
            historyList.clear()
            historyList.addAll(list)
            historyAdapter.notifyDataSetChanged()
        }

        // ✅ 每隔 1 秒自动拉取 5 条最新消息并合并
        autoRefreshRunnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return

                fetchHistoryMessages(num = 5) { list ->
                    // 以 (unix, msg) 去重，新的插到顶部
                    val existingKeys = historyList.map { it.unix to it.msg }.toMutableSet()
                    list.forEach { msg ->
                        val key = msg.unix to msg.msg
                        if (!existingKeys.contains(key)) {
                            historyList.add(0, msg)
                            existingKeys.add(key)
                        }
                    }
                    // 按时间戳倒序（最新在上）
                    historyList.sortByDescending { it.unix }
                    historyAdapter.notifyDataSetChanged()
                }

                handler.postDelayed(this, 1000)
            }
        }
        handler.postDelayed(autoRefreshRunnable!!, 1000)

        // ✅ 底部发送消息按钮
        btnHistorySend.setOnClickListener {
            val cmd = etHistoryCommand.text.toString().trim()
            val t = topic ?: return@setOnClickListener

            if (cmd.isEmpty()) {
                Toast.makeText(this, "请输入要发送的消息", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Thread {
                BemfaApi.postMsg(this, t, cmd) { ok, err ->
                    runOnUiThread {
                        if (!ok) {
                            Toast.makeText(
                                this,
                                "发送失败：${err ?: "未知错误"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                this,
                                "已发送：$cmd",
                                Toast.LENGTH_SHORT
                            ).show()
                            etHistoryCommand.setText("")
                        }
                    }
                }
            }.start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        autoRefreshRunnable?.let { handler.removeCallbacks(it) }
    }

    /**
     * 调用 Bemfa 历史消息接口：
     * GET https://apis.bemfac.com/va/getmsg?uid=...&topic=...&type=...&num=...
     *
     * @param num 拉取条数
     * @param onResult 主线程回调，列表按 unix 降序（最新在上）
     */
    private fun fetchHistoryMessages(num: Int, onResult: (List<HistoryMessage>) -> Unit) {
        val t = topic ?: return

        val sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
        val uid = sp.getString("open_id", "") ?: ""
        val typeStr = sp.getString("device_type", "MQTT") ?: "MQTT"
        val typeCode = if (typeStr.equals("MQTT", ignoreCase = true)) 1 else 3

        if (uid.isBlank()) {
            runOnUiThread {
                Toast.makeText(this, "请先在管理页面设置密钥(openID)", Toast.LENGTH_SHORT).show()
            }
            return
        }

        Thread {
            try {
                // topic 做 URL 编码，防止包含特殊字符
                val encodedTopic = URLEncoder.encode(t, "UTF-8")

                val urlStr =
                    "https://apis.bemfa.com/va/getmsg?uid=$uid&topic=$encodedTopic&type=$typeCode&num=$num"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                val code = conn.responseCode
                if (code != 200) {
                    conn.disconnect()
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "获取历史消息失败，HTTP $code",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val jsonStr = sb.toString()
                // 调试时可以打开：
                // android.util.Log.d("DeviceHistory", "getmsg response = $jsonStr")

                val json = JSONObject(jsonStr)
                val resultCode = json.optInt("code", -1)
                if (resultCode != 0) {
                    val msg = json.optString("message", "未知错误")
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "历史消息接口返回错误：code=$resultCode, $msg",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@Thread
                }

                // 按你提供的格式：data 就是一个数组
                val dataArray = json.optJSONArray("data")
                if (dataArray == null || dataArray.length() == 0) {
                    runOnUiThread {
                        // 没有历史消息，不算错误，返回空列表
                        onResult(emptyList())
                    }
                    return@Thread
                }

                val list = mutableListOf<HistoryMessage>()
                for (i in 0 until dataArray.length()) {
                    val obj = dataArray.getJSONObject(i)
                    val msg = obj.optString("msg", "")
                    val time = obj.optString("time", "")
                    val unix = obj.optLong("unix", 0L)
                    list.add(HistoryMessage(time = time, msg = msg, unix = unix))
                }

                // 按 unix 倒序（最新在上）
                val sorted = list.sortedByDescending { it.unix }

                runOnUiThread {
                    onResult(sorted)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(
                        this,
                        "历史消息解析异常：${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }
}
