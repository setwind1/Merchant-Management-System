package team1.merchant.stats.service;

import team1.merchant.stats.dto.StatsSummaryView;

import java.time.LocalDate;

/**
 * 营业统计服务（4.9、BR-22/23、D-12）。
 */
public interface StatsService {

    /**
     * 今日实时统计（聚合订单表）。
     */
    StatsSummaryView today(Long merchantId);

    /**
     * 历史区间统计（读日汇总表），最多 31 天。
     */
    StatsSummaryView range(Long merchantId, LocalDate start, LocalDate end);

    /**
     * 汇总指定营业日，可重复执行（任务失败或口径调整后手动重跑），返回处理的商家数。
     */
    int aggregate(LocalDate statDate);
}
