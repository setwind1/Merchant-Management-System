package team1.merchant.stats.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.stats.service.StatsService;

import java.time.LocalDate;

/**
 * 营业日汇总任务（9.3）。
 *
 * <p>定在 <b>03:00</b> 而不是 00:10：{@code stat_date} 是营业日，夜宵摊 22:00—次日 02:00
 * 在 00:10 还没结束，00:10–02:00 完成的订单会漏进汇总（6.8）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DailyStatsTask {

    private final StatsService statsService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void aggregateYesterday() {
        try {
            statsService.aggregate(LocalDate.now().minusDays(1));
        } catch (Exception e) {
            log.error("营业日汇总任务失败", e);
        }
    }
}
