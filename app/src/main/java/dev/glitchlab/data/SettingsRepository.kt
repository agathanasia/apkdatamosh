package dev.glitchlab.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val themeMode: Int = 0,          // 0 системная, 1 светлая, 2 тёмная
    val palette: String = "dynamic", // dynamic|acid|ultraviolet|terracotta|cobalt|mono|custom
    val customSeed: Int = 0xFFC6FF00.toInt(),
    val corner: Float = 0.65f,       // экспрессивность скруглений 0..1
    val motion: Float = 1f,          // интенсивность анимаций; <0.05 = reduced motion
    val compact: Boolean = false     // плотность панелей
)

private val Context.settingsStore by preferencesDataStore("glitchlab_settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val THEME = intPreferencesKey("theme")
        val PALETTE = stringPreferencesKey("palette")
        val SEED = intPreferencesKey("seed")
        val CORNER = floatPreferencesKey("corner")
        val MOTION = floatPreferencesKey("motion")
        val COMPACT = booleanPreferencesKey("compact")
    }

    val flow: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            themeMode = p[K.THEME] ?: 0,
            palette = p[K.PALETTE] ?: "dynamic",
            customSeed = p[K.SEED] ?: 0xFFC6FF00.toInt(),
            corner = p[K.CORNER] ?: 0.65f,
            motion = p[K.MOTION] ?: 1f,
            compact = p[K.COMPACT] ?: false
        )
    }

    suspend fun update(s: AppSettings) {
        context.settingsStore.edit {
            it[K.THEME] = s.themeMode
            it[K.PALETTE] = s.palette
            it[K.SEED] = s.customSeed
            it[K.CORNER] = s.corner
            it[K.MOTION] = s.motion
            it[K.COMPACT] = s.compact
        }
    }
}