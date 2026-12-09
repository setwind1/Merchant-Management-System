package team1.merchant.stats.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.stats.dto.StatsSummaryView;
import team1.merchant.stats.service.StatsService;

import java.time.LocalDate;

/**
 * 商家端营业统计接口（4.9）。
 */
@Tag(name = "商家 · 营业统计")
@RestController
@RequestMapping("/api/app/merchant/stats")
@RequiredArgsConstructor
public class MerchantStatsController {

    private final StatsService statsService;

    @Operation(summary = "今日统计", description = "实时聚合订单，只算已完成且非超时未取")
    @GetMapping("/today")
    public Result<StatsSummaryView> today() {
        return Result.ok(statsService.today(CurrentUser.merchantId()));
    }

    @Operation(summary = "按日统计", description = "默认近 7 天；历史数据读日汇总表")
    @GetMapping
    public Result<StatsSummaryView> range(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(statsService.range(CurrentUser.merchantId(), start, end));
    }
}
