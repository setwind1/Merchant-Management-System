package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.Result;
import team1.merchant.stats.service.StatsService;

import java.time.LocalDate;

/**
 * 管理端统计入口：手动重跑营业日汇总（6.8 的补偿入口）。
 */
@Tag(name = "管理端 · 统计")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;

    @Operation(summary = "重跑营业日汇总", description = "按 stat_date 覆盖写，可重复执行")
    @PostMapping("/aggregate")
    public Result<Integer> aggregate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(statsService.aggregate(date));
    }
}
