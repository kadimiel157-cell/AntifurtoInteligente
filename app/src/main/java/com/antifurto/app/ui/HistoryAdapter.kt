package com.antifurto.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.antifurto.app.databinding.ItemEventBinding
import com.antifurto.app.db.EventEntity

class HistoryAdapter(
    private val items: List<EventEntity>,
    private val formatDate: (Long) -> String
) : RecyclerView.Adapter<HistoryAdapter.VH>() {

    inner class VH(val binding: ItemEventBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemEventBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.tvType.text = "${item.type} (${item.mode})"
        holder.binding.tvDetail.text = item.detail
        holder.binding.tvTimestamp.text = formatDate(item.timestampMillis)
        holder.binding.tvSynced.text = if (item.synced) "Sincronizado" else "Pendente de envio"
    }

    override fun getItemCount() = items.size
}
