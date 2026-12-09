package team1.merchant.stats.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 营业统计视图（4.9、表 16）。
 *
 * <p>今日数据实时聚合订单，历史数据读日汇总表。</p>
 */
public record StatsSummaryView(
        LocalDate start,
        LocalDate end,
        int orderCount,
        int cancelCount,
        BigDecimal amount,
        BigDecimal avgOrderAmount,
        int shortageCount,
        int avgMakeSeconds,
        int avgWaitSeconds,
        List<DailyItem> daily
) {

    /**
     * 按日明细。
     */
    public record DailyItem(
            LocalDate statDate,
            int orderCount,
            int cancelCount,
            BigDecimal amount,
            BigDecimal avgOrderAmount,
            int shortageCount,
            int avgMakeSeconds,
            int avgWaitSeconds
    ) {
    }
}
