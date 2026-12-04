package com.scriptable.android

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.scriptable.android.data.ScriptItem

class ScriptAdapter(
    private val onClick: (ScriptItem) -> Unit,
    private val onMenuClick: ((ScriptItem, View) -> Unit)?
) : RecyclerView.Adapter<ScriptAdapter.Holder>() {

    private val items = mutableListOf<ScriptItem>()

    var selectedId: String? = null
        set(value) {
            if (field == value) return
            field = value
            notifyDataSetChanged()
        }

    fun submit(list: List<ScriptItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun itemAt(position: Int): ScriptItem? = items.getOrNull(position)

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val card: MaterialCardView = view.findViewById(R.id.script_card)
        val icon: ImageView = view.findViewById(R.id.script_icon)
        val name: TextView = view.findViewById(R.id.script_name)
        val more: ImageButton = view.findViewById(R.id.script_more)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_script, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context

        holder.name.text = item.name
        val color = ScriptVisuals.colorFor(item.name)
        holder.card.setCardBackgroundColor(color)
        holder.icon.setImageResource(ScriptVisuals.iconFor(item.name))
        holder.icon.setColorFilter(Color.WHITE)

        val selected = selectedId == item.id
        holder.card.strokeWidth = if (selected) dp(context, 2) else 0
        holder.card.strokeColor = ContextCompat.getColor(context, R.color.text_primary)

        holder.more.visibility = if (onMenuClick == null) View.GONE else View.VISIBLE
        holder.more.setOnClickListener { view -> onMenuClick?.invoke(item, view) }
        holder.card.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    private fun dp(context: android.content.Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
