package team1.merchant.inspection.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.inspection.service.InspectionService;

/**
 * 巡检提醒任务（9.3：每日 08:00，巡检前 1 天通知商家）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InspectionReminderTask {

    private final InspectionService inspectionService;

    @Scheduled(cron = "0 0 8 * * ?")
    public void remindTomorrow() {
        try {
            int reminded = inspectionService.remindTomorrow();
            if (reminded > 0) {
                log.info("巡检前 1 天提醒 {} 条", reminded);
            }
        } catch (Exception e) {
            log.error("巡检提醒任务异常", e);
        }
    }
}
