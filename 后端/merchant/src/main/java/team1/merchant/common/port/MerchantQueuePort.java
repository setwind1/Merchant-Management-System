package team1.merchant.common.port;

import java.time.LocalDateTime;

/**
 * 队列摘要端口：把订单模块的队列计算结果暴露给商家浏览（3.2.2、3.2.5）。
 *
 * <p>shop 模块不依赖 order（4.2），因此用端口反转依赖；order 模块提供实现，
 * 未就绪时由兜底实现返回 0。</p>
 */
public interface MerchantQueuePort {

    /**
     * @param merchantId 商家 ID
     * @return 队列快照（对外单数只算线上单）
     */
    QueueSnapshot snapshot(Long merchantId);

    /**
     * 队列快照。
     *
     * @param onlineCount         前方 N 单（仅线上单）
     * @param waitMinutes         预计等待分钟数
     * @param estimatedPickupTime 预计取餐时间
     */
    record QueueSnapshot(int onlineCount, int waitMinutes, LocalDateTime estimatedPickupTime) {
    }
}
