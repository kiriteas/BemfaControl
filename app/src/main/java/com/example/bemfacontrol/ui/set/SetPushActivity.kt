package com.example.bemfacontrol.ui.set

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.BemfaApi
import com.example.bemfacontrol.data.BemfaDeviceManager
import com.example.bemfacontrol.model.BemfaDevice

class SetPushActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var rvDevices: RecyclerView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: Button
    private lateinit var btnQuickCmd: Button

    private lateinit var adapter: PushDeviceAdapter
    private val deviceList = mutableListOf<BemfaDevice>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 隐藏顶部 BemfaControl 标题栏
        supportActionBar?.hide()
        setContentView(R.layout.activity_set_push)

        btnBack = findViewById(R.id.btnBack)
        rvDevices = findViewById(R.id.rvDevicesPush)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)
        btnQuickCmd = findViewById(R.id.btnQuickCmd)

        btnBack.setOnClickListener { finish() }

        rvDevices.layoutManager = LinearLayoutManager(this)

        // ✅ 使用 BemfaDeviceManager 作为数据来源，只显示“未被隐藏”的设备
        deviceList.clear()
        deviceList.addAll(BemfaDeviceManager.getVisibleDevices(this, null))

        adapter = PushDeviceAdapter(deviceList)
        rvDevices.adapter = adapter

        // 发送按钮：向已选中的设备逐一推送消息
        btnSend.setOnClickListener {
            val msg = etMessage.text.toString().trim()
            val selected = adapter.getSelectedDevices()

            if (msg.isEmpty()) {
                Toast.makeText(this, "请输入要发送的信息", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (selected.isEmpty()) {
                Toast.makeText(this, "请先选择要发送的设备", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Thread {
                var successCount = 0
                var failCount = 0

                selected.forEach { dev ->
                    if (!dev.online) {
                        failCount++
                        return@forEach
                    }

                    val latch = Object()
                    var localOk = false

                    BemfaApi.postMsg(this, dev.topic, msg) { ok, _ ->
                        synchronized(latch) {
                            localOk = ok
                            latch.notify()
                        }
                    }

                    synchronized(latch) {
                        try {
                            latch.wait(1000)
                        } catch (_: InterruptedException) {
                        }
                    }

                    if (localOk) successCount++ else failCount++

                    Thread.sleep(300)
                }

                runOnUiThread {
                    Toast.makeText(
                        this,
                        "发送完成：成功 $successCount 个，失败 $failCount 个",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }.start()
        }

        btnQuickCmd.setOnClickListener {
            Toast.makeText(this, "快捷命令：暂无功能", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        // 从隐藏设备页面回来后，列表要重新按“隐藏状态”刷新
        deviceList.clear()
        deviceList.addAll(BemfaDeviceManager.getVisibleDevices(this, null))
        adapter.notifyDataSetChanged()
    }
}
