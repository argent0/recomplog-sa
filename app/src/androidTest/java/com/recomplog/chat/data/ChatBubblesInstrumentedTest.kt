package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.recomplog.chat.ui.chat.ChatThreadBuilder
import com.recomplog.chat.ui.chat.ChatThreadItem
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Isolated DB only — never [AppDatabase.LIVE_DB_NAME]. */
@RunWith(AndroidJUnit4::class)
class ChatBubblesInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "chat_bubbles_test.db")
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
    fun seedBuildsEventTimeThreadAndEditDeletePersist() =
        runBlocking {
            val sessionId = DraftSeed.seedChatBubblesDemo(sessions, drafts)
            val before = drafts.loadDocument(sessionId)
            val items = ChatThreadBuilder.build(before)

            assertTrue(items.any { it is ChatThreadItem.ProductCard })
            assertTrue(items.any { it is ChatThreadItem.DateSeparator && it.date == "2026-07-31" })
            assertTrue(items.any { it is ChatThreadItem.DateSeparator && it.date == "2026-08-01" })
            assertTrue(items.any { it is ChatThreadItem.TimeSeparator && it.time == "13:00" })
            assertTrue(items.any { it is ChatThreadItem.TimeSeparator && it.time == "20:30" })
            assertTrue(items.any { it is ChatThreadItem.TimeSeparator && it.time == "08:15" })
            assertFalse(items.any { "uuid" in it.key.lowercase() })

            val oats =
                before.consumptions.first { it.name == "Morixe Instant Oats" && it.time == "13:00" }
            drafts.updateConsumption(
                sessionId,
                oats.copy(quantity = 90.0),
            )
            drafts.deleteConsumption(
                sessionId,
                before.consumptions.first { it.time == "20:30" }.localId,
            )

            reopenDb(ApplicationProvider.getApplicationContext())

            val after = drafts.loadDocument(sessionId)
            assertEquals(3, after.consumptions.size)
            assertTrue(after.consumptions.any { it.quantity == 90.0 })
            assertFalse(after.consumptions.any { it.time == "20:30" })
            assertEquals(LocalSyncTick.UNFLUSHED, after.consumptions.first { it.quantity == 90.0 }.syncTick)
        }

    @Test
    fun midnightRefusedWithoutAllow() =
        runBlocking {
            val session = sessions.createSession("midnight")
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    drafts.addConsumption(
                        session.id,
                        DraftConsumption(
                            date = "2026-07-31",
                            time = "00:00",
                            name = "Oats",
                            quantity = 10.0,
                            unit = "g",
                            allowMidnight = false,
                        ),
                    )
                }
            }
            drafts.addConsumption(
                session.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "00:00",
                    name = "Oats",
                    quantity = 10.0,
                    unit = "g",
                    allowMidnight = true,
                ),
            )
            assertEquals(1, drafts.loadDocument(session.id).consumptions.size)
        }

    @Test
    fun editOfFlushedRowBecomesEditedTick() =
        runBlocking {
            val session = sessions.createSession("tick")
            val id =
                drafts.addProduct(
                    session.id,
                    DraftProduct(name = "Oats", kind = "food"),
                )
            // Simulate the outbox flusher marking the row flushed.
            val row = db.draftDao().listProducts(session.id).first { it.id == id }
            db.draftDao().updateProduct(row.copy(syncTick = LocalSyncTick.FLUSHED.name))

            drafts.updateProduct(
                session.id,
                DraftProduct(localId = id, name = "Oats renamed", kind = "food"),
            )
            val updated = drafts.loadDocument(session.id).products.first()
            assertEquals("Oats renamed", updated.name)
            assertEquals(LocalSyncTick.EDITED, updated.syncTick)
        }
}
