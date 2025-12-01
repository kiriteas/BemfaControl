package com.example.bemfacontrol.ui.main

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.model.BemfaDevice

/**
 * 主页面设备网格的 RecyclerView 适配器
 */
class DeviceAdapter(
    private val devices: List<BemfaDevice>,
    private val onCardClick: (BemfaDevice) -> Unit,
    private val onPowerClick: (BemfaDevice) -> Unit
) : RecyclerView.Adapter<DeviceAdapter.DeviceViewHolder>() {

    inner class DeviceViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardRoot: CardView = itemView.findViewById(R.id.layoutRoot)
        val tvDeviceName: TextView = itemView.findViewById(R.id.tvDeviceName)
        val tvOnline: TextView = itemView.findViewById(R.id.tvOnline)
        val btnPower: Button = itemView.findViewById(R.id.btnPower)
        val tvGroupName: TextView = itemView.findViewById(R.id.tvGroupName)
        val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_device_card, parent, false)
        return DeviceViewHolder(view)
    }

    override fun getItemCount(): Int = devices.size

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = devices[position]

        holder.tvDeviceName.text = device.name

        // ⭐ 使用本地分组 localGroup
        val groupText = device.localGroup ?: "未分组"
        holder.tvGroupName.text = "分组：$groupText"

        // 在线/离线
        if (device.online) {
            holder.tvOnline.text = "在线"
            holder.tvOnline.setTextColor(Color.GREEN)
        } else {
            holder.tvOnline.text = "离线"
            holder.tvOnline.setTextColor(Color.RED)
        }

        if (!device.online) {
            holder.tvStatus.text = "状态：设备离线"
            holder.tvStatus.setTextColor(Color.RED)

            holder.btnPower.text = "离线"
            holder.btnPower.setBackgroundColor(Color.BLACK)
            holder.btnPower.setTextColor(Color.WHITE)
        } else {
            holder.tvStatus.setTextColor(Color.BLACK)

            val stateText = when (device.state) {
                0 -> "已关闭"
                1 -> "动作中"
                2 -> "已开启"
                else -> "未知"
            }

            holder.tvStatus.text = "状态：$stateText"

            when (device.state) {
                0 -> {
                    holder.btnPower.text = "关闭"
                    holder.btnPower.setBackgroundColor(Color.DKGRAY)
                    holder.btnPower.setTextColor(Color.WHITE)
                }
                1 -> {
                    holder.btnPower.text = "动作中"
                    holder.btnPower.setBackgroundColor(Color.YELLOW)
                    holder.btnPower.setTextColor(Color.BLACK)
                }
                2 -> {
                    holder.btnPower.text = "开启"
                    holder.btnPower.setBackgroundColor(Color.GREEN)
                    holder.btnPower.setTextColor(Color.WHITE)
                }
                else -> {
                    holder.btnPower.text = "未知"
                    holder.btnPower.setBackgroundColor(Color.GRAY)
                    holder.btnPower.setTextColor(Color.WHITE)
                }
            }
        }

        holder.cardRoot.setOnClickListener {
            onCardClick(device)
        }

        holder.btnPower.setOnClickListener {
            onPowerClick(device)
        }
    }
}
