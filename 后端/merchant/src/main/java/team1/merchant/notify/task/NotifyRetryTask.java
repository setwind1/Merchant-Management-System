package team1.merchant.notify.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.notify.service.NotifyService;

/**
 * 订阅消息重试任务（9.3：每 5 分钟，最多 3 次）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyRetryTask {

    private final NotifyService notifyService;

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void retry() {
        try {
            int handled = notifyService.retryFailed();
            if (handled > 0) {
                log.info("订阅消息重试处理 {} 条", handled);
            }
        } catch (Exception e) {
            log.error("订阅消息重试任务异常", e);
        }
    }
}
