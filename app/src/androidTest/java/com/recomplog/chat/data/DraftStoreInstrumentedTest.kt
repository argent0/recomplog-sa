package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Draft CRUD must survive closing the database (process-death stand-in).
 * Uses an isolated file — never [AppDatabase.LIVE_DB_NAME].
 */
@RunWith(AndroidJUnit4::class)
class DraftStoreInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "draft_store_test.db")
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
    fun draftCrudPersistsAcrossDatabaseReopen() =
        runBlocking {
            val session = sessions.createSession("persist-test")
            drafts.addProduct(
                session.id,
                DraftProduct(
                    name = "Morixe Instant Oats",
                    kind = "food",
                    tags = listOf("breakfast", "bulk"),
                    referenceQuantity = 100.0,
                    referenceUnit = "g",
                    macros =
                        DraftMacros(
                            energyKcal = 389.0,
                            proteinG = 13.5,
                            carbohydratesG = 67.0,
                            fatG = 7.0,
                            fiberG = 10.0,
                            sugarsG = 1.0,
                        ),
                ),
            )
            drafts.addConsumption(
                session.id,
                DraftConsumption(
                    date = "2026-07-31",
                    time = "13:00",
                    name = "Morixe Instant Oats",
                    quantity = 80.0,
                    unit = "g",
                ),
            )
            drafts.addScale(
                session.id,
                DraftScale(
                    date = "2026-07-31",
                    weightKg = 76.2,
                    bodyFatPct = 15.1,
                ),
            )
            drafts.addSleep(
                session.id,
                DraftSleep(
                    date = "2026-07-31",
                    totalSleep = "7h 30m",
                ),
            )

            val before = drafts.emitSource(session.id)
            assertTrue(before.startsWith("UUID ${session.id}\nTZ "))
            assertTrue(before.contains("Product:"))
            assertTrue(before.contains("Consumption:"))
            assertTrue(before.contains("Scale:"))
            assertTrue(before.contains("Sleep:"))

            val outbox = db.draftDao().getOutbox(session.id)!!
            assertTrue(outbox.dirty)

            reopenDb(ApplicationProvider.getApplicationContext())

            val after = drafts.emitSource(session.id)
            assertEquals(before, after)

            val doc = drafts.loadDocument(session.id)
            assertEquals(1, doc.products.size)
            assertEquals("Morixe Instant Oats", doc.products[0].name)
            assertEquals(1, doc.consumptions.size)
            assertEquals(1, doc.scale.size)
            assertEquals(1, doc.sleep.size)
            assertEquals("7h 30m", doc.sleep[0].totalSleep)
        }

    @Test
    fun emptySessionEmitsUuidTzOnly() =
        runBlocking {
            val session = sessions.createSession(null)
            val src = drafts.emitSource(session.id)
            assertEquals("UUID ${session.id}\nTZ ${session.tz}\n", src)
        }
}
