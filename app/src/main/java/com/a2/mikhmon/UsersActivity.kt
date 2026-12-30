package com.a2.mikhmon

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.a2.mikhmon.data.CardDb
import com.a2.mikhmon.data.CardItem
import com.a2.mikhmon.data.CardState
import com.a2.mikhmon.data.RouterService
import com.a2.mikhmon.data.RouterSession
import com.a2.mikhmon.util.Fmt

class UsersActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    private var demo = false
    private lateinit var service: RouterService
    private lateinit var adapter: CardAdapter

    private var all: List<CardItem> = emptyList()
    private var query = ""
    private var filter = Filter.ALL

    enum class Filter { ALL, USED, NEW, DISABLED }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_users)

        demo = intent.getBooleanExtra("demo", false)
        service = RouterSession.from(
            intent.getStringExtra("host") ?: "",
            intent.getIntExtra("port", 8729),
            intent.getStringExtra("user") ?: "",
            intent.getStringExtra("pass") ?: "",
            intent.getStringExtra("pin"),
            intent.getByteArrayExtra("ca"),
            demo
        )

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<TextView>(R.id.pill_demo).visibility = if (demo) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tv_sub).text = if (demo) "وضع تجريبي" else "بيقرا من الراوتر"

        adapter = CardAdapter { openCard(it) }
        val list = findViewById<RecyclerView>(R.id.list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        val search = findViewById<EditText>(R.id.et_search)
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString()?.trim().orEmpty()
                apply()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        chip(R.id.chip_all, Filter.ALL)
        chip(R.id.chip_active, Filter.USED)
        chip(R.id.chip_new, Filter.NEW)
        chip(R.id.chip_disabled, Filter.DISABLED)

        load()
    }

    private fun chip(id: Int, f: Filter) {
        findViewById<TextView>(id).setOnClickListener {
            filter = f
            paintChips()
            apply()
        }
    }

    private fun paintChips() {
        val map = mapOf(
            R.id.chip_all to Filter.ALL, R.id.chip_active to Filter.USED,
            R.id.chip_new to Filter.NEW, R.id.chip_disabled to Filter.DISABLED
        )
        for ((id, f) in map) {
            val v = findViewById<TextView>(id)
            val on = f == filter
            v.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            v.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
        }
    }

    private fun load() {
        paintChips()
        Thread {
            try {
                val cards = service.listCards()
                ui.post {
                    all = cards
                    findViewById<TextView>(R.id.tv_sub).text = "${cards.size} كارت"
                    apply()
                }
            } catch (e: Exception) {
                ui.post {
                    findViewById<TextView>(R.id.tv_sub).text = e.message ?: "مش قادر أقرأ"
                    Toast.makeText(this, e.message ?: "خطأ", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun apply() {
        var list = all
        if (filter != Filter.ALL) {
            list = list.filter {
                when (filter) {
                    Filter.USED -> it.state == CardState.USED
                    Filter.NEW -> it.state == CardState.NEW
                    Filter.DISABLED -> it.state == CardState.DISABLED
                    else -> true
                }
            }
        }
        if (query.isNotEmpty()) {
            list = list.filter {
                it.code.contains(query, true) || it.customerName?.contains(query, true) == true
            }
        }
        adapter.submit(list)
    }

    private fun openCard(card: CardItem) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_card, null)
        val dCode = view.findViewById<TextView>(R.id.d_code)
        val dMeta = view.findViewById<TextView>(R.id.d_meta)
        val dUsed = view.findViewById<TextView>(R.id.d_used)
        val dLeft = view.findViewById<TextView>(R.id.d_left)
        val dName = view.findViewById<EditText>(R.id.d_name)
        val dPhone = view.findViewById<EditText>(R.id.d_phone)
        val dExtend = view.findViewById<TextView>(R.id.d_extend)
        val dToggle = view.findViewById<TextView>(R.id.d_toggle)
        val dDelete = view.findViewById<TextView>(R.id.d_delete)

        val db = CardDb(this)
        val saved = db.customer(card.code)

        dCode.text = card.code
        dMeta.text = RouterSession.label(card)
        dUsed.text = Fmt.bytes(card.usedBytes)
        dLeft.text = RouterSession.remaining(card)
        dName.setText(saved?.first.orEmpty())
        dPhone.setText(saved?.second.orEmpty())
        dToggle.text = getString(if (card.disabled) R.string.enable else R.string.disable)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setNegativeButton(R.string.close, null)
            .create()

        fun act(block: () -> Unit) {
            Thread {
                try {
                    block()
                    val fresh = service.listCards()
                    ui.post {
                        all = fresh
                        apply()
                        dialog.dismiss()
                    }
                } catch (e: Exception) {
                    ui.post {
                        Toast.makeText(this, e.message ?: "فشل", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        dExtend.setOnClickListener {
            act { service.extend(card.code, card.limitBytes, 100_000_000L) }
        }
        dToggle.setOnClickListener {
            act { service.setDisabled(card.code, !card.disabled) }
        }
        dDelete.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(getString(R.string.confirm_delete, card.code))
                .setPositiveButton(R.string.delete) { _, _ ->
                    dialog.dismiss()
                    act { service.remove(card.code) }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        dialog.setOnDismissListener {
            val name = dName.text.toString().trim()
            val phone = dPhone.text.toString().trim()
            if (name != saved?.first.orEmpty() || phone != saved?.second.orEmpty()) {
                db.saveCustomer(card.code, name, phone)
            }
        }
        dialog.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            service.close()
        } catch (_: Exception) {
        }
    }

    private class CardAdapter(val onClick: (CardItem) -> Unit) : RecyclerView.Adapter<CardAdapter.Holder>() {

        private var items: List<CardItem> = emptyList()

        fun submit(list: List<CardItem>) {
            items = list
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_card, parent, false)
            return Holder(v)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

        override fun getItemCount() = items.size

        inner class Holder(val view: View) : RecyclerView.ViewHolder(view) {
            private val code = view.findViewById<TextView>(R.id.card_code)
            private val state = view.findViewById<TextView>(R.id.card_state)
            private val meta = view.findViewById<TextView>(R.id.card_meta)
            private val end = view.findViewById<TextView>(R.id.card_end)
            private val endCap = view.findViewById<TextView>(R.id.card_end_cap)
            private val divider = view.findViewById<View>(R.id.card_divider)

            fun bind(card: CardItem) {
                val ctx = view.context
                code.text = card.code
                meta.text = RouterSession.label(card) + " · " + Fmt.bytes(card.usedBytes) + " مستهلك"
                val parts = RouterSession.remainingParts(card)
                end.text = parts.first
                endCap.text = parts.second
                divider.visibility = if (bindingAdapterPosition == items.lastIndex) View.GONE else View.VISIBLE
                when (card.state) {
                    CardState.DISABLED -> {
                        state.text = ctx.getString(R.string.state_disabled)
                        state.setTextColor(ContextCompat.getColor(ctx, R.color.ink3))
                        state.setBackgroundResource(R.drawable.bg_pill_muted)
                    }
                    CardState.USED -> {
                        state.text = ctx.getString(R.string.state_used)
                        state.setTextColor(ContextCompat.getColor(ctx, R.color.ok))
                        state.setBackgroundResource(R.drawable.bg_pill_ok)
                    }
                    CardState.NEW -> {
                        state.text = ctx.getString(R.string.state_new)
                        state.setTextColor(ContextCompat.getColor(ctx, R.color.signal2))
                        state.setBackgroundResource(R.drawable.bg_pill_signal)
                    }
                }
                view.setOnClickListener { onClick(card) }
            }
        }
    }
}
