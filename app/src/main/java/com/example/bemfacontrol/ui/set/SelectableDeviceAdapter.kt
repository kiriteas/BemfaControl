package com.example.bemfacontrol.ui.set

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.model.Device

/**
 * 添加设备页面 & 推送页面共用的可选择设备适配器
 *
 * @param devices 列表数据
 * @param getRightStatusText 根据设备返回右侧状态文字（未添加 / 已添加 / 在线 / 离线）
 * @param getRightStatusColor 根据设备返回右侧状态文字颜色
 */
class SelectableDeviceAdapter(
    private val devices: List<Device>,
    private val getRightStatusText: (Device) -> String,
    private val getRightStatusColor: (Device) -> Int
) : RecyclerView.Adapter<SelectableDeviceAdapter.ViewHolder>() {

    // 当前选中的设备 id 集合
    private val selectedIds = mutableSetOf<String>()

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        val tvDeviceName: TextView = itemView.findViewById(R.id.tvDeviceName)
        val tvGroupName: TextView = itemView.findViewById(R.id.tvGroupName)
        val tvRightStatus: TextView = itemView.findViewById(R.id.tvRightStatus)
        val layoutItemRoot: View = itemView.findViewById(R.id.layoutItemRoot)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_device_select, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = devices.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val device = devices[position]

        holder.tvDeviceName.text = device.name
        holder.tvGroupName.text = "分组：${device.groupName}"

        // 右侧状态文字 & 颜色
        holder.tvRightStatus.text = getRightStatusText(device)
        holder.tvRightStatus.setTextColor(getRightStatusColor(device))

        // CheckBox 是否选中
        holder.cbSelect.isChecked = selectedIds.contains(device.id)

        // 点击 item 整行 或 勾选框，都切换选中状态
        val toggle: (View) -> Unit = {
            val isSelected = selectedIds.contains(device.id)
            if (isSelected) {
                selectedIds.remove(device.id)
            } else {
                selectedIds.add(device.id)
            }
            notifyItemChanged(position)
        }

        holder.cbSelect.setOnClickListener(toggle)
        holder.layoutItemRoot.setOnClickListener(toggle)
    }

    /** 选中 / 取消选中 所有设备 */
    fun setAllSelected(selectAll: Boolean) {
        selectedIds.clear()
        if (selectAll) {
            devices.forEach { selectedIds.add(it.id) }
        }
        notifyDataSetChanged()
    }

    /** 获取当前选中的设备列表 */
    fun getSelectedDevices(): List<Device> {
        return devices.filter { selectedIds.contains(it.id) }
    }

    /** 清空选择（用于添加成功后） */
    fun clearSelection() {
        selectedIds.clear()
        notifyDataSetChanged()
    }
}
