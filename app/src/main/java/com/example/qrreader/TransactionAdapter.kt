package com.example.qrreader

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TransactionAdapter(
    private var items: List<TransactionRecord>
) : RecyclerView.Adapter<TransactionAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvAmount: TextView = view.findViewById(R.id.tvItemAmount)
        val tvMeta: TextView = view.findViewById(R.id.tvItemMeta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.tvAmount.text = item.formattedAmount
        holder.tvMeta.text = "${item.sourceApp} • ${item.timeText}"
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<TransactionRecord>) {
        items = newItems
        notifyDataSetChanged()
    }
}
