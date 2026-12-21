package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SessionDiagnosticsInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "session_diag_test.db")
        db = opened.first
        dbFile = opened.second
        drafts = DraftRepository(db.draftDao(), db.sessionDao())
        sessions = SessionRepository(db.sessionDao(), drafts)
    }

    @After
    fun tearDown() {
        db.close()
        IsolatedTestDatabase.deleteSidecars(dbFile)
    }

    @Test
    fun emitContainsUuidTzAndConsumptionNotAsChatIdentity() =
        runBlocking {
            val session = sessions.createSession("diag")
            drafts.addConsumption(
                session.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "13:00",
                    name = "oats",
                    quantity = 80.0,
                    unit = "g",
                ),
            )
            val text = drafts.emitSource(session.id)
            assertTrue(text.startsWith("UUID ${session.id}"))
            assertTrue(text.contains("TZ ${session.tz}"))
            assertTrue(text.contains("Consumption:"))
            assertTrue(text.contains("\"oats\""))
            assertEquals("—", SessionInfoFormat.windowOrDash(session.firstLoadedAt))
        }

    @Test
    fun applyUuidStatusMutableWritesWindowWithoutWipingDraft() =
        runBlocking {
            val session = sessions.createSession("diag-status")
            drafts.addConsumption(
                session.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "13:00",
                    name = "oats",
                    quantity = 80.0,
                    unit = "g",
                ),
            )
            sessions.applyUuidStatus(
                session.id,
                UuidStatusResult(
                    httpCode = 200,
                    success = true,
                    state = "mutable",
                    firstLoadedAt = "2026-08-24T12:00:00Z",
                    mutableUntil = "2026-08-25T04:00:00Z",
                ),
            )
            val after = sessions.getById(session.id)!!
            assertEquals(SessionEntity.HOST_STATE_LOADED, after.hostState)
            assertEquals("2026-08-24T12:00:00Z", after.firstLoadedAt)
            assertEquals("2026-08-25T04:00:00Z", after.mutableUntil)
            assertEquals(1, drafts.loadDocument(session.id).consumptions.size)
        }

    @Test
    fun notLoadedOnlyFlipsHostState() =
        runBlocking {
            val session = sessions.createSession("diag-404")
            drafts.addConsumption(
                session.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "13:00",
                    name = "oats",
                    quantity = 10.0,
                    unit = "g",
                ),
            )
            sessions.applyUuidStatus(
                session.id,
                UuidStatusResult(
                    httpCode = 404,
                    success = false,
                    state = "not_loaded",
                ),
            )
            assertEquals(SessionEntity.HOST_STATE_DRAFT, sessions.getById(session.id)!!.hostState)
            assertFalse(drafts.loadDocument(session.id).consumptions.isEmpty())
        }
}
