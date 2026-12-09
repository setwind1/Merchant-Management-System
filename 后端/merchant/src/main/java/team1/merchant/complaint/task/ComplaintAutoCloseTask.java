package team1.merchant.complaint.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.complaint.service.ComplaintService;

/**
 * 投诉自动关闭：待用户确认超过 7 天，系统关闭（5.6.5）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ComplaintAutoCloseTask {

    private final ComplaintService complaintService;

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 600_000)
    public void autoClose() {
        try {
            int closed = complaintService.autoCloseExpired();
            if (closed > 0) {
                log.info("投诉自动关闭 {} 条", closed);
            }
        } catch (Exception e) {
            log.error("投诉自动关闭任务异常", e);
        }
    }
}
