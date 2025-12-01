package com.example.bemfacontrol.ui.set

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R

class DeviceManageAdapter(
    private val items: List<SelectableDeviceItem>
) : RecyclerView.Adapter<DeviceManageAdapter.DeviceManageViewHolder>() {

    inner class DeviceManageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        val tvName: TextView = itemView.findViewById(R.id.tvName)
        val tvTopic: TextView = itemView.findViewById(R.id.tvTopic)
        val tvOnline: TextView = itemView.findViewById(R.id.tvOnline)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceManageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_device_manage, parent, false)
        return DeviceManageViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: DeviceManageViewHolder, position: Int) {
        val item = items[position]
        val dev = item.device

        holder.cbSelect.isChecked = item.selected
        holder.tvName.text = dev.name
        holder.tvTopic.text = "topic: ${dev.topic}"

        holder.tvOnline.text = if (dev.online) "在线" else "离线"
        holder.tvOnline.setTextColor(
            if (dev.online) Color.GREEN else Color.RED
        )

        // 点击整行切换勾选
        holder.itemView.setOnClickListener {
            item.selected = !item.selected
            holder.cbSelect.isChecked = item.selected
        }

        // 点击 CheckBox 也同步状态
        holder.cbSelect.setOnCheckedChangeListener { _, isChecked ->
            item.selected = isChecked
        }
    }
}
