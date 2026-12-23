package com.vui.vaporwave.data.prefs

import android.content.SharedPreferences

/** An in-memory SharedPreferences, enough for the migration. */
internal class FakePrefs(
    vararg initial: Pair<String, Any>,
) : SharedPreferences {
    var commitsSucceed = true

    private val values = mutableMapOf<String, Any?>().apply { putAll(initial) }

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(
        key: String,
        defValue: String?,
    ) = values[key] as? String ?: defValue

    override fun getStringSet(
        key: String,
        defValues: MutableSet<String>?,
    ): MutableSet<String>? = (values[key] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet() ?: defValues

    override fun getInt(
        key: String,
        defValue: Int,
    ) = values[key] as? Int ?: defValue

    override fun getLong(
        key: String,
        defValue: Long,
    ) = values[key] as? Long ?: defValue

    override fun getFloat(
        key: String,
        defValue: Float,
    ) = values[key] as? Float ?: defValue

    override fun getBoolean(
        key: String,
        defValue: Boolean,
    ) = values[key] as? Boolean ?: defValue

    override fun contains(key: String) = values.containsKey(key)

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun edit(): SharedPreferences.Editor =
        object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()

            private fun put(
                key: String,
                value: Any?,
            ) = also { pending[key] = value }

            override fun putString(
                key: String,
                value: String?,
            ) = put(key, value)

            override fun putStringSet(
                key: String,
                values: MutableSet<String>?,
            ) = put(key, values)

            override fun putInt(
                key: String,
                value: Int,
            ) = put(key, value)

            override fun putLong(
                key: String,
                value: Long,
            ) = put(key, value)

            override fun putFloat(
                key: String,
                value: Float,
            ) = put(key, value)

            override fun putBoolean(
                key: String,
                value: Boolean,
            ) = put(key, value)

            override fun remove(key: String) = also { removals += key }

            override fun clear() = also { removals += values.keys }

            override fun commit(): Boolean {
                removals.forEach { values.remove(it) }
                values.putAll(pending)
                return commitsSucceed
            }

            override fun apply() {
                commit()
            }
        }
}
