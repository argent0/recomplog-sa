package com.recomplog.chat.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * **Opt-in only** — writes the live app DB ([AppDatabase.LIVE_DB_NAME]).
 *
 * Default `./gradlew :app:connectedDebugAndroidTest` **skips** this test so
 * owner drafts are not seeded/wiped. Pass instrumentation arg
 * `seed_live_db=true` only when you intentionally want a demo session.
 *
 * ```
 * adb shell am instrument -w \
 *   -e class com.recomplog.chat.data.SeedChatBubblesForDeviceTest \
 *   -e seed_live_db true \
 *   com.recomplog.chat.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 */
@RunWith(AndroidJUnit4::class)
class SeedChatBubblesForDeviceTest {
    @Test
    fun seedProductionDatabase() =
        runBlocking {
            val args = InstrumentationRegistry.getArguments()
            assumeTrue(
                "Skipped: pass -e seed_live_db true to write the live app DB " +
                    "(${AppDatabase.LIVE_DB_NAME}). Default connected tests must not touch it.",
                args.getString("seed_live_db") == "true",
            )

            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            AppDatabase.clearInstance()
            val db = AppDatabase.get(context)
            val drafts = DraftRepository(db.draftDao(), db.sessionDao())
            val sessions = SessionRepository(db.sessionDao(), drafts)

            val existing =
                sessions
                    .observeSessions()
                    .first()
                    .firstOrNull { it.session.title == DraftSeed.DEVICE_TEST_TITLE }

            val sessionId =
                DraftSeed.seedChatBubblesDemo(
                    sessions,
                    drafts,
                    existingSessionId = existing?.session?.id,
                )
            val doc = drafts.loadDocument(sessionId)
            assertTrue(doc.products.size >= 2)
            assertTrue(doc.consumptions.size >= 4)
        }
}
