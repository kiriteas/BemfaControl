package com.example.bemfacontrol.ui.set

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.model.TopicInfo

/**
 * 隐藏设备列表适配器：
 * - 勾选表示“隐藏该设备”
 * - 内部维护一个 hiddenTopics 集合
 */
class HideDeviceAdapter(
    private val topics: List<TopicInfo>,
    initiallyHidden: Set<String>
) : RecyclerView.Adapter<HideDeviceAdapter.ViewHolder>() {

    // 当前隐藏的 topic 集合
    private val hiddenTopics = initiallyHidden.toMutableSet()

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cbHide: CheckBox = itemView.findViewById(R.id.cbHide)
        val tvName: TextView = itemView.findViewById(R.id.tvName)
        val tvTopic: TextView = itemView.findViewById(R.id.tvTopic)
        val tvOnline: TextView = itemView.findViewById(R.id.tvOnline)
        val root: View = itemView.findViewById(R.id.layoutItemRoot)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_hide_device, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = topics.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = topics[position]

        holder.tvName.text = if (item.name.isNotBlank()) item.name else item.topic
        holder.tvTopic.text = "topic: ${item.topic}"

        holder.tvOnline.text = if (item.online) "在线" else "离线"
        holder.tvOnline.setTextColor(if (item.online) Color.GREEN else Color.RED)

        val checked = hiddenTopics.contains(item.topic)
        holder.cbHide.isChecked = checked

        val toggle: (View) -> Unit = {
            if (hiddenTopics.contains(item.topic)) {
                hiddenTopics.remove(item.topic)
            } else {
                hiddenTopics.add(item.topic)
            }
            notifyItemChanged(position)
        }

        holder.cbHide.setOnClickListener(toggle)
        holder.root.setOnClickListener(toggle)
    }

    /** 全选/取消全选隐藏 */
    fun setAllHidden(hideAll: Boolean) {
        hiddenTopics.clear()
        if (hideAll) {
            topics.forEach { hiddenTopics.add(it.topic) }
        }
        notifyDataSetChanged()
    }

    /** 获取当前需要隐藏的 topic 列表 */
    fun getHiddenTopics(): Set<String> = hiddenTopics
}
