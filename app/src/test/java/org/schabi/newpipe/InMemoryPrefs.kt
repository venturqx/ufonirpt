package org.schabi.newpipe

import android.content.SharedPreferences
import org.mockito.Mockito

/** A [SharedPreferences] that keeps its values in [values], for unit tests. */
internal class InMemoryPrefs : SharedPreferences by Mockito.mock(SharedPreferences::class.java) {
    val values = mutableMapOf<String, Any>()

    override fun contains(key: String): Boolean = key in values

    override fun getString(key: String, defValue: String?): String? = values[key] as String? ?: defValue

    override fun getInt(key: String, defValue: Int): Int = values[key] as Int? ?: defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean = values[key] as Boolean? ?: defValue

    override fun edit(): SharedPreferences.Editor = Editor()

    private inner class Editor : SharedPreferences.Editor by Mockito.mock(SharedPreferences.Editor::class.java) {
        private val pending = mutableMapOf<String, Any?>()

        override fun putString(key: String, value: String?) = also { pending[key] = value }

        override fun putInt(key: String, value: Int) = also { pending[key] = value }

        override fun putBoolean(key: String, value: Boolean) = also { pending[key] = value }

        override fun remove(key: String) = also { pending[key] = null }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            pending.forEach { (key, value) ->
                if (value == null) values.remove(key) else values[key] = value
            }
        }
    }
}
