package com.recomplog.chat.data

/**
 * Delivery ticks: local until the first host check, then nvim-style write status.
 *
 * - [UNFLUSHED] — never included in a successful flush (clock)
 * - [EDITED] — changed since last flush snapshot (pencil)
 * - [ONE_TICK] — host `○ new` / `+ insert`
 * - [FLUSHED] — host `= in db` (two ticks)
 * - [LOCKED] — host `⨯ frozen`
 * - [ERROR] — checker error on this row (red)
 */
enum class LocalSyncTick {
    UNFLUSHED,
    EDITED,
    ONE_TICK,
    FLUSHED,
    LOCKED,
    ERROR,
    ;

    companion object {
        fun fromStorage(raw: String?): LocalSyncTick =
            when (raw) {
                EDITED.name -> EDITED
                ONE_TICK.name -> ONE_TICK
                FLUSHED.name -> FLUSHED
                LOCKED.name -> LOCKED
                ERROR.name -> ERROR
                else -> UNFLUSHED
            }

        fun fromHostWrite(write: String?): LocalSyncTick =
            when (write) {
                "not_loaded", "would_insert" -> ONE_TICK
                "in_sync" -> FLUSHED
                "window_closed" -> LOCKED
                "invalid" -> ERROR
                else -> UNFLUSHED
            }
    }

    /** After a local create or edit: new rows stay unflushed; synced rows become edited. */
    fun afterLocalMutation(): LocalSyncTick =
        when (this) {
            FLUSHED, ONE_TICK, LOCKED -> EDITED
            ERROR -> UNFLUSHED
            UNFLUSHED, EDITED -> this
        }

    fun isUncommitted(): Boolean = this == UNFLUSHED || this == EDITED || this == ERROR || this == ONE_TICK
}
