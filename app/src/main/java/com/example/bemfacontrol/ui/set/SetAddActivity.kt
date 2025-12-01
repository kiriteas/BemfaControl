package com.example.bemfacontrol.ui.set

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.DeviceRepository

/**
 * 添加设备页面 Set_add_page
 *
 * 功能：
 * - 顶部返回按钮返回 Set_page
 * - 中间列表展示所有设备
 * - 右侧显示“未添加 / 已添加”
 * - 选择框选中设备，支持“全选”
 * - 点击“确定”添加设备，自动去除重复，弹出提示“已成功添加X个设备，自动去除重复的设备”
 */
class SetAddActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageButton
    private lateinit var rvDevices: RecyclerView
    private lateinit var btnSelectAll: Button
    private lateinit var btnConfirm: Button

    private lateinit var adapter: SelectableDeviceAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_set_add)

        btnBack = findViewById(R.id.btnBack)
        rvDevices = findViewById(R.id.rvDevicesAdd)
        btnSelectAll = findViewById(R.id.btnSelectAll)
        btnConfirm = findViewById(R.id.btnConfirm)

        btnBack.setOnClickListener { finish() }

        // RecyclerView 设置
        rvDevices.layoutManager = LinearLayoutManager(this)

        val allDevices = DeviceRepository.getAllDevices()

        adapter = SelectableDeviceAdapter(
            devices = allDevices,
            getRightStatusText = { device ->
                // 未添加设备在右侧显示“未添加”
                if (DeviceRepository.isDeviceAdded(device.id)) "已添加" else "未添加"
            },
            getRightStatusColor = { device ->
                // 未添加红色，已添加灰色
                if (DeviceRepository.isDeviceAdded(device.id)) Color.GRAY else Color.RED
            }
        )

        rvDevices.adapter = adapter

        // 全选按钮：选中/取消选中 所有设备
        btnSelectAll.setOnClickListener {
            // 简单做法：如果当前已经是“差不多全选”，就清空；否则全选
            val selectedCount = adapter.getSelectedDevices().size
            if (selectedCount >= allDevices.size) {
                adapter.setAllSelected(false)
            } else {
                adapter.setAllSelected(true)
            }
        }

        // 确定按钮：添加选中的设备
        btnConfirm.setOnClickListener {
            val selectedDevices = adapter.getSelectedDevices()
            if (selectedDevices.isEmpty()) {
                Toast.makeText(this, "请先选择要添加的设备", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 调用仓库添加设备，自动去除重复
            val newlyAddedCount = DeviceRepository.addDevices(selectedDevices)

            AlertDialog.Builder(this)
                .setTitle("提示")
                .setMessage("已成功添加${newlyAddedCount}个设备，自动去除重复的设备。")
                .setPositiveButton("确定") { _, _ ->
                    // 添加成功后，可选择清空选中状态
                    adapter.clearSelection()
                    // 更新右侧“已添加/未添加”显示
                    adapter.notifyDataSetChanged()
                }
                .show()
        }
    }
}
