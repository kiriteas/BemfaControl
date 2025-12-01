package com.example.bemfacontrol.ui.set

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.model.TopicInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class HideDeviceActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var rvTopics: RecyclerView
    private lateinit var btnSelectAll: Button
    private lateinit var btnConfirm: Button

    private val topicList = mutableListOf<TopicInfo>()
    private var adapter: HideDeviceAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 隐藏顶部 BemfaControl 标题栏
        supportActionBar?.hide()
        setContentView(R.layout.activity_hide_device)

        btnBack = findViewById(R.id.btnBack)
        rvTopics = findViewById(R.id.rvTopics)
        btnSelectAll = findViewById(R.id.btnSelectAll)
        btnConfirm = findViewById(R.id.btnConfirm)

        btnBack.setOnClickListener { finish() }

        rvTopics.layoutManager = LinearLayoutManager(this)

        val sp = getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        val hiddenSet = sp.getStringSet("hidden_topics", emptySet()) ?: emptySet()

        adapter = HideDeviceAdapter(topicList, hiddenSet)
        rvTopics.adapter = adapter

        // 全选/取消全选
        btnSelectAll.setOnClickListener {
            val currentHiddenSize = adapter?.getHiddenTopics()?.size ?: 0
            val allSize = topicList.size
            if (allSize > 0 && currentHiddenSize >= allSize) {
                adapter?.setAllHidden(false)
            } else {
                adapter?.setAllHidden(true)
            }
        }

        // 确认：保存隐藏列表到本地
        btnConfirm.setOnClickListener {
            val toHide = adapter?.getHiddenTopics() ?: emptySet()
            sp.edit().putStringSet("hidden_topics", toHide).apply()
            Toast.makeText(this, "已更新隐藏设备列表（共隐藏 ${toHide.size} 个）", Toast.LENGTH_SHORT).show()
            finish()
        }

        // 读取 openID 和 device_type，从接口获取所有主题
        val openId = sp.getString("open_id", "") ?: ""
        val typeStr = sp.getString("device_type", "MQTT") ?: "MQTT"
        val typeCode = if (typeStr == "MQTT") 1 else 3

        if (openId.isBlank()) {
            Toast.makeText(this, "请先在管理页面设置密钥(openID)", Toast.LENGTH_LONG).show()
            return
        }

        fetchAllTopics(openId, typeCode)
    }

    /**
     * 调用 Bemfa allTopic 接口，获取所有主题
     */
    private fun fetchAllTopics(openId: String, typeCode: Int) {
        Toast.makeText(this, "正在获取设备列表...", Toast.LENGTH_SHORT).show()

        Thread {
            try {
                // ✅ 改为 HTTPS，避免明文 HTTP 被 Android 拦截
                val urlStr =
                    "https://apis.bemfa.com/vb/api/v2/allTopic?openID=$openId&type=$typeCode"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                val code = conn.responseCode
                if (code != 200) {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "请求失败，HTTP状态码：$code",
                            Toast.LENGTH_LONG
                        ).show()
                    }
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

                val jsonStr = sb.toString()
                Log.d("HideDeviceActivity", "response: $jsonStr")

                val root = JSONObject(jsonStr)
                val resultCode = root.optInt("code", -1)
                if (resultCode != 0) {
                    // 有的返回用 "message"，有的用 "msg"
                    val msg = root.optString("message",
                        root.optString("msg", "未知错误"))
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "接口返回错误：code=$resultCode, $msg",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return@Thread
                }

                // ✅ data 有两种结构：可能是数组，也可能是 { "data": [ ... ] }
                val dataArray: JSONArray? = when (val dataNode = root.opt("data")) {
                    is JSONArray -> dataNode
                    is JSONObject -> dataNode.optJSONArray("data")
                    else -> null
                }

                if (dataArray == null) {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "返回数据格式不正确：缺少 data 数组",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return@Thread
                }

                val newList = mutableListOf<TopicInfo>()
                for (i in 0 until dataArray.length()) {
                    val obj = dataArray.getJSONObject(i)
                    val topic = obj.optString("topic", "")
                    if (topic.isBlank()) continue
                    val name = obj.optString("name", topic)
                    val online = obj.optBoolean("online", false)
                    newList.add(TopicInfo(topic, name, online))
                }

                runOnUiThread {
                    topicList.clear()
                    topicList.addAll(newList)
                    adapter?.notifyDataSetChanged()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(
                        this,
                        "获取设备列表失败：${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }
}
