package team1.merchant.order.service;

import team1.merchant.order.dto.QueueView;

/**
 * 队列与预计等待（3.5、BR-11、BR-13）。
 *
 * <p>不维护独立计数器：队列由 {@code status = MAKING} 的订单实时聚合，
 * 对外展示的单数只算线上单，计算等待时长时把到店单一起算进工作量。</p>
 */
public interface QueueService {

    /**
     * 商家当前队列快照，先读 Redis（30 秒），未命中再聚合。
     */
    QueueView current(Long merchantId);

    /**
     * 删除队列缓存：接单、制作完成、取消、改单后调用（10.2）。
     */
    void evict(Long merchantId);
}
