package com.ptlam.textsubstitute

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
class MainActivity : AppCompatActivity() {

    private lateinit var repository: SnippetRepository
    private lateinit var adapter: SnippetAdapter
    private lateinit var accessibilityStatus: TextView
    private lateinit var emptyView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = SnippetRepository(this)
        accessibilityStatus = findViewById(R.id.accessibilityStatus)
        emptyView = findViewById(R.id.emptyView)

        adapter = SnippetAdapter(repository.loadAll()) { snippet ->
            startActivity(
                EditSnippetActivity.intent(this, snippet.id)
            )
        }

        val recycler = findViewById<RecyclerView>(R.id.recyclerSnippets)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<Button>(R.id.btnEnableAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            startActivity(EditSnippetActivity.intent(this))
        }

        findViewById<Button>(R.id.btnExport).setOnClickListener {
            exportSnippets()
        }

        findViewById<Button>(R.id.btnImport).setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
        }
    }

    private val importLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            if (text != null && repository.importJson(text, merge = true)) {
                refreshList()
                notifyService()
                Toast.makeText(this, getString(R.string.import_success), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, getString(R.string.import_failed), Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.import_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportSnippets() {
        val json = repository.exportJson()
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "textsubstitute_snippets.json")
        }
        exportLauncher.launch(intent)
        pendingExportJson = json
    }

    private var pendingExportJson: String? = null

    private val exportLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val json = pendingExportJson
        pendingExportJson = null
        if (result.resultCode != RESULT_OK || json == null) return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            Toast.makeText(this, getString(R.string.export_success), Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.import_failed), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        updateAccessibilityStatus()
        refreshList()
    }

    private fun updateAccessibilityStatus() {
        val enabled = isAccessibilityServiceEnabled()
        accessibilityStatus.text = if (enabled) {
            getString(R.string.accessibility_enabled)
        } else {
            getString(R.string.accessibility_disabled)
        }
    }

    private fun refreshList() {
        val snippets = repository.loadAll()
        adapter.submit(snippets)
        emptyView.visibility = if (snippets.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun notifyService() {
        // Triggers are reloaded on next expansion event; force refresh via shared prefs flag
        getSharedPreferences("textsubstitute", Context.MODE_PRIVATE)
            .edit()
            .putLong("triggers_updated", System.currentTimeMillis())
            .apply()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(this, TextSubstituteAccessibilityService::class.java)
        return enabledServices.contains(component.flattenToString(), ignoreCase = true)
    }
}

class SnippetAdapter(
    private var snippets: List<Snippet>,
    private val onClick: (Snippet) -> Unit
) : RecyclerView.Adapter<SnippetAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val trigger: TextView = view.findViewById(R.id.textTrigger)
        val preview: TextView = view.findViewById(R.id.textExpansionPreview)
        val meta: TextView = view.findViewById(R.id.textMeta)
    }

    fun submit(newSnippets: List<Snippet>) {
        snippets = newSnippets
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_snippet, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val snippet = snippets[position]
        holder.trigger.text = snippet.trigger
        holder.preview.text = snippet.expansion.replace('\n', ' ')
        val status = if (snippet.enabled) {
            holder.itemView.context.getString(R.string.enabled)
        } else {
            holder.itemView.context.getString(R.string.disabled)
        }
        holder.meta.text = holder.itemView.context.getString(
            R.string.chars_count,
            snippet.expansion.length
        ) + " · $status"
        holder.itemView.setOnClickListener { onClick(snippet) }
    }

    override fun getItemCount(): Int = snippets.size
}
