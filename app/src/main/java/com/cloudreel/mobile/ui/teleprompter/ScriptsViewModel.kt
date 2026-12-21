package com.cloudreel.mobile.ui.teleprompter

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The scripts in the teleprompter drawer. Files are read and written off the main thread. */
class ScriptsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ScriptStore(application)
    private val _scripts = MutableStateFlow<List<Script>>(emptyList())
    val scripts: StateFlow<List<Script>> = _scripts.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { _scripts.value = withContext(Dispatchers.IO) { store.list() } }
    }

    /** Saves [script] and hands back the saved copy (with its id) on the main thread. */
    fun save(script: Script, onSaved: (Script) -> Unit = {}) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { store.save(script) }
            _scripts.value = withContext(Dispatchers.IO) { store.list() }
            onSaved(saved)
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.delete(id) }
            _scripts.value = _scripts.value.filter { it.id != id }
        }
    }
}
