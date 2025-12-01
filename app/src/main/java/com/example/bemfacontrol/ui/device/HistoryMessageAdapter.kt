package com.example.bemfacontrol.ui.device

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R

class HistoryMessageAdapter(
    private val items: List<HistoryMessage>
) : RecyclerView.Adapter<HistoryMessageAdapter.HistoryViewHolder>() {

    inner class HistoryViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {
        val tvLine: TextView = itemView.findViewById(R.id.tvHistoryLine)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_message, parent, false)
        return HistoryViewHolder(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = items[position]
        holder.tvLine.text = "${item.time}：${item.msg}"
    }
}
