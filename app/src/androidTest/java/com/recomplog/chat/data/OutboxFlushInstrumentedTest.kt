package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Isolated DB only — never [AppDatabase.LIVE_DB_NAME]. */
@RunWith(AndroidJUnit4::class)
class OutboxFlushInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "outbox_flush_test.db")
        db = opened.first
        dbFile = opened.second
        wireRepos()
    }

    @After
    fun tearDown() {
        db.close()
        IsolatedTestDatabase.deleteSidecars(dbFile)
    }

    private fun reopenDb(context: Context) {
        db.close()
        db = IsolatedTestDatabase.reopen(context, dbFile)
        wireRepos()
    }

    private fun wireRepos() {
        drafts = DraftRepository(db.draftDao(), db.sessionDao())
        sessions = SessionRepository(db.sessionDao(), drafts)
    }

    @Test
    fun continueInNewMovesUncommittedAndRestoresSnapshot() =
        runBlocking {
            val old = sessions.createSession("flush-continue")
            drafts.addConsumption(
                old.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "13:00",
                    name = "oats",
                    quantity = 80.0,
                    unit = "g",
                ),
            )
            val flushed = drafts.loadDocument(old.id)
            val source = RclEmit.emitSource(flushed)
            drafts.persistFlushSuccess(
                old.id,
                source,
                flushed,
                firstLoadedAt = "2026-08-24T12:00:00Z",
                mutableUntil = "2026-08-25T04:00:00Z",
            )
            drafts.addConsumption(
                old.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "18:00",
                    name = "oats",
                    quantity = 40.0,
                    unit = "g",
                ),
            )
            drafts.markStale(old.id, "2026-08-24T12:00:00Z", "2026-08-25T04:00:00Z")
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    drafts.addConsumption(
                        old.id,
                        DraftConsumption(
                            date = "2026-07-31",
                            time = "19:00",
                            name = "oats",
                            quantity = 10.0,
                            unit = "g",
                        ),
                    )
                }
            }
            val created = drafts.continueInNewSession(old.id)
            assertNotEquals(old.id, created.id)
            assertEquals(old.tz, created.tz)
            assertTrue(created.title.contains("continued"))

            val oldDoc = drafts.loadDocument(old.id)
            assertEquals(1, oldDoc.consumptions.size)
            assertEquals(80.0, oldDoc.consumptions[0].quantity, 0.0)
            assertEquals(LocalSyncTick.LOCKED, oldDoc.consumptions[0].syncTick)
            assertEquals(SessionEntity.HOST_STATE_STALE, sessions.getById(old.id)!!.hostState)

            val newDoc = drafts.loadDocument(created.id)
            assertEquals(1, newDoc.consumptions.size)
            assertEquals(40.0, newDoc.consumptions[0].quantity, 0.0)
            assertEquals(LocalSyncTick.UNFLUSHED, newDoc.consumptions[0].syncTick)

            val context = ApplicationProvider.getApplicationContext<Context>()
            reopenDb(context)
            assertEquals(1, drafts.loadDocument(old.id).consumptions.size)
            assertEquals(1, drafts.loadDocument(created.id).consumptions.size)
        }

    @Test
    fun sweeperRemovesOldStaleOnly() =
        runBlocking {
            val keep = sessions.createSession("keep-stale")
            val drop = sessions.createSession("drop-stale")
            val now = 1_700_000_000_000L
            drafts.markStale(keep.id, null, null, now = now)
            drafts.markStale(drop.id, null, null, now = now - 8L * 86_400_000L)
            val removed = drafts.sweepExpiredStale(now, retentionDays = 7)
            assertEquals(1, removed)
            assertTrue(sessions.getById(keep.id) != null)
            assertTrue(sessions.getById(drop.id) == null)
        }
}
