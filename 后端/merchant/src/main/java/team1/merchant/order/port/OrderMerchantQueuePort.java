package team1.merchant.order.port;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team1.merchant.common.port.MerchantQueuePort;
import team1.merchant.order.dto.QueueView;
import team1.merchant.order.service.QueueService;

/**
 * 队列端口的 order 实现：复用 {@link QueueService} 的 30 秒缓存，避免商家列表逐条聚合。
 */
@Component
@RequiredArgsConstructor
public class OrderMerchantQueuePort implements MerchantQueuePort {

    private final QueueService queueService;

    @Override
    public QueueSnapshot snapshot(Long merchantId) {
        QueueView view = queueService.current(merchantId);
        return new QueueSnapshot(view.onlineCount(), view.waitMinutes(), view.estimatedPickupTime());
    }
}
