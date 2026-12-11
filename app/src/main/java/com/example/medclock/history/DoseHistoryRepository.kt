package com.example.medclock.history

import com.example.medclock.data.KeyValueStore
import com.example.medclock.data.RecordCodec
import java.time.LocalDateTime

enum class RecordOutcome { INSERTED, ALREADY_RECORDED }

/**
 *  - One record per scheduled dose ([DoseRecord.doseId]); the first response wins, so a
 *    repeated action - or a late Missed timeout after the user already answered - never
 *    creates a duplicate or overwrites the user's answer.
 *  - Reading never depends on the optional tracking setting, so saved responses stay
 *    readable after tracking is turned off.
 */
class DoseHistoryRepository(private val store: KeyValueStore) {

    fun record(record: DoseRecord): RecordOutcome = synchronized(LOCK) {
        val current = load()
        if (current.any { it.doseId == record.doseId }) {
            RecordOutcome.ALREADY_RECORDED
        } else {
            persist(current + record)
            RecordOutcome.INSERTED
        }
    }

    /** History in time order, newest scheduled dose first. */
    fun getAll(): List<DoseRecord> = load().sortedByDescending { it.scheduledAt }

    fun get(doseId: String): DoseRecord? = load().firstOrNull { it.doseId == doseId }

    /** For "No medication history available". */
    fun isEmpty(): Boolean = load().isEmpty()

    private fun load(): List<DoseRecord> =
        RecordCodec.decode(store.getString(KEY)).mapNotNull { f ->
            runCatching {
                if (f.size != 6) return@runCatching null
                DoseRecord(
                    doseId = f[0],
                    medicationId = f[1],
                    medicationName = f[2],
                    scheduledAt = LocalDateTime.parse(f[3]),
                    respondedAt = f[4].takeIf { it.isNotEmpty() }?.let(LocalDateTime::parse),
                    status = DoseStatus.valueOf(f[5])
                )
            }.getOrNull()
        }

    private fun persist(list: List<DoseRecord>) {
        store.putString(
            KEY,
            RecordCodec.encode(list.map {
                listOf(
                    it.doseId, it.medicationId, it.medicationName, it.scheduledAt.toString(),
                    it.respondedAt?.toString().orEmpty(), it.status.name
                )
            })
        )
    }

    private companion object {
        const val KEY = "dose_history"
        val LOCK = Any()
    }
}
