package com.lib.drawdisplay.screen.ui

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.screen.ScreenResult

abstract class ListViewScreen<T, VH : ItemAdapter.ViewHolder> : ViewScreen() {

    var selectedIndex = 0
    private var lastSelected = -1

    lateinit var adapter: ItemAdapter<T, VH>
    var recyclerView: RecyclerView? = null

    abstract fun onItemClickSelected(item: T): ScreenResult

    override fun update() { /* no-op */ }

    override fun onKey(key: KeyCode): ScreenResult {
        if (!::adapter.isInitialized || adapter.itemCount == 0) return super.onKey(key)
        return when (key) {
            KeyCode.BUTTON_PAGEUP, KeyCode.BUTTON_LEFT -> {
                lastSelected = selectedIndex
                selectedIndex = if (selectedIndex - 1 < 0) adapter.itemCount - 1 else selectedIndex - 1
                notifySelectionChanged()
                ScreenResult.Stay(true)
            }
            KeyCode.BUTTON_PAGEDOWN, KeyCode.BUTTON_RIGHT -> {
                lastSelected = selectedIndex
                selectedIndex = (selectedIndex + 1) % adapter.itemCount
                notifySelectionChanged()
                ScreenResult.Stay(true)
            }
            KeyCode.BUTTON_ENTER -> {
                val idx = selectedIndex
                if (idx in 0 until adapter.itemCount) {
                    onItemClickSelected(adapter.getItem(idx))
                } else {
                    ScreenResult.Stay(false)
                }
            }
            else -> super.onKey(key)
        }
    }

    /** Rebind hanya item yang terdampak + scroll agar terlihat */
    fun notifySelectionChanged() {
        if (!::adapter.isInitialized || adapter.itemCount == 0) return

        // set state ke adapter (dipakai di onBind untuk highlight)
        adapter.selectedIndex = selectedIndex
        adapter.notifyDataSetChanged()

        // rebind item lama & baru (hindari full refresh)
        if (lastSelected in 0 until adapter.itemCount) {
            adapter.notifyItemChanged(lastSelected)
        }
        if (selectedIndex in 0 until adapter.itemCount) {
            if (selectedIndex != lastSelected) adapter.notifyItemChanged(selectedIndex)
            recyclerView?.scrollToPosition(selectedIndex)
        }
        notifyChanged()
    }
}


abstract class ItemAdapter<T, VH : ItemAdapter.ViewHolder>(protected val currentList: ArrayList<T> = ArrayList()) : RecyclerView.Adapter<VH>() {

    var selectedIndex: Int = 0

    fun getList(): List<T> = currentList
    fun getItem(position: Int): T = currentList[position]
    override fun getItemCount(): Int = currentList.size

    /** Ganti seluruh list; kalau mau DiffUtil, kita bisa tambahkan nanti */
    open fun submitList(list: List<T>?) {
        val newList = list ?: emptyList()
        currentList.clear()
        currentList.addAll(newList)
        notifyDataSetChanged()
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        onBindViewHolder(holder, position, position == selectedIndex)
    }

    abstract fun onBindViewHolder(holder: VH, position: Int, selected: Boolean)

    abstract class ViewHolder(view: View) : RecyclerView.ViewHolder(view)
}
