package com.ptlam.textsubstitute

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.UUID

class EditSnippetActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "snippet_id"

        fun intent(context: Context, id: String? = null): Intent {
            return Intent(context, EditSnippetActivity::class.java).apply {
                if (id != null) putExtra(EXTRA_ID, id)
            }
        }
    }

    private lateinit var repository: SnippetRepository
    private lateinit var editTrigger: EditText
    private lateinit var editExpansion: EditText
    private lateinit var charCount: TextView
    private lateinit var btnDelete: Button

    private var snippetId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_snippet)

        repository = SnippetRepository(this)
        snippetId = intent.getStringExtra(EXTRA_ID)

        editTrigger = findViewById(R.id.editTrigger)
        editExpansion = findViewById(R.id.editExpansion)
        charCount = findViewById(R.id.charCount)
        btnDelete = findViewById(R.id.btnDelete)

        if (snippetId != null) {
            title = getString(R.string.edit_snippet)
            btnDelete.visibility = android.view.View.VISIBLE
            repository.findById(snippetId!!)?.let { snippet ->
                editTrigger.setText(snippet.trigger)
                editExpansion.setText(snippet.expansion)
            }
        } else {
            title = getString(R.string.add_snippet)
        }

        updateCharCount(editExpansion.text)
        editExpansion.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                updateCharCount(s)
            }
        })

        findViewById<Button>(R.id.btnSave).setOnClickListener { save() }
        btnDelete.setOnClickListener { delete() }
    }

    private fun updateCharCount(text: CharSequence?) {
        charCount.text = getString(R.string.chars_count, text?.length ?: 0)
    }

    private fun save() {
        val trigger = editTrigger.text.toString().trim()
        val expansion = editExpansion.text.toString()

        when {
            trigger.isEmpty() -> {
                Toast.makeText(this, getString(R.string.trigger_required), Toast.LENGTH_SHORT).show()
                return
            }
            trigger.contains(' ') -> {
                Toast.makeText(this, getString(R.string.trigger_contains_space), Toast.LENGTH_SHORT).show()
                return
            }
            repository.triggerExists(trigger, snippetId) -> {
                Toast.makeText(this, getString(R.string.trigger_duplicate), Toast.LENGTH_SHORT).show()
                return
            }
        }

        if (snippetId != null) {
            val existing = repository.findById(snippetId!!)
            repository.update(
                Snippet(
                    id = snippetId!!,
                    trigger = trigger,
                    expansion = expansion,
                    enabled = existing?.enabled ?: true
                )
            )
        } else {
            repository.add(
                Snippet(
                    id = UUID.randomUUID().toString(),
                    trigger = trigger,
                    expansion = expansion
                )
            )
        }

        notifyTriggersUpdated()
        finish()
    }

    private fun delete() {
        snippetId?.let {
            repository.delete(it)
            notifyTriggersUpdated()
        }
        finish()
    }

    private fun notifyTriggersUpdated() {
        getSharedPreferences("textsubstitute", MODE_PRIVATE)
            .edit()
            .putLong("triggers_updated", System.currentTimeMillis())
            .apply()
    }
}
