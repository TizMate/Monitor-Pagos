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

data class NotificationSettingsState(
    val ttsEnabled: Boolean = true,
    val ttsRepeatCount: Int = 1,
    val ttsAnnounceSender: Boolean = false,
    val ttsMinAmount: Long = 0L,
    val dndEnabled: Boolean = false,
    val dndStartHour: Int = PreferencesManager.DEFAULT_DND_START_HOUR,
    val dndEndHour: Int = PreferencesManager.DEFAULT_DND_END_HOUR,
    val duplicateAlertMinutes: Int = PreferencesManager.DEFAULT_DUPLICATE_ALERT_MINUTES,
    val smsEnabled: Boolean = true,
    val gmailNotifEnabled: Boolean = true
)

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

    private val _shiftConfig = MutableStateFlow(
        ShiftConfig(startHour = prefs.shiftStartHour, endHour = prefs.shiftEndHour)
    )
    val shiftConfig: StateFlow<ShiftConfig> = _shiftConfig

    private val _notifSettings = MutableStateFlow(loadNotificationSettings())
    val notifSettings: StateFlow<NotificationSettingsState> = _notifSettings

    val isListenerConnected: StateFlow<Boolean> = PaymentNotificationListenerService.isListenerConnected

    init {
        if (!PaymentNotificationListenerService.isListenerConnected.value) {
            PaymentNotificationListenerService.ensureServiceBound(application, forceToggleComponent = false)
        }
    }

    private fun loadNotificationSettings(): NotificationSettingsState {
        return NotificationSettingsState(
            ttsEnabled = prefs.isTtsEnabled,
            ttsRepeatCount = prefs.ttsRepeatCount,
            ttsAnnounceSender = prefs.ttsAnnounceSender,
            ttsMinAmount = prefs.ttsMinAmount,
            dndEnabled = prefs.isDndEnabled,
            dndStartHour = prefs.dndStartHour,
            dndEndHour = prefs.dndEndHour,
            duplicateAlertMinutes = prefs.duplicateAlertMinutes,
            smsEnabled = prefs.isSmsEnabled,
            gmailNotifEnabled = prefs.isGmailNotificationEnabled
        )
    }

    // Solo pagos activos (isDeleted = 0): alimenta tanto Monitor como Finanzas
    private val activePayments = dao.observeActivePayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Papelera (isDeleted = 1)
    val deletedPayments: StateFlow<List<PaymentEntity>> = dao.observeDeletedPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allShiftEvents = shiftEventDao.observeAllShiftEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawNotifications: StateFlow<List<RawNotificationEntity>> = dao.observeRecentRawNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPayments: StateFlow<List<PaymentUiItem>> = combine(
        activePayments,
        _searchQuery,
        _selectedFilter,
        _notifSettings
    ) { payments, query, filter, settings ->
        val duplicateIds = findRecentDuplicateAmountIds(payments, settings.duplicateAlertMinutes)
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
        activePayments,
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
        _notifSettings.value = loadNotificationSettings()
    }

    fun setTtsRepeatCount(count: Int) {
        prefs.ttsRepeatCount = count.coerceIn(1, 3)
        _notifSettings.value = loadNotificationSettings()
    }

    fun toggleTtsAnnounceSender(enabled: Boolean) {
        prefs.ttsAnnounceSender = enabled
        _notifSettings.value = loadNotificationSettings()
    }

    fun setTtsMinAmount(minAmount: Long) {
        prefs.ttsMinAmount = minAmount.coerceAtLeast(0L)
        _notifSettings.value = loadNotificationSettings()
    }

    fun toggleDnd(enabled: Boolean) {
        prefs.isDndEnabled = enabled
        _notifSettings.value = loadNotificationSettings()
    }

    fun updateDndHours(startHour: Int, endHour: Int) {
        prefs.dndStartHour = startHour.coerceIn(0, 23)
        prefs.dndEndHour = endHour.coerceIn(0, 23)
        _notifSettings.value = loadNotificationSettings()
    }

    fun setDuplicateAlertMinutes(minutes: Int) {
        prefs.duplicateAlertMinutes = minutes.coerceIn(1, 15)
        _notifSettings.value = loadNotificationSettings()
    }

    fun toggleSms(enabled: Boolean) {
        prefs.isSmsEnabled = enabled
        _notifSettings.value = loadNotificationSettings()
    }

    fun toggleGmailNotification(enabled: Boolean) {
        prefs.isGmailNotificationEnabled = enabled
        _notifSettings.value = loadNotificationSettings()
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

    fun editPayment(
        id: Long,
        amount: Long,
        sender: String,
        channel: PaymentChannel,
        detail: String
    ) {
        if (amount <= 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.updatePaymentDetails(
                id = id,
                amount = amount,
                sender = sender.trim().ifBlank { "Sin nombre" },
                channel = channel.name,
                detail = detail.trim()
            )
        }
    }

    fun moveToTrash(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.softDeletePayment(
                id = payment.id,
                deletedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun restoreFromTrash(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.restorePayment(payment.id)
        }
    }

    fun deletePermanently(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.hardDeletePayment(payment.id)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.emptyTrash()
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
                    "¡Recibiste plata por Bre-B!\nRecibiste 35.000 de Andres Ruiz el 22 de diciembre de 2026, desde el banco Nubank."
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

    private fun findRecentDuplicateAmountIds(
        payments: List<PaymentEntity>,
        windowMinutes: Int
    ): Set<Long> {
        val windowMillis = windowMinutes.coerceAtLeast(1) * 60_000L
        val flagged = mutableSetOf<Long>()
        val byAmount = payments.groupBy { it.amount }
        for ((_, list) in byAmount) {
            if (list.size < 2) continue
            for (i in 0 until list.size - 1) {
                val newer = list[i]
                val older = list[i + 1]
                if (newer.timestampMillis - older.timestampMillis <= windowMillis) {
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
