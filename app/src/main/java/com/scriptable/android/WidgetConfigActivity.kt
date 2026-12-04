package com.scriptable.android

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.scriptable.android.data.ScriptStore
import com.scriptable.android.data.WidgetConfig
import com.scriptable.android.data.WidgetStore
import com.scriptable.android.widget.WidgetUpdate

class WidgetConfigActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var selectedScriptId: String? = null
    private lateinit var adapter: ScriptAdapter
    private lateinit var parameterInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        ScriptStore.seed(this)
        setContentView(R.layout.activity_widget_config)

        parameterInput = findViewById(R.id.parameter_input)
        adapter = ScriptAdapter(
            onClick = { script ->
                selectedScriptId = script.id
                adapter.selectedId = script.id
            },
            onMenuClick = null
        )
        val list = findViewById<RecyclerView>(R.id.script_list)
        list.layoutManager = GridLayoutManager(this, 2)
        list.adapter = adapter

        var scripts = ScriptStore.all(this)
        if (scripts.isEmpty()) {
            ScriptStore.create(this, getString(R.string.new_script_name), ScriptStore.template(this))
            scripts = ScriptStore.all(this)
        }
        adapter.submit(scripts)

        val existing = WidgetStore.get(this, appWidgetId)
        selectedScriptId = existing?.scriptId ?: scripts.firstOrNull()?.id
        adapter.selectedId = selectedScriptId
        if (existing != null) parameterInput.setText(existing.parameter)

        findViewById<MaterialButton>(R.id.cancel_button).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.add_button).setOnClickListener { addWidget() }
    }

    private fun addWidget() {
        val scriptId = selectedScriptId
        if (scriptId == null) {
            Toast.makeText(this, R.string.choose_script, Toast.LENGTH_SHORT).show()
            return
        }
        WidgetStore.put(
            this,
            appWidgetId,
            WidgetConfig(scriptId = scriptId, parameter = parameterInput.text.toString().trim())
        )
        WidgetUpdate.render(this, appWidgetId)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, result)
        finish()
    }
}
