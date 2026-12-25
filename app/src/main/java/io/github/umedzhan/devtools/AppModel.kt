package io.github.umedzhan.devtools

import android.app.Application
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThemeMode { SYSTEM, LIGHT, DARK }
data class Settings(val theme: ThemeMode = ThemeMode.SYSTEM, val dynamic: Boolean = false, val favorites: Set<String> = emptySet())

private val Application.store by preferencesDataStore("settings")

class AppModel(app: Application) : AndroidViewModel(app) {
    private val theme = stringPreferencesKey("theme")
    private val dynamic = booleanPreferencesKey("dynamic")
    private val favorites = stringSetPreferencesKey("favorites")

    /** null: hali o'qilmagan. */
    val settings = app.store.data.map { p ->
        Settings(ThemeMode.entries.firstOrNull { it.name == p[theme] } ?: ThemeMode.SYSTEM, p[dynamic] ?: false, p[favorites].orEmpty())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(v: ThemeMode) = edit { it[theme] = v.name }
    fun setDynamic(v: Boolean) = edit { it[dynamic] = v }
    fun toggleFavorite(id: String) = edit { p -> p[favorites] = p[favorites].orEmpty().let { if (id in it) it - id else it + id } }

    private fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        viewModelScope.launch { getApplication<Application>().store.edit(block) }
    }

    /**
     * Toollarga yozilgan matnlar shu yerda, faqat xotirada turadi: ekran burilsa ham saqlanadi,
     * parol va kalitlar esa diskka yoki Bundle'ga tushmaydi.
     */
    private val memory = HashMap<String, MutableState<*>>()

    @Suppress("UNCHECKED_CAST")
    fun <T> remembered(key: String, init: () -> T): MutableState<T> = memory.getOrPut(key) { mutableStateOf(init()) } as MutableState<T>

    /** Ekran yopilsa ham tugaydigan hisob: natija [remembered] holatiga yoziladi. */
    fun <T> background(work: () -> T, done: (T) -> Unit) {
        viewModelScope.launch { done(withContext(Dispatchers.Default) { work() }) }
    }
}
