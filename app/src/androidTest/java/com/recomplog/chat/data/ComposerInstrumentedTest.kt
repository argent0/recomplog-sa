package com.recomplog.chat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.ui.chat.ChatThreadBuilder
import com.recomplog.chat.ui.chat.ChatThreadItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Isolated DB only — never [AppDatabase.LIVE_DB_NAME]. */
@RunWith(AndroidJUnit4::class)
class ComposerInstrumentedTest {
    private lateinit var dbFile: File
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private lateinit var drafts: DraftRepository
    private lateinit var catalog: ProductCatalogRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val opened = IsolatedTestDatabase.openFresh(context, "composer_test.db")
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
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engineDb = File(context.cacheDir, "composer_test_engine.db").absolutePath
        catalog = ProductCatalogRepository(db.productCacheDao(), CatalogClient(EngineClient(engineDb)))
    }

    @Test
    fun sendAppendsBubbleAndDirtiesOutbox() =
        runBlocking {
            val session = sessions.createSession("composer-send")
            db.productCacheDao().upsertAll(
                listOf(
                    CatalogProduct(
                        hostId = 42,
                        name = "Morixe Instant Oats",
                        referenceUnit = "g",
                        unitKind = "mass",
                    ).toEntity(1L),
                ),
            )

            val plan =
                ComposerSend.plan(
                    nameRaw = "Morixe Instant Oats",
                    quantityRaw = "80",
                    selected = null,
                    sessionProducts = emptyList(),
                    cache = catalog.listCache(),
                    unknownUnit = "ml",
                    date = "2026-08-25",
                    time = "14:40",
                )
            plan.newProduct?.let { drafts.addProduct(session.id, it) }
            drafts.addConsumption(session.id, plan.consumption)

            val doc = drafts.loadDocument(session.id)
            assertEquals(1, doc.consumptions.size)
            assertEquals("Morixe Instant Oats", doc.consumptions[0].name)
            assertEquals("g", doc.consumptions[0].unit)
            assertEquals("14:40", doc.consumptions[0].time)
            assertTrue(drafts.observeOutbox(session.id).first()!!.dirty)

            val items = ChatThreadBuilder.build(doc)
            assertTrue(items.any { it is ChatThreadItem.DateSeparator && it.date == "2026-08-25" })
            assertTrue(items.any { it is ChatThreadItem.TimeSeparator && it.time == "14:40" })
            assertFalse(items.any { it is ChatThreadItem.ProductCard })
        }

    @Test
    fun unknownNameInsertsProductDefAndIsPickable() =
        runBlocking {
            val session = sessions.createSession("composer-unknown")
            val plan =
                ComposerSend.plan(
                    nameRaw = "Session Banana",
                    quantityRaw = "120",
                    selected = null,
                    sessionProducts = emptyList(),
                    cache = emptyList(),
                    unknownUnit = "g",
                    date = "2026-08-01",
                    time = "09:00",
                )
            drafts.addProduct(session.id, plan.newProduct!!)
            drafts.addConsumption(session.id, plan.consumption)

            reopenDb(ApplicationProvider.getApplicationContext())
            val doc = drafts.loadDocument(session.id)
            assertEquals(1, doc.products.size)
            assertEquals("Session Banana", doc.products[0].name)
            val hits = ProductSearch.suggest("ban", doc.products, catalog.listCache())
            assertEquals("Session Banana", hits.single().name)
        }

    @Test
    fun cacheSurvivesReopenForOfflineSearch() =
        runBlocking {
            db.productCacheDao().upsertAll(
                listOf(
                    CatalogProduct(
                        hostId = 7,
                        name = "Cached Milk",
                        referenceUnit = "ml",
                        unitKind = "volume",
                    ).toEntity(1L),
                ),
            )
            reopenDb(ApplicationProvider.getApplicationContext())
            val cached = catalog.listCache()
            assertEquals("Cached Milk", cached.single().name)
            val hit = ProductSearch.resolve("Cached Milk", null, emptyList(), cached)
            assertEquals("ml", UnitAutofill.unitFor(hit!!))
        }

    @Test
    fun parseProductsJson() {
        val body =
            """
            {"success":true,"products":[
              {"id":1,"name":"Oats","kind":"food","reference_quantity":100.0,
               "reference_unit":"g","unit_kind":"mass","score":1.0},
              {"id":2,"name":"Milk","kind":"food","reference_quantity":null,
               "reference_unit":null,"unit_kind":"volume","score":0.5}
            ]}
            """.trimIndent()
        val result = parseBody(body) as CatalogFetch.Ok
        assertEquals(2, result.products.size)
        assertEquals("g", result.products[0].referenceUnit)
        assertEquals("mass", result.products[0].unitKind)
        assertEquals("volume", result.products[1].unitKind)
    }
}
