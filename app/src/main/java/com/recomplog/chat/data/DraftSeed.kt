package com.recomplog.chat.data

/**
 * Test-only seeding for chat-bubble device checks.
 *
 * Not exposed in the product UI. Prefer isolated Room files in androidTest;
 * writing the live [AppDatabase.LIVE_DB_NAME] requires an explicit
 * `seed_live_db=true` instrumentation arg (see SeedChatBubblesForDeviceTest).
 */
object DraftSeed {
    const val DEVICE_TEST_TITLE = "chat-bubbles-device"

    /**
     * Creates (or reuses) a session titled [DEVICE_TEST_TITLE] with product +
     * multi-day consumption rows so the thread shows sticky dates and HH:MM.
     *
     * @return session id
     */
    suspend fun seedChatBubblesDemo(
        sessions: SessionRepository,
        drafts: DraftRepository,
        existingSessionId: String? = null,
    ): String {
        val sessionId =
            existingSessionId
                ?: sessions.createSession(DEVICE_TEST_TITLE).id

        // Clear prior demo rows when re-seeding the same session.
        val doc = drafts.loadDocument(sessionId)
        for (c in doc.consumptions) {
            drafts.deleteConsumption(sessionId, c.localId)
        }
        for (p in doc.products) {
            drafts.deleteProduct(sessionId, p.localId)
        }

        drafts.addProduct(
            sessionId,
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
        drafts.addProduct(
            sessionId,
            DraftProduct(
                name = "Store Hummus",
                kind = "food",
                tags = listOf("lunch"),
                referenceQuantity = 100.0,
                referenceUnit = "g",
                macros =
                    DraftMacros(
                        energyKcal = 166.0,
                        proteinG = 7.0,
                        carbohydratesG = 14.0,
                        fatG = 9.0,
                        fiberG = 6.0,
                        sugarsG = 0.5,
                    ),
            ),
        )
        drafts.addConsumption(
            sessionId,
            DraftConsumption(
                date = "2026-07-31",
                time = "13:00",
                name = "Morixe Instant Oats",
                quantity = 80.0,
                unit = "g",
            ),
        )
        drafts.addConsumption(
            sessionId,
            DraftConsumption(
                date = "2026-07-31",
                time = "13:00",
                name = "Store Hummus",
                quantity = 50.0,
                unit = "g",
            ),
        )
        drafts.addConsumption(
            sessionId,
            DraftConsumption(
                date = "2026-07-31",
                time = "20:30",
                name = "Morixe Instant Oats",
                quantity = 40.0,
                unit = "g",
            ),
        )
        drafts.addConsumption(
            sessionId,
            DraftConsumption(
                date = "2026-08-01",
                time = "8:15",
                name = "Store Hummus",
                quantity = 100.0,
                unit = "g",
            ),
        )
        return sessionId
    }
}
