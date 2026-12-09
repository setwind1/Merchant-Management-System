package team1.merchant.stats.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.order.dto.OrderDailySummary;
import team1.merchant.order.service.OrderService;
import team1.merchant.stats.dto.StatsSummaryView;
import team1.merchant.stats.entity.MerchantDailyStats;
import team1.merchant.stats.mapper.MerchantDailyStatsMapper;
import team1.merchant.stats.service.StatsService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 营业统计实现。
 *
 * <p>口径：只统计已完成订单（含线上单与到店单），排除取消、拒单与超时未取（BR-22）；
 * 按订单完成时间归档（BR-23）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final int MAX_RANGE_DAYS = 31;

    private final MerchantDailyStatsMapper merchantDailyStatsMapper;
    private final OrderService orderService;

    @Override
    public StatsSummaryView today(Long merchantId) {
        LocalDate today = LocalDate.now();
        OrderDailySummary summary = orderService.summarize(merchantId, today);
        StatsSummaryView.DailyItem item = toItem(today, summary);
        return build(today, today, List.of(item));
    }

    @Override
    public StatsSummaryView range(Long merchantId, LocalDate start, LocalDate end) {
        LocalDate from = start == null ? LocalDate.now().minusDays(6) : start;
        LocalDate to = end == null ? LocalDate.now() : end;
        if (to.isBefore(from)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "结束日期不能早于开始日期");
        }
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "统计区间最长 31 天");
        }
        List<MerchantDailyStats> rows = merchantDailyStatsMapper.selectList(
                new LambdaQueryWrapper<MerchantDailyStats>()
                        .eq(MerchantDailyStats::getMerchantId, merchantId)
                        .ge(MerchantDailyStats::getStatDate, from)
                        .le(MerchantDailyStats::getStatDate, to)
                        .orderByAsc(MerchantDailyStats::getStatDate));
        List<StatsSummaryView.DailyItem> items = rows.stream().map(this::toItem).toList();
        return build(from, to, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int aggregate(LocalDate statDate) {
        if (statDate == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "统计日期不能为空");
        }
        List<Long> merchantIds = orderService.merchantsWithOrders(statDate);
        int handled = 0;
        for (Long merchantId : merchantIds) {
            OrderDailySummary summary = orderService.summarize(merchantId, statDate);
            upsert(merchantId, statDate, summary);
            handled++;
        }
        log.info("营业日汇总完成 statDate={} 商家数={}", statDate, handled);
        return handled;
    }

    // ===================== 内部方法 =====================

    private void upsert(Long merchantId, LocalDate statDate, OrderDailySummary summary) {
        MerchantDailyStats existing = merchantDailyStatsMapper.selectOne(
                new LambdaQueryWrapper<MerchantDailyStats>()
                        .eq(MerchantDailyStats::getMerchantId, merchantId)
                        .eq(MerchantDailyStats::getStatDate, statDate)
                        .last("limit 1"));
        if (existing != null) {
            apply(existing, summary);
            merchantDailyStatsMapper.updateById(existing);
            return;
        }
        MerchantDailyStats created = new MerchantDailyStats();
        created.setMerchantId(merchantId);
        created.setStatDate(statDate);
        apply(created, summary);
        try {
            merchantDailyStatsMapper.insert(created);
        } catch (DuplicateKeyException e) {
            // 并发重跑时由 uk_stats_merchant_date 兜底，改为覆盖写
            MerchantDailyStats concurrent = merchantDailyStatsMapper.selectOne(
                    new LambdaQueryWrapper<MerchantDailyStats>()
                            .eq(MerchantDailyStats::getMerchantId, merchantId)
                            .eq(MerchantDailyStats::getStatDate, statDate)
                            .last("limit 1"));
            if (concurrent != null) {
                apply(concurrent, summary);
                merchantDailyStatsMapper.updateById(concurrent);
            }
        }
    }

    private void apply(MerchantDailyStats entity, OrderDailySummary summary) {
        entity.setOrderCount(summary.orderCount());
        entity.setCancelCount(summary.cancelCount());
        entity.setAmount(summary.amount());
        entity.setAvgOrderAmount(avgOrderAmount(summary.amount(), summary.orderCount()));
        entity.setShortageCount(summary.shortageCount());
        entity.setAvgMakeSeconds(summary.avgMakeSeconds());
        entity.setAvgWaitSeconds(summary.avgWaitSeconds());
    }

    private StatsSummaryView.DailyItem toItem(LocalDate statDate, OrderDailySummary summary) {
        return new StatsSummaryView.DailyItem(
                statDate,
                summary.orderCount(),
                summary.cancelCount(),
                summary.amount(),
                avgOrderAmount(summary.amount(), summary.orderCount()),
                summary.shortageCount(),
                summary.avgMakeSeconds(),
                summary.avgWaitSeconds());
    }

    private StatsSummaryView.DailyItem toItem(MerchantDailyStats entity) {
        return new StatsSummaryView.DailyItem(
                entity.getStatDate(),
                entity.getOrderCount(),
                entity.getCancelCount(),
                entity.getAmount(),
                entity.getAvgOrderAmount(),
                entity.getShortageCount(),
                entity.getAvgMakeSeconds(),
                entity.getAvgWaitSeconds());
    }

    private StatsSummaryView build(LocalDate start, LocalDate end, List<StatsSummaryView.DailyItem> items) {
        int orderCount = 0;
        int cancelCount = 0;
        int shortageCount = 0;
        int makeSum = 0;
        int waitSum = 0;
        int days = 0;
        BigDecimal amount = ZERO;
        for (StatsSummaryView.DailyItem item : items) {
            orderCount += item.orderCount();
            cancelCount += item.cancelCount();
            shortageCount += item.shortageCount();
            amount = amount.add(item.amount());
            if (item.orderCount() > 0) {
                makeSum += item.avgMakeSeconds();
                waitSum += item.avgWaitSeconds();
                days++;
            }
        }
        return new StatsSummaryView(
                start, end, orderCount, cancelCount, amount,
                avgOrderAmount(amount, orderCount), shortageCount,
                days == 0 ? 0 : makeSum / days,
                days == 0 ? 0 : waitSum / days,
                new ArrayList<>(items));
    }

    private BigDecimal avgOrderAmount(BigDecimal amount, int orderCount) {
        if (orderCount <= 0 || amount == null) {
            return ZERO;
        }
        return amount.divide(BigDecimal.valueOf(orderCount), 2, RoundingMode.HALF_UP);
    }
}
