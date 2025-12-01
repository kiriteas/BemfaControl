package com.example.bemfacontrol.ui.set

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.model.BemfaDevice

/**
 * 推送指令页面使用的设备列表适配器：
 * - 左侧 CheckBox：选择设备
 * - 中间名称 + topic
 * - 右侧在线状态（在线=绿色，离线=红色）
 */
class PushDeviceAdapter(
    private val devices: List<BemfaDevice>
) : RecyclerView.Adapter<PushDeviceAdapter.PushDeviceViewHolder>() {

    // 用 topic 作为唯一标识
    private val selectedTopics = mutableSetOf<String>()

    inner class PushDeviceViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        val tvName: TextView = itemView.findViewById(R.id.tvDeviceName)
        val tvTopic: TextView = itemView.findViewById(R.id.tvTopic)
        val tvOnline: TextView = itemView.findViewById(R.id.tvOnlineStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PushDeviceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_push_device, parent, false)
        return PushDeviceViewHolder(view)
    }

    override fun getItemCount(): Int = devices.size

    override fun onBindViewHolder(holder: PushDeviceViewHolder, position: Int) {
        val device = devices[position]

        holder.tvName.text = device.name
        holder.tvTopic.text = "topic: ${device.topic}"

        // 在线状态显示 + 颜色
        holder.tvOnline.text = if (device.online) "在线" else "离线"
        holder.tvOnline.setTextColor(if (device.online) Color.GREEN else Color.RED)

        // CheckBox 状态（根据 selectedTopics 决定是否勾选）
        holder.cbSelect.isChecked = selectedTopics.contains(device.topic)

        // 勾选框点击
        holder.cbSelect.setOnCheckedChangeListener(null)
        holder.cbSelect.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                selectedTopics.add(device.topic)
            } else {
                selectedTopics.remove(device.topic)
            }
        }

        // 整行点击也切换选择
        holder.itemView.setOnClickListener {
            val newChecked = !holder.cbSelect.isChecked
            holder.cbSelect.isChecked = newChecked
            if (newChecked) {
                selectedTopics.add(device.topic)
            } else {
                selectedTopics.remove(device.topic)
            }
        }
    }

    /**
     * 供外部获取所有被选中的设备
     */
    fun getSelectedDevices(): List<BemfaDevice> {
        if (selectedTopics.isEmpty()) return emptyList()
        return devices.filter { selectedTopics.contains(it.topic) }
    }
}
