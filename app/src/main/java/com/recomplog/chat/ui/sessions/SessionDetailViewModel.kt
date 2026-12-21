package com.recomplog.chat.ui.sessions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.R
import com.recomplog.chat.data.CatalogFetch
import com.recomplog.chat.data.CatalogProduct
import com.recomplog.chat.data.ComposerSend
import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.DraftDocument
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.DraftRepository
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.DraftSleep
import com.recomplog.chat.data.DraftSnapshot
import com.recomplog.chat.data.OutboxFlusher
import com.recomplog.chat.data.ProductCatalogRepository
import com.recomplog.chat.data.ProductHit
import com.recomplog.chat.data.ProductSearch
import com.recomplog.chat.data.ScaleSend
import com.recomplog.chat.data.SessionCivilTime
import com.recomplog.chat.data.SessionEntity
import com.recomplog.chat.data.SessionRepository
import com.recomplog.chat.data.SettingsRepository
import com.recomplog.chat.data.SleepSend
import com.recomplog.chat.data.UnitAutofill
import com.recomplog.chat.ui.chat.ChatThreadBuilder
import com.recomplog.chat.ui.chat.ChatThreadItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ComposerUiState(
    val mode: ComposerMode = ComposerMode.MEAL,
    val query: String = "",
    val quantity: String = "",
    val unit: String = UnitAutofill.MASS,
    val unitLocked: Boolean = false,
    val date: String = "",
    val time: String = "",
    val allowMidnight: Boolean = false,
    val suggestions: List<ProductHit> = emptyList(),
    val sendError: String? = null,
    val catalogError: String? = null,
    val sending: Boolean = false,
    val canSend: Boolean = false,
    val scaleUpdating: Boolean = false,
    val sleepUpdating: Boolean = false,
    val sleepMore: Boolean = false,
    val weightKg: String = "",
    val bodyFatPct: String = "",
    val skeletalMusclePct: String = "",
    val visceralFatLevel: String = "",
    val restingMetabolismKcal: String = "",
    val totalSleep: String = "",
    val rem: String = "",
    val deep: String = "",
    val awake: String = "",
    val heartRate: String = "",
    val hypopnea: String = "",
    val respiratoryRate: String = "",
    val bedtime: String = "",
    val wakeTime: String = "",
    val timeInBed: String = "",
    val light: String = "",
    val sleepEfficiency: String = "",
    val sleepScore: String = "",
    val quality: String = "",
    val awakenings: String = "",
    val notes: String = "",
)

data class SessionDetailUiState(
    val session: SessionEntity? = null,
    val document: DraftDocument? = null,
    val threadItems: List<ChatThreadItem> = emptyList(),
    val editError: String? = null,
    val composer: ComposerUiState = ComposerUiState(),
    val outboxDirty: Boolean = false,
    val outboxError: String? = null,
    val frozen: Boolean = false,
    val mutableUntil: String? = null,
    val hasUncommitted: Boolean = false,
)

private data class ComposerDraft(
    val mode: ComposerMode = ComposerMode.MEAL,
    val query: String = "",
    val selected: ProductHit? = null,
    val quantity: String = "",
    val unknownUnit: String = UnitAutofill.MASS,
    val date: String = "",
    val time: String = "",
    val allowMidnight: Boolean = false,
    val sendError: String? = null,
    val sending: Boolean = false,
    val sleepMore: Boolean = false,
    val weightKg: String = "",
    val bodyFatPct: String = "",
    val skeletalMusclePct: String = "",
    val visceralFatLevel: String = "",
    val restingMetabolismKcal: String = "",
    val totalSleep: String = "",
    val rem: String = "",
    val deep: String = "",
    val awake: String = "",
    val heartRate: String = "",
    val hypopnea: String = "",
    val respiratoryRate: String = "",
    val bedtime: String = "",
    val wakeTime: String = "",
    val timeInBed: String = "",
    val light: String = "",
    val sleepEfficiency: String = "",
    val sleepScore: String = "",
    val quality: String = "",
    val awakenings: String = "",
    val notes: String = "",
)

class SessionDetailViewModel(
    application: Application,
    private val sessionId: String,
    private val sessionRepository: SessionRepository,
    private val draftRepository: DraftRepository,
    private val catalogRepository: ProductCatalogRepository,
    private val settingsRepository: SettingsRepository,
    private val outboxFlusher: OutboxFlusher? = null,
) : AndroidViewModel(application) {
    /** Fallback copy for generic failures with no [Throwable.message] of their
     * own — the only reason this touches [Application] at all. */
    private fun str(resId: Int): String = getApplication<Application>().getString(resId)

    private val editError = MutableStateFlow<String?>(null)
    private val composerDraft = MutableStateFlow(ComposerDraft())
    private val hostHits = MutableStateFlow<List<CatalogProduct>>(emptyList())
    private val catalogError = MutableStateFlow<String?>(null)
    private var clockInitialized = false
    private var searchJob: Job? = null
    val uiState: StateFlow<SessionDetailUiState> =
        combine(
            combine(
                sessionRepository.observeSession(sessionId),
                draftRepository.observeDocument(sessionId),
                editError,
                composerDraft,
                catalogRepository.observeCache(),
            ) { session, document, err, draft, cache ->
                Triple(session, document, err) to (draft to cache)
            },
            combine(
                draftRepository.observeOutbox(sessionId),
                hostHits,
                catalogError,
            ) { outbox, hits, catErr ->
                Triple(outbox, hits, catErr)
            },
        ) { packed, extra ->
            val (triple, draftAndCache) = packed
            val (session, document, err) = triple
            val (draft, cache) = draftAndCache
            val (outbox, hits, catErr) = extra
            SessionDetailUiState(
                session = session,
                document = document,
                threadItems = document?.let { ChatThreadBuilder.build(it) }.orEmpty(),
                editError = err,
                composer =
                    buildComposer(
                        draft,
                        document,
                        cache,
                        hits,
                        catErr,
                    ),
                outboxDirty = outbox?.dirty == true,
                outboxError = outbox?.lastError,
                frozen = session?.isFrozen == true,
                mutableUntil = session?.mutableUntil,
                hasUncommitted = document?.let { DraftSnapshot.hasUncommitted(it) } == true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionDetailUiState())

    init {
        viewModelScope.launch {
            val session = sessionRepository.observeSession(sessionId).first()
            if (session != null && !clockInitialized) {
                val civil = SessionCivilTime.now(session.tz)
                composerDraft.update {
                    it.copy(date = civil.date, time = civil.time)
                }
                clockInitialized = true
            }
        }
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            when (val result = catalogRepository.refresh("")) {
                is CatalogFetch.Ok -> catalogError.value = null
                is CatalogFetch.Failed -> catalogError.value = result.message
            }
        }
    }

    fun onModeChange(mode: ComposerMode) {
        composerDraft.update { it.copy(mode = mode, sendError = null) }
    }

    fun onToggleSleepMore() {
        composerDraft.update { it.copy(sleepMore = !it.sleepMore) }
    }

    fun onBodyField(
        field: BodyField,
        value: String,
    ) {
        composerDraft.update { cur ->
            when (field) {
                BodyField.WEIGHT_KG -> cur.copy(weightKg = value, sendError = null)
                BodyField.BODY_FAT -> cur.copy(bodyFatPct = value, sendError = null)
                BodyField.MUSCLE -> cur.copy(skeletalMusclePct = value, sendError = null)
                BodyField.VISCERAL -> cur.copy(visceralFatLevel = value, sendError = null)
                BodyField.RMR -> cur.copy(restingMetabolismKcal = value, sendError = null)
                BodyField.TOTAL_SLEEP -> cur.copy(totalSleep = value, sendError = null)
                BodyField.REM -> cur.copy(rem = value, sendError = null)
                BodyField.DEEP -> cur.copy(deep = value, sendError = null)
                BodyField.AWAKE -> cur.copy(awake = value, sendError = null)
                BodyField.HR -> cur.copy(heartRate = value, sendError = null)
                BodyField.HYPOPNEA -> cur.copy(hypopnea = value, sendError = null)
                BodyField.RR -> cur.copy(respiratoryRate = value, sendError = null)
                BodyField.BEDTIME -> cur.copy(bedtime = value, sendError = null)
                BodyField.WAKE -> cur.copy(wakeTime = value, sendError = null)
                BodyField.TIME_IN_BED -> cur.copy(timeInBed = value, sendError = null)
                BodyField.LIGHT -> cur.copy(light = value, sendError = null)
                BodyField.EFFICIENCY -> cur.copy(sleepEfficiency = value, sendError = null)
                BodyField.SCORE -> cur.copy(sleepScore = value, sendError = null)
                BodyField.QUALITY -> cur.copy(quality = value, sendError = null)
                BodyField.AWAKENINGS -> cur.copy(awakenings = value, sendError = null)
                BodyField.NOTES -> cur.copy(notes = value, sendError = null)
            }
        }
    }

    fun onQueryChange(value: String) {
        composerDraft.update { cur ->
            val keep =
                cur.selected != null &&
                    cur.selected.name.equals(
                        ProductSearch.stripSurroundingQuotes(value),
                        ignoreCase = true,
                    )
            cur.copy(
                query = value,
                selected = if (keep) cur.selected else null,
                sendError = null,
            )
        }
        scheduleCatalogSearch(value)
    }

    fun onSelectProduct(hit: ProductHit) {
        composerDraft.update {
            it.copy(query = hit.name, selected = hit, sendError = null)
        }
    }

    fun onQuantityChange(value: String) {
        composerDraft.update { it.copy(quantity = sanitizeQuantity(value), sendError = null) }
    }

    fun onUnknownUnitChange(unit: String) {
        composerDraft.update { it.copy(unknownUnit = unit, sendError = null) }
    }

    fun onEventTimeChange(
        date: String,
        time: String,
    ) {
        composerDraft.update {
            it.copy(date = date, time = time, sendError = null)
        }
    }

    fun onAllowMidnightChange(allow: Boolean) {
        composerDraft.update { it.copy(allowMidnight = allow, sendError = null) }
    }

    fun clearEditError() {
        editError.value = null
    }

    fun retryFlush() {
        outboxFlusher?.retry(sessionId)
    }

    fun continueInNewSession(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val created = draftRepository.continueInNewSession(sessionId)
                outboxFlusher?.schedule(created.id)
                onCreated(created.id)
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_continue_failed)
            }
        }
    }

    fun send() {
        if (uiState.value.frozen) return
        if (composerDraft.value.sending) return
        when (composerDraft.value.mode) {
            ComposerMode.MEAL -> sendMeal()
            ComposerMode.SCALE -> sendScale()
            ComposerMode.SLEEP -> sendSleep()
        }
    }

    private fun sendMeal() {
        viewModelScope.launch {
            composerDraft.update { it.copy(sending = true, sendError = null) }
            try {
                val document = draftRepository.loadDocument(sessionId)
                val cache = catalogRepository.listCache()
                val draft = composerDraft.value
                val plan =
                    ComposerSend.plan(
                        nameRaw = draft.query,
                        quantityRaw = draft.quantity,
                        selected = draft.selected,
                        sessionProducts = document.products,
                        cache = cache,
                        unknownUnit = draft.unknownUnit,
                        date = draft.date,
                        time = draft.time,
                        allowMidnight = draft.allowMidnight,
                    )
                plan.newProduct?.let { draftRepository.addProduct(sessionId, it) }
                draftRepository.addConsumption(sessionId, plan.consumption)
                composerDraft.update {
                    it.copy(
                        query = "",
                        selected = null,
                        quantity = "",
                        sending = false,
                        sendError = null,
                    )
                }
            } catch (e: IllegalArgumentException) {
                composerDraft.update { it.copy(sending = false, sendError = e.message) }
            } catch (e: Exception) {
                composerDraft.update {
                    it.copy(sending = false, sendError = e.message ?: str(R.string.error_send_failed))
                }
            }
        }
    }

    private fun sendScale() {
        viewModelScope.launch {
            composerDraft.update { it.copy(sending = true, sendError = null) }
            try {
                val draft = composerDraft.value
                val sample =
                    ScaleSend.plan(
                        date = draft.date,
                        weightKg = draft.weightKg,
                        bodyFatPct = draft.bodyFatPct,
                        skeletalMusclePct = draft.skeletalMusclePct,
                        visceralFatLevel = draft.visceralFatLevel,
                        restingMetabolismKcal = draft.restingMetabolismKcal,
                    )
                draftRepository.upsertScale(sessionId, sample)
                composerDraft.update {
                    it.copy(
                        sending = false,
                        sendError = null,
                        weightKg = "",
                        bodyFatPct = "",
                        skeletalMusclePct = "",
                        visceralFatLevel = "",
                        restingMetabolismKcal = "",
                    )
                }
            } catch (e: IllegalArgumentException) {
                composerDraft.update { it.copy(sending = false, sendError = e.message) }
            } catch (e: Exception) {
                composerDraft.update {
                    it.copy(sending = false, sendError = e.message ?: str(R.string.error_send_failed))
                }
            }
        }
    }

    private fun sendSleep() {
        viewModelScope.launch {
            composerDraft.update { it.copy(sending = true, sendError = null) }
            try {
                val draft = composerDraft.value
                val sample =
                    SleepSend.plan(
                        date = draft.date,
                        bedtime = draft.bedtime,
                        wakeTime = draft.wakeTime,
                        timeInBed = draft.timeInBed,
                        totalSleep = draft.totalSleep,
                        rem = draft.rem,
                        deep = draft.deep,
                        light = draft.light,
                        awake = draft.awake,
                        sleepEfficiency = draft.sleepEfficiency,
                        sleepScore = draft.sleepScore,
                        quality = draft.quality,
                        awakenings = draft.awakenings,
                        heartRate = draft.heartRate,
                        hypopnea = draft.hypopnea,
                        respiratoryRate = draft.respiratoryRate,
                        notes = draft.notes,
                    )
                draftRepository.upsertSleep(sessionId, sample)
                composerDraft.update {
                    it.copy(
                        sending = false,
                        sendError = null,
                        totalSleep = "",
                        rem = "",
                        deep = "",
                        awake = "",
                        heartRate = "",
                        hypopnea = "",
                        respiratoryRate = "",
                        bedtime = "",
                        wakeTime = "",
                        timeInBed = "",
                        light = "",
                        sleepEfficiency = "",
                        sleepScore = "",
                        quality = "",
                        awakenings = "",
                        notes = "",
                    )
                }
            } catch (e: IllegalArgumentException) {
                composerDraft.update { it.copy(sending = false, sendError = e.message) }
            } catch (e: Exception) {
                composerDraft.update {
                    it.copy(sending = false, sendError = e.message ?: str(R.string.error_send_failed))
                }
            }
        }
    }

    fun addProduct(
        product: DraftProduct,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                require(product.name.isNotBlank()) { str(R.string.error_name_required) }
                draftRepository.addProduct(sessionId, product)
                val unit = UnitAutofill.unitFor(product) ?: composerDraft.value.unknownUnit
                composerDraft.update {
                    it.copy(
                        query = product.name,
                        selected =
                            ProductHit(
                                name = product.name,
                                productId = product.productId,
                                kind = product.kind,
                                referenceQuantity = product.referenceQuantity,
                                referenceUnit = product.referenceUnit,
                                fromSession = true,
                            ),
                        unknownUnit = unit,
                        sendError = null,
                    )
                }
                onSuccess()
            } catch (e: IllegalArgumentException) {
                composerDraft.update { it.copy(sendError = e.message) }
            } catch (e: Exception) {
                composerDraft.update { it.copy(sendError = e.message ?: str(R.string.error_save_product_failed)) }
            }
        }
    }

    fun updateConsumption(
        item: DraftConsumption,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.updateConsumption(sessionId, item)
                editError.value = null
                onSuccess()
            } catch (e: IllegalArgumentException) {
                editError.value = e.message
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_update_failed)
            }
        }
    }

    fun deleteConsumption(
        localId: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.deleteConsumption(sessionId, localId)
                editError.value = null
                onSuccess()
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_delete_failed)
            }
        }
    }

    fun updateProduct(
        product: DraftProduct,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.updateProduct(sessionId, product)
                editError.value = null
                onSuccess()
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_update_failed)
            }
        }
    }

    fun deleteProduct(
        localId: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.deleteProduct(sessionId, localId)
                editError.value = null
                onSuccess()
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_delete_failed)
            }
        }
    }

    fun updateScale(
        sample: DraftScale,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.updateScale(sessionId, sample)
                editError.value = null
                onSuccess()
            } catch (e: IllegalArgumentException) {
                editError.value = e.message
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_update_failed)
            }
        }
    }

    fun deleteScale(
        localId: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.deleteScale(sessionId, localId)
                editError.value = null
                onSuccess()
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_delete_failed)
            }
        }
    }

    fun updateSleep(
        sample: DraftSleep,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.updateSleep(sessionId, sample)
                editError.value = null
                onSuccess()
            } catch (e: IllegalArgumentException) {
                editError.value = e.message
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_update_failed)
            }
        }
    }

    fun deleteSleep(
        localId: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                draftRepository.deleteSleep(sessionId, localId)
                editError.value = null
                onSuccess()
            } catch (e: Exception) {
                editError.value = e.message ?: str(R.string.error_delete_failed)
            }
        }
    }

    private fun scheduleCatalogSearch(query: String) {
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch {
                delay(250)
                val settings = settingsRepository.settings.first()
                when (val result = catalogRepository.refresh(query)) {
                    is CatalogFetch.Ok -> {
                        hostHits.value = result.products
                        catalogError.value = null
                    }
                    is CatalogFetch.Failed -> {
                        hostHits.value = emptyList()
                        catalogError.value = result.message
                    }
                }
            }
    }

    class Factory(
        private val application: Application,
        private val sessionId: String,
        private val sessionRepository: SessionRepository,
        private val draftRepository: DraftRepository,
        private val catalogRepository: ProductCatalogRepository,
        private val settingsRepository: SettingsRepository,
        private val outboxFlusher: OutboxFlusher? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SessionDetailViewModel::class.java)) {
                return SessionDetailViewModel(
                    application,
                    sessionId,
                    sessionRepository,
                    draftRepository,
                    catalogRepository,
                    settingsRepository,
                    outboxFlusher,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}

internal fun sanitizeQuantity(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
    val normalized = filtered.replace(',', '.')
    val dot = normalized.indexOf('.')
    return if (dot < 0) {
        normalized
    } else {
        normalized.substring(0, dot + 1) +
            normalized.substring(dot + 1).replace(".", "")
    }
}

private fun buildComposer(
    draft: ComposerDraft,
    document: DraftDocument?,
    cache: List<CatalogProduct>,
    hostHits: List<CatalogProduct> = emptyList(),
    catalogError: String? = null,
): ComposerUiState {
    val sessionProducts = document?.products.orEmpty()
    val suggestions =
        ProductSearch.suggest(
            draft.query,
            sessionProducts,
            cache,
            hostHits = hostHits,
        )
    val hit = ProductSearch.resolve(draft.query, draft.selected, sessionProducts, cache)
    val knownUnit = hit?.let { UnitAutofill.unitFor(it) }
    val unitLocked = knownUnit != null
    val unit = knownUnit ?: draft.unknownUnit
    val nameOk = ProductSearch.stripSurroundingQuotes(draft.query).isNotEmpty()
    val qty = draft.quantity.replace(',', '.').toDoubleOrNull()
    val qtyOk = qty != null && qty > 0.0 && qty.isFinite()
    val clockOk = draft.date.isNotBlank() && draft.time.isNotBlank()
    val dateOk = draft.date.isNotBlank()
    val scaleAny =
        listOf(
            draft.weightKg,
            draft.bodyFatPct,
            draft.skeletalMusclePct,
            draft.visceralFatLevel,
            draft.restingMetabolismKcal,
        ).any { it.isNotBlank() }
    val sleepAny =
        listOf(
            draft.totalSleep,
            draft.rem,
            draft.deep,
            draft.awake,
            draft.heartRate,
            draft.hypopnea,
            draft.respiratoryRate,
            draft.bedtime,
            draft.wakeTime,
            draft.timeInBed,
            draft.light,
            draft.sleepEfficiency,
            draft.sleepScore,
            draft.quality,
            draft.awakenings,
            draft.notes,
        ).any { it.isNotBlank() }
    val canSend =
        !draft.sending &&
            when (draft.mode) {
                ComposerMode.MEAL -> nameOk && qtyOk && clockOk
                ComposerMode.SCALE -> dateOk && scaleAny
                ComposerMode.SLEEP -> dateOk && sleepAny
            }
    return ComposerUiState(
        mode = draft.mode,
        query = draft.query,
        quantity = draft.quantity,
        unit = unit,
        unitLocked = unitLocked,
        date = draft.date,
        time = draft.time,
        allowMidnight = draft.allowMidnight,
        suggestions = suggestions,
        sendError = draft.sendError,
        catalogError = catalogError,
        sending = draft.sending,
        canSend = canSend,
        scaleUpdating = document?.scale?.any { it.date == draft.date } == true,
        sleepUpdating = document?.sleep?.any { it.date == draft.date } == true,
        sleepMore = draft.sleepMore,
        weightKg = draft.weightKg,
        bodyFatPct = draft.bodyFatPct,
        skeletalMusclePct = draft.skeletalMusclePct,
        visceralFatLevel = draft.visceralFatLevel,
        restingMetabolismKcal = draft.restingMetabolismKcal,
        totalSleep = draft.totalSleep,
        rem = draft.rem,
        deep = draft.deep,
        awake = draft.awake,
        heartRate = draft.heartRate,
        hypopnea = draft.hypopnea,
        respiratoryRate = draft.respiratoryRate,
        bedtime = draft.bedtime,
        wakeTime = draft.wakeTime,
        timeInBed = draft.timeInBed,
        light = draft.light,
        sleepEfficiency = draft.sleepEfficiency,
        sleepScore = draft.sleepScore,
        quality = draft.quality,
        awakenings = draft.awakenings,
        notes = draft.notes,
    )
}
