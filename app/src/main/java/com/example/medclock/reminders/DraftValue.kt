package com.example.medclock.reminders

/**
 * Generic state holder representing a saved persistent value alongside an uncommitted form draft state.
 *
 * @param T Value type.
 * @property saved Current saved/committed value.
 * @property draft Temporary editable draft value.
 */
data class DraftValue<T>(
    val saved: T,
    val draft: T = saved
) {
    /** Returns `true` if uncommitted draft changes exist. */
    val hasChanges: Boolean get() = draft != saved

    /** Returns updated [DraftValue] instance with new draft content. */
    fun update(value: T): DraftValue<T> = copy(draft = value)

    /** Discards draft changes, resetting draft back to saved value. */
    fun discard(): DraftValue<T> = copy(draft = saved)

    /** Commits current draft state, making draft the new saved value. */
    fun commit(): DraftValue<T> = copy(saved = draft)
}
