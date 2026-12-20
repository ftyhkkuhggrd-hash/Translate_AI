package com.example.screentranslator

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity

class HistoryActivity : ComponentActivity() {

    private val shown = ArrayList<Entry>()
    private var adapter: ArrayAdapter<Entry>? = null
    private var countView: TextView? = null
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad * 2, pad, pad)

        val title = TextView(this)
        title.text = S.t(this, "hist_title")
        title.textSize = 24f
        root.addView(title)

        val count = TextView(this)
        count.textSize = 12f
        count.setPadding(0, 8, 0, 8)
        countView = count
        root.addView(count)

        val search = EditText(this)
        search.hint = S.t(this, "hist_search")
        search.setSingleLine(true)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString() ?: ""
                refresh()
            }
        })
        root.addView(search)

        val list = ListView(this)
        val ad = ArrayAdapter<Entry>(this, android.R.layout.simple_list_item_1, shown)
        adapter = ad
        list.adapter = ad
        list.setOnItemClickListener { _, _, pos, _ ->
            if (pos in shown.indices) showEdit(shown[pos])
        }
        root.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val clear = Button(this)
        clear.text = S.t(this, "btn_clear_all")
        clear.setOnClickListener { confirmClear() }
        root.addView(clear)

        setContentView(root)
        refresh()

        val t = intent.getStringExtra("edit_text")
        val g = intent.getStringExtra("edit_target")
        if (t != null && g != null) {
            val e = History.get(this, g, t)
            if (e != null) showEdit(e)
        }
    }

    private fun refresh() {
        val q = query.trim().lowercase()
        val all = History.all(this)
        shown.clear()
        for (e in all) {
            if (q.isEmpty() || e.text.lowercase().contains(q) || e.translated.lowercase().contains(q)) {
                shown.add(e)
            }
        }
        adapter?.notifyDataSetChanged()
        countView?.text = S.f(this, "hist_count", all.size, shown.size)
    }

    private fun showEdit(e: Entry) {
        val input = EditText(this)
        input.setText(e.translated)
        input.setSelection(input.text.length)
        AlertDialog.Builder(this)
            .setTitle(e.text)
            .setView(input)
            .setPositiveButton(S.t(this, "btn_save")) { _, _ ->
                val v = input.text.toString().trim()
                if (v.isNotEmpty()) {
                    History.edit(this, e, v)
                    refresh()
                }
            }
            .setNegativeButton(S.t(this, "btn_cancel"), null)
            .setNeutralButton(S.t(this, "btn_delete_item")) { _, _ ->
                History.delete(this, e)
                refresh()
            }
            .show()
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle(S.t(this, "clear_title"))
            .setMessage(S.t(this, "clear_msg"))
            .setPositiveButton(S.t(this, "btn_delete")) { _, _ ->
                History.clear(this)
                refresh()
            }
            .setNegativeButton(S.t(this, "btn_cancel"), null)
            .show()
    }
}
