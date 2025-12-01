package com.example.bemfacontrol.ui.set

import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.BemfaApi
import com.example.bemfacontrol.data.BemfaDeviceManager
import com.example.bemfacontrol.model.BemfaDevice

class DeviceManageActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var rvDevices: RecyclerView
    private lateinit var btnDeleteLocal: Button
    private lateinit var btnDeleteCloud: Button

    private val deviceItems = mutableListOf<SelectableDeviceItem>()
    private lateinit var adapter: DeviceManageAdapter

    private val PREF_NAME = "bemfa_prefs"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 不显示顶部 app 标题栏
        supportActionBar?.hide()
        setContentView(R.layout.activity_device_manage)

        btnBack = findViewById(R.id.btnBack)
        rvDevices = findViewById(R.id.rvDevicesManage)
        btnDeleteLocal = findViewById(R.id.btnDeleteLocal)
        btnDeleteCloud = findViewById(R.id.btnDeleteCloud)

        btnBack.setOnClickListener { finish() }

        rvDevices.layoutManager = LinearLayoutManager(this)

        // 从全局管理器获取当前所有本地设备（包括可能已经云端删除但本地还在的）
        val allDevices: List<BemfaDevice> = BemfaDeviceManager.getAllLocalDevices(this)
        deviceItems.clear()
        deviceItems.addAll(allDevices.map { SelectableDeviceItem(it, false) })

        adapter = DeviceManageAdapter(deviceItems)
        rvDevices.adapter = adapter

        // 从本地删除
        btnDeleteLocal.setOnClickListener {
            val selected = deviceItems.filter { it.selected }
            if (selected.isEmpty()) {
                Toast.makeText(this, "请先选择要删除的设备", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            selected.forEach { item ->
                BemfaDeviceManager.removeDeviceLocal(this, item.device.topic)
                deviceItems.remove(item)
            }
            adapter.notifyDataSetChanged()

            Toast.makeText(this, "已从本地删除 ${selected.size} 个设备", Toast.LENGTH_SHORT).show()
        }

        // 从云端删除（带危险提示）
        btnDeleteCloud.setOnClickListener {
            val selected = deviceItems.filter { it.selected }
            if (selected.isEmpty()) {
                Toast.makeText(this, "请先选择要删除的设备", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            AlertDialog.Builder(this)
                .setTitle("注意")
                .setMessage("从云端删除无法恢复，是否继续？")
                .setPositiveButton("确定") { _, _ ->
                    deleteFromCloud(selected)
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    /**
     * 从云端删除 + 本地删除
     */
    private fun deleteFromCloud(selected: List<SelectableDeviceItem>) {
        val sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
        val uid = sp.getString("open_id", "") ?: ""
        val typeStr = sp.getString("device_type", "MQTT") ?: "MQTT"
        val typeCode = if (typeStr == "MQTT") 1 else 3

        if (uid.isBlank()) {
            Toast.makeText(this, "请先在管理页面设置密钥(openID)", Toast.LENGTH_LONG).show()
            return
        }

        Thread {
            var successCount = 0
            var failCount = 0
            var lastError: String? = null

            selected.forEach { item ->
                val topic = item.device.topic

                val (ok, errMsg) = BemfaApi.deleteTopicSync(
                    context = this,
                    uid = uid,
                    topic = topic,
                    typeCode = typeCode
                )

                if (ok) {
                    successCount++
                    // 云端成功后，本地也删除
                    BemfaDeviceManager.removeDeviceLocal(this, topic)
                } else {
                    failCount++
                    lastError = errMsg
                }
            }

            runOnUiThread {
                // 从 UI 列表中移除已删除的设备
                val iterator = deviceItems.iterator()
                while (iterator.hasNext()) {
                    val item = iterator.next()
                    if (selected.any { it.device.topic == item.device.topic }) {
                        iterator.remove()
                    }
                }
                adapter.notifyDataSetChanged()

                val msg = buildString {
                    append("云端删除完成：成功 $successCount 个")
                    if (failCount > 0) {
                        append("，失败 $failCount 个")
                        if (!lastError.isNullOrBlank()) {
                            append("，最后一次错误：$lastError")
                        }
                    }
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }
}

/**
 * 列表项数据结构：设备 + 是否选择
 */
data class SelectableDeviceItem(
    val device: BemfaDevice,
    var selected: Boolean
)
