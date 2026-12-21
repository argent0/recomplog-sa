package com.recomplog.chat

import android.app.Application
import com.recomplog.chat.data.AppDatabase
import com.recomplog.chat.data.CatalogClient
import com.recomplog.chat.data.DraftRepository
import com.recomplog.chat.data.ExportClient
import com.recomplog.chat.data.FoundationClient
import com.recomplog.chat.data.OutboxFlusher
import com.recomplog.chat.data.ProductCatalogRepository
import com.recomplog.chat.data.ReportClient
import com.recomplog.chat.data.SessionRepository
import com.recomplog.chat.data.SettingsRepository
import com.recomplog.chat.standalone.EngineClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Wires the app to the embedded engine ([EngineClient]): outbox writes,
 * catalog search, reports and exports all go through recomplog-core over
 * JNI. There is no network access.
 */
class RecomplogApp : Application() {
    lateinit var sessionRepository: SessionRepository
        private set
    lateinit var draftRepository: DraftRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var productCatalogRepository: ProductCatalogRepository
        private set
    lateinit var outboxFlusher: OutboxFlusher
        private set
    lateinit var reportClient: ReportClient
        private set
    lateinit var engineClient: EngineClient
        private set
    lateinit var foundationClient: FoundationClient
        private set
    lateinit var exportClient: ExportClient
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.get(this)
        draftRepository = DraftRepository(db.draftDao(), db.sessionDao())
        sessionRepository = SessionRepository(db.sessionDao(), draftRepository)
        settingsRepository = SettingsRepository.from(this)
        engineClient = EngineClient(File(filesDir, "recomplog_standalone.db").absolutePath)
        productCatalogRepository =
            ProductCatalogRepository(db.productCacheDao(), CatalogClient(engineClient))
        foundationClient = FoundationClient(engineClient)
        exportClient = ExportClient(this, engineClient)
        reportClient = ReportClient(engineClient)
        outboxFlusher =
            OutboxFlusher(
                scope = applicationScope,
                sessionRepository = sessionRepository,
                drafts = draftRepository,
                settingsRepository = settingsRepository,
                engine = engineClient,
            )
        outboxFlusher.start()
        // Kick off the (possible) first-run reference-catalog import now, instead of
        // waiting for the first outbox flush.
        applicationScope.launch { engineClient.warmUp() }
    }
}
