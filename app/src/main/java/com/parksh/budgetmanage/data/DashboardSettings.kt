package com.parksh.budgetmanage.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

enum class DashboardPeriod(val label: String) {
    THIS_MONTH("이번 달"),
    LAST_MONTH("지난 달"),
    LAST_30_DAYS("최근 30일"),
    LAST_3_MONTHS("최근 3개월"),
    THIS_YEAR("올해");

    /** [시작, 끝) 날짜 */
    fun range(today: LocalDate): Pair<LocalDate, LocalDate> {
        val monthStart = today.withDayOfMonth(1)
        return when (this) {
            THIS_MONTH -> monthStart to monthStart.plusMonths(1)
            LAST_MONTH -> monthStart.minusMonths(1) to monthStart
            LAST_30_DAYS -> today.minusDays(29) to today.plusDays(1)
            LAST_3_MONTHS -> monthStart.minusMonths(2) to monthStart.plusMonths(1)
            THIS_YEAR -> today.withDayOfYear(1) to today.withDayOfYear(1).plusYears(1)
        }
    }

    /** 비교할 이전 기간. 진행 중인 기간은 이전 기간의 같은 시점까지만 비교한다. */
    fun previousRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val (start, end) = range(today)
        return when (this) {
            THIS_MONTH -> start.minusMonths(1).let { it to it.plusDays(today.dayOfMonth.toLong()) }
            LAST_MONTH -> start.minusMonths(1) to start
            LAST_30_DAYS -> start.minusDays(30) to start
            LAST_3_MONTHS -> start.minusMonths(3) to start
            THIS_YEAR -> start.minusYears(1).let { it to it.plusDays(today.dayOfYear.toLong()) }
        }.let { (s, e) -> s to minOf(e, end) }
    }
}

enum class DashboardWidget(val title: String, val description: String, val defaultVisible: Boolean) {
    SUMMARY("기간 합계", "선택한 기간의 총 지출과 이전 기간 대비 증감", true),
    BUDGET("월 예산", "이번 달 예산 사용률과 남은 하루 예산", true),
    CATEGORY("카테고리 비율", "카테고리별 지출 도넛 차트", true),
    TREND("월별 추이", "최근 6개월 지출 막대 그래프", true),
    DAILY("일별 지출", "기간 안의 날짜별 지출", false),
    TOP_MERCHANTS("많이 쓴 곳", "지출이 큰 가맹점 Top 5", true),
    PAYMENT_METHOD("결제수단별", "체크·신용 합계와 카드·페이별 지출", true),
    WEEKDAY("요일별", "요일별 지출 합계", false),
    WITHDRAWAL("출금 요약", "보험·적금·충전 등 결제가 아닌 출금", true),
    OVERSEAS("해외 결제", "외화 결제 통화별 합계", false),
    SUBSCRIPTIONS("정기결제·구독", "매달 비슷한 금액이 나가는 결제·출금", true),
}

data class WidgetSetting(val widget: DashboardWidget, val visible: Boolean)

data class DashboardSettings(
    val period: DashboardPeriod = DashboardPeriod.THIS_MONTH,
    val widgets: List<WidgetSetting> = DashboardWidget.entries.map { WidgetSetting(it, it.defaultVisible) },
    /** 월 예산 (원). 0 이면 설정 안 함 */
    val monthlyBudget: Long = 0,
    /** 보험·적금 같은 출금도 지출 합계에 넣을지 */
    val includeWithdrawals: Boolean = false,
)

/** 대시보드 설정을 폰 안(SharedPreferences)에만 저장한다. */
class DashboardSettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("dashboard_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<DashboardSettings> = _state.asStateFlow()

    fun update(transform: (DashboardSettings) -> DashboardSettings) {
        val next = transform(_state.value)
        save(next)
        _state.value = next
    }

    fun reset() = update { DashboardSettings() }

    private fun load(): DashboardSettings {
        val defaults = DashboardSettings()
        val period = prefs.getString(KEY_PERIOD, null)
            ?.let { name -> DashboardPeriod.entries.firstOrNull { it.name == name } }
            ?: defaults.period
        val saved = prefs.getString(KEY_WIDGETS, null)
            ?.split(',')
            ?.mapNotNull { entry ->
                val (name, flag) = entry.split(':').let { it.getOrNull(0) to it.getOrNull(1) }
                DashboardWidget.entries.firstOrNull { it.name == name }?.let { WidgetSetting(it, flag == "1") }
            }
            ?.distinctBy { it.widget }
            .orEmpty()
        // 앱 업데이트로 새 위젯이 생기면 맨 뒤에 기본값으로 붙인다.
        val widgets = saved + DashboardWidget.entries
            .filter { w -> saved.none { it.widget == w } }
            .map { WidgetSetting(it, it.defaultVisible) }
        return DashboardSettings(
            period = period,
            widgets = widgets,
            monthlyBudget = prefs.getLong(KEY_BUDGET, 0),
            includeWithdrawals = prefs.getBoolean(KEY_INCLUDE_WITHDRAWALS, false),
        )
    }

    private fun save(s: DashboardSettings) {
        prefs.edit()
            .putString(KEY_PERIOD, s.period.name)
            .putString(KEY_WIDGETS, s.widgets.joinToString(",") { "${it.widget.name}:${if (it.visible) 1 else 0}" })
            .putLong(KEY_BUDGET, s.monthlyBudget)
            .putBoolean(KEY_INCLUDE_WITHDRAWALS, s.includeWithdrawals)
            .apply()
    }

    companion object {
        private const val KEY_PERIOD = "period"
        private const val KEY_WIDGETS = "widgets"
        private const val KEY_BUDGET = "monthly_budget"
        private const val KEY_INCLUDE_WITHDRAWALS = "include_withdrawals"
    }
}
