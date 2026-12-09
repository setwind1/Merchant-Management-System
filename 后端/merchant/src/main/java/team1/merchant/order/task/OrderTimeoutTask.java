package team1.merchant.order.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.order.service.OrderService;
import team1.merchant.order.service.ShortageService;

/**
 * 订单超时补偿扫描（9.3、9.4）。
 *
 * <p>MQ 是准点通道，本任务是兜底：消息丢了、消费者异常了，扫描仍能把漏掉的单兜住；
 * 两条路径调用同一个条件更新，重复触发不会产生副作用。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    private final OrderService orderService;
    private final ShortageService shortageService;

    /**
     * 待确认超时与缺料超时：每分钟。
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void scanAcceptAndShortageTimeout() {
        int cancelled = orderService.cancelOverdueAcceptOrders();
        int shortageCancelled = shortageService.cancelOverdueShortages();
        if (cancelled > 0 || shortageCancelled > 0) {
            log.info("超时扫描：待确认取消 {} 单，缺料取消 {} 单", cancelled, shortageCancelled);
        }
    }

    /**
     * 待取餐超时：每 10 分钟（超过 2 小时未取自动完成，BR-15）。
     */
    @Scheduled(fixedDelay = 600_000, initialDelay = 600_000)
    public void scanPickupTimeout() {
        int completed = orderService.completeOverduePickupOrders();
        if (completed > 0) {
            log.info("超时扫描：待取餐自动完成 {} 单", completed);
        }
    }
}
