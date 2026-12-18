package com.licorera.pagosmonitor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.licorera.pagosmonitor.analytics.ChartRange
import com.licorera.pagosmonitor.analytics.FinanceAnalytics
import com.licorera.pagosmonitor.analytics.FinanceStats
import com.licorera.pagosmonitor.analytics.ShiftConfig
import com.licorera.pagosmonitor.data.AppDatabase
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.PreferencesManager
import com.licorera.pagosmonitor.data.RawNotificationEntity
import com.licorera.pagosmonitor.data.ShiftEventEntity
import com.licorera.pagosmonitor.parser.PaymentChannel
import com.licorera.pagosmonitor.service.PaymentIngressProcessor
import com.licorera.pagosmonitor.service.PaymentNotificationListenerService
import com.licorera.pagosmonitor.service.TtsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PaymentFilter(val label: String) {
    ALL("Todos"),
    PENDING("Pendientes"),
    DISPATCHED("Despachados")
}

data class PaymentUiItem(
    val entity: PaymentEntity,
    val isRecentDuplicateAmount: Boolean
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val dao = db.paymentDao()
    private val shiftEventDao = db.shiftEventDao()
    private val prefs = PreferencesManager(application)
    private val ttsHelper = TtsHelper(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _selectedFilter = MutableStateFlow(PaymentFilter.ALL)
    val selectedFilter: StateFlow<PaymentFilter> = _selectedFilter

    private val _chartRange = MutableStateFlow(ChartRange.DAYS_7)
    val chartRange: StateFlow<ChartRange> = _chartRange

    private val _ttsEnabled = MutableStateFlow(prefs.isTtsEnabled)
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled

    private val _smsEnabled = MutableStateFlow(prefs.isSmsEnabled)
    val smsEnabled: StateFlow<Boolean> = _smsEnabled

    private val _shiftConfig = MutableStateFlow(
        ShiftConfig(startHour = prefs.shiftStartHour, endHour = prefs.shiftEndHour)
    )
    val shiftConfig: StateFlow<ShiftConfig> = _shiftConfig

    private val _gmailNotifEnabled = MutableStateFlow(prefs.isGmailNotificationEnabled)
    val gmailNotifEnabled: StateFlow<Boolean> = _gmailNotifEnabled

    val isListenerConnected: StateFlow<Boolean> = PaymentNotificationListenerService.isListenerConnected

    init {
        if (!PaymentNotificationListenerService.isListenerConnected.value) {
            PaymentNotificationListenerService.ensureServiceBound(application, forceToggleComponent = false)
        }
    }

    private val allPayments = dao.observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allShiftEvents = shiftEventDao.observeAllShiftEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawNotifications: StateFlow<List<RawNotificationEntity>> = dao.observeRecentRawNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPayments: StateFlow<List<PaymentUiItem>> = combine(
        allPayments,
        _searchQuery,
        _selectedFilter
    ) { payments, query, filter ->
        val duplicateIds = findRecentDuplicateAmountIds(payments)
        val rawQuery = query.trim()
        val numericQuery = rawQuery.replace(".", "").replace(",", "").replace("$", "").trim()

        payments.filter { p ->
            val matchesFilter = when (filter) {
                PaymentFilter.ALL -> true
                PaymentFilter.PENDING -> !p.isDispatched
                PaymentFilter.DISPATCHED -> p.isDispatched
            }
            val matchesQuery = if (rawQuery.isBlank()) {
                true
            } else {
                val channelDisplay = PaymentChannel.fromName(p.channel).displayName
                val matchesAmount = numericQuery.isNotBlank() &&
                    numericQuery.all { it.isDigit() } &&
                    p.amount.toString().contains(numericQuery)
                val matchesSender = p.sender.contains(rawQuery, ignoreCase = true)
                val matchesChannel = channelDisplay.contains(rawQuery, ignoreCase = true) ||
                    p.channel.contains(rawQuery, ignoreCase = true) ||
                    p.paymentMethodDetail.contains(rawQuery, ignoreCase = true)
                matchesAmount || matchesSender || matchesChannel
            }
            matchesFilter && matchesQuery
        }.map { p ->
            PaymentUiItem(
                entity = p,
                isRecentDuplicateAmount = p.id in duplicateIds
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financeStats: StateFlow<FinanceStats> = combine(
        allPayments,
        allShiftEvents,
        _shiftConfig,
        _chartRange
    ) { payments, events, config, range ->
        FinanceAnalytics.compute(
            payments = payments,
            shiftEvents = events,
            shiftConfig = config,
            chartRange = range
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FinanceStats())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: PaymentFilter) {
        _selectedFilter.value = filter
    }

    fun setChartRange(range: ChartRange) {
        _chartRange.value = range
    }

    fun toggleTts(enabled: Boolean) {
        prefs.isTtsEnabled = enabled
        _ttsEnabled.value = enabled
    }

    fun toggleSms(enabled: Boolean) {
        prefs.isSmsEnabled = enabled
        _smsEnabled.value = enabled
    }

    fun toggleGmailNotification(enabled: Boolean) {
        prefs.isGmailNotificationEnabled = enabled
        _gmailNotifEnabled.value = enabled
    }

    fun forceReconnectListener() {
        PaymentNotificationListenerService.ensureServiceBound(
            context = getApplication(),
            forceToggleComponent = true
        )
    }

    fun updateShiftHours(startHour: Int, endHour: Int) {
        val safeStart = startHour.coerceIn(0, 23)
        val safeEnd = endHour.coerceIn(0, 23)
        prefs.shiftStartHour = safeStart
        prefs.shiftEndHour = safeEnd
        _shiftConfig.value = ShiftConfig(startHour = safeStart, endHour = safeEnd)
    }

    fun saveShiftEvent(businessDateIso: String, eventName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleaned = eventName.trim()
            if (cleaned.isBlank()) {
                shiftEventDao.deleteShiftEvent(businessDateIso)
            } else {
                shiftEventDao.upsertShiftEvent(
                    ShiftEventEntity(
                        businessDate = businessDateIso,
                        eventName = cleaned,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun toggleDispatch(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val newState = !payment.isDispatched
            dao.updateDispatched(
                id = payment.id,
                dispatched = newState,
                dispatchedAt = if (newState) System.currentTimeMillis() else null
            )
        }
    }

    fun simulateTestPayment() {
        viewModelScope.launch(Dispatchers.IO) {
            val samples = listOf(
                Triple("com.nequi.MobileApp", "Nequi", "AURI CRUZATE te envió 45.000, lo mejor!"),
                Triple("com.todo1.mobile", "Bancolombia", "Recibiste una transferencia por $ 80.000 de Laura Gomez"),
                Triple(
                    "com.google.android.gm",
                    "Nequi",
                    "¡Recibiste plata por Bre-B!\nRecibiste 35.000 de Andres Ruiz el 15 de diciembre de 2026, desde el banco Nubank."
                )
            )
            val pick = samples.random()
            PaymentIngressProcessor.process(
                context = getApplication(),
                packageName = pick.first,
                title = pick.second,
                text = pick.third,
                isSms = false,
                ttsHelper = ttsHelper
            )
        }
    }

    fun clearRawLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearRawNotifications()
        }
    }

    private fun findRecentDuplicateAmountIds(payments: List<PaymentEntity>): Set<Long> {
        val twoMinutesMillis = 120_000L
        val flagged = mutableSetOf<Long>()
        val byAmount = payments.groupBy { it.amount }
        for ((_, list) in byAmount) {
            if (list.size < 2) continue
            for (i in 0 until list.size - 1) {
                val newer = list[i]
                val older = list[i + 1]
                if (newer.timestampMillis - older.timestampMillis <= twoMinutesMillis) {
                    flagged.add(newer.id)
                    flagged.add(older.id)
                }
            }
        }
        return flagged
    }

    override fun onCleared() {
        super.onCleared()
        ttsHelper.shutdown()
    }
}
