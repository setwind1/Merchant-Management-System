package team1.merchant.content.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.content.service.AnnouncementService;
import team1.merchant.content.service.TaskService;

/**
 * 内容相关定时任务（9.3）：公告定时发布（每分钟）、任务逾期标记（每小时）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentTask {

    private final AnnouncementService announcementService;
    private final TaskService taskService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void publishScheduledAnnouncements() {
        try {
            int published = announcementService.publishScheduled();
            if (published > 0) {
                log.info("定时发布公告 {} 条", published);
            }
        } catch (Exception e) {
            log.error("定时发布公告任务异常", e);
        }
    }

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 120_000)
    public void markTaskOverdue() {
        try {
            int marked = taskService.markOverdue();
            if (marked > 0) {
                log.info("任务逾期标记 {} 条", marked);
            }
        } catch (Exception e) {
            log.error("任务逾期标记任务异常", e);
        }
    }
}
