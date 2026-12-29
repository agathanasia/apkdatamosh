package dev.glitchlab.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.glitchlab.model.GlitchEffect
import dev.glitchlab.model.GlitchType
import dev.glitchlab.model.Preset
import dev.glitchlab.model.defaultParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.presetStore by preferencesDataStore("glitchlab_presets")

class PresetRepository(private val context: Context) {
    private val key = stringPreferencesKey("presets_json")

    val flow: Flow<List<Preset>> = context.presetStore.data.map { p ->
        parse(p[key] ?: "[]")
    }

    suspend fun save(name: String, effects: List<GlitchEffect>) {
        context.presetStore.edit { p ->
            val arr = JSONArray(p[key] ?: "[]")
            val kept = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("name") != name) kept.put(o)
            }
            kept.put(encode(Preset(name, effects)))
            p[key] = kept.toString()
        }
    }

    suspend fun delete(name: String) {
        context.presetStore.edit { p ->
            val arr = JSONArray(p[key] ?: "[]")
            val kept = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("name") != name) kept.put(o)
            }
            p[key] = kept.toString()
        }
    }

    private fun encode(preset: Preset): JSONObject {
        val effects = JSONArray()
        preset.effects.forEach { e ->
            val params = JSONObject()
            e.params.forEach { (k, v) -> params.put(k, v.toDouble()) }
            effects.put(JSONObject().apply {
                put("type", e.type.name)
                put("enabled", e.enabled)
                put("strength", e.strength.toDouble())
                put("seed", e.seed)
                put("params", params)
            })
        }
        return JSONObject().put("name", preset.name).put("effects", effects)
    }

    private fun parse(json: String): List<Preset> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ea = o.getJSONArray("effects")
            val effects = (0 until ea.length()).map { j ->
                val eo = ea.getJSONObject(j)
                val type = GlitchType.valueOf(eo.getString("type"))
                val po = eo.optJSONObject("params") ?: JSONObject()
                val params = defaultParams(type).toMutableMap()
                po.keys().forEach { k -> params[k] = po.getDouble(k).toFloat() }
                GlitchEffect(
                    id = 0,
                    type = type,
                    enabled = eo.optBoolean("enabled", true),
                    strength = eo.optDouble("strength", 0.6).toFloat(),
                    seed = eo.optInt("seed", 7),
                    params = params
                )
            }
            Preset(o.getString("name"), effects)
        }
    } catch (t: Throwable) { emptyList() }
}