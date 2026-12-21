package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.recomplog.chat.ui.chat.ChatThreadBuilder
import com.recomplog.chat.ui.chat.ChatThreadItem
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScaleSleepInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "scale_sleep_test.db")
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
    fun sameDateUpsertUpdatesOneBubbleAndPersists() =
        runBlocking {
            val session = sessions.createSession("scale-sleep")
            drafts.upsertScale(
                session.id,
                DraftScale(date = "2026-08-25", weightKg = 76.2),
            )
            drafts.upsertScale(
                session.id,
                DraftScale(date = "2026-08-25", weightKg = 76.8, bodyFatPct = 15.1),
            )
            drafts.upsertSleep(
                session.id,
                DraftSleep(date = "2026-08-25", totalSleep = "7h 1m"),
            )
            drafts.upsertSleep(
                session.id,
                DraftSleep(date = "2026-08-25", totalSleep = "6h 50m", rem = "1h 30m"),
            )

            var doc = drafts.loadDocument(session.id)
            assertEquals(1, doc.scale.size)
            assertEquals(76.8, doc.scale[0].weightKg!!, 0.0)
            assertEquals(15.1, doc.scale[0].bodyFatPct!!, 0.0)
            assertEquals(1, doc.sleep.size)
            assertEquals("6h 50m", doc.sleep[0].totalSleep)
            assertEquals("1h 30m", doc.sleep[0].rem)

            val items = ChatThreadBuilder.build(doc)
            assertTrue(items.any { it is ChatThreadItem.DateSeparator && it.date == "2026-08-25" })
            assertEquals(1, items.filterIsInstance<ChatThreadItem.ScaleBubble>().size)
            assertEquals(1, items.filterIsInstance<ChatThreadItem.SleepBubble>().size)

            drafts.updateScale(session.id, doc.scale[0].copy(weightKg = 77.0))
            drafts.deleteSleep(session.id, doc.sleep[0].localId)

            db.close()
            db = IsolatedTestDatabase.reopen(ApplicationProvider.getApplicationContext(), dbFile)
            drafts = DraftRepository(db.draftDao(), db.sessionDao())
            sessions = SessionRepository(db.sessionDao(), drafts)

            doc = drafts.loadDocument(session.id)
            assertEquals(77.0, doc.scale.single().weightKg!!, 0.0)
            assertTrue(doc.sleep.isEmpty())
        }
}
