package com.phamthang.launcher

import android.content.SharedPreferences
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Thread-safe in-memory [SharedPreferences] fake for JVM unit tests.
 * Supports configurable [commitResult], write counters, and optional read failures.
 */
class FakeSharedPreferences : SharedPreferences {

    private val lock = Any()
    private val data = LinkedHashMap<String, Any?>()
    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    @Volatile
    var commitResult: Boolean = true

    @Volatile
    var throwOnRead: Throwable? = null

    var commitCount: Int = 0
        private set

    var applyCount: Int = 0
        private set

    fun resetCounters() {
        synchronized(lock) {
            commitCount = 0
            applyCount = 0
        }
    }

    override fun getAll(): MutableMap<String, *> = synchronized(lock) {
        throwOnRead?.let { throw it }
        LinkedHashMap(data)
    }

    override fun getString(key: String?, defValue: String?): String? = synchronized(lock) {
        throwOnRead?.let { throw it }
        if (key == null || !data.containsKey(key)) return defValue
        return data[key] as String?
    }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        synchronized(lock) {
            throwOnRead?.let { throw it }
            if (key == null || !data.containsKey(key)) return defValues
            val stored = data[key] as Set<String>?
            return stored?.toMutableSet() ?: defValues
        }

    override fun getInt(key: String?, defValue: Int): Int = synchronized(lock) {
        throwOnRead?.let { throw it }
        if (key == null || !data.containsKey(key)) return defValue
        return data[key] as Int
    }

    override fun getLong(key: String?, defValue: Long): Long = synchronized(lock) {
        throwOnRead?.let { throw it }
        if (key == null || !data.containsKey(key)) return defValue
        return data[key] as Long
    }

    override fun getFloat(key: String?, defValue: Float): Float = synchronized(lock) {
        throwOnRead?.let { throw it }
        if (key == null || !data.containsKey(key)) return defValue
        return data[key] as Float
    }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = synchronized(lock) {
        throwOnRead?.let { throw it }
        if (key == null || !data.containsKey(key)) return defValue
        return data[key] as Boolean
    }

    override fun contains(key: String?): Boolean = synchronized(lock) {
        throwOnRead?.let { throw it }
        key != null && data.containsKey(key)
    }

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.remove(listener)
    }

    private fun applyChanges(
        pendingClear: Boolean,
        pending: Map<String, Any?>,
        isCommit: Boolean,
    ): Boolean {
        val changedKeys: List<String?>
        synchronized(lock) {
            if (isCommit) {
                commitCount++
                if (!commitResult) return false
            } else {
                applyCount++
            }
            val touched = LinkedHashSet<String?>()
            if (pendingClear) {
                touched.addAll(data.keys)
                data.clear()
            }
            pending.forEach { (key, value) ->
                if (value === REMOVED) {
                    if (data.remove(key) != null || pendingClear) touched.add(key)
                } else {
                    data[key] = value
                    touched.add(key)
                }
            }
            changedKeys = touched.toList()
        }
        changedKeys.forEach { key ->
            listeners.forEach { listener -> listener.onSharedPreferenceChanged(this, key) }
        }
        return true
    }

    private inner class FakeEditor : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var pendingClear = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value ?: REMOVED
        }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?,
        ): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = values?.toSet() ?: REMOVED
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = REMOVED
        }

        override fun clear(): SharedPreferences.Editor = apply {
            pendingClear = true
        }

        override fun commit(): Boolean = applyChanges(pendingClear, pending, isCommit = true)

        override fun apply() {
            applyChanges(pendingClear, pending, isCommit = false)
        }
    }

    private companion object {
        val REMOVED = Any()
    }
}
