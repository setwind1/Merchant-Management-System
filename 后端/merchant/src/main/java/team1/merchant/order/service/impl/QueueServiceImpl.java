package team1.merchant.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import team1.merchant.common.properties.BizProperties;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;
import team1.merchant.order.dto.QueueView;
import team1.merchant.order.entity.OrderItem;
import team1.merchant.order.entity.Orders;
import team1.merchant.order.enums.OrderConstants;
import team1.merchant.order.enums.OrderStatus;
import team1.merchant.order.mapper.OrderItemMapper;
import team1.merchant.order.mapper.OrdersMapper;
import team1.merchant.order.service.QueueService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.service.ShopProfileService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 队列计算实现（3.5.2）。
 *
 * <pre>
 * T = Σ(商品制作时长 × 数量)           单笔订单的制作时长
 * W = ceil(ΣT / P)                    队列剩余工作量，P = 同时制作数
 * 预计等待 = W + B                     B = 缓冲时间
 * </pre>
 *
 * <p>排序键是 {@code accept_time}，缺料单恢复后仍按原接单时间排回原位——
 * 这就是“缺料期间保留队列位置”的实现方式（BR-11、6.4）。</p>
 */
@Service
@RequiredArgsConstructor
public class QueueServiceImpl implements QueueService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    private static final int DEFAULT_PARALLEL = 1;
    private static final int DEFAULT_BUFFER_MINUTES = 3;

    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final ShopProfileService shopProfileService;
    private final RedisService redisService;
    private final BizProperties bizProperties;

    @Override
    public QueueView current(Long merchantId) {
        String cacheKey = RedisKeys.merchantQueue(merchantId);
        QueueView cached = redisService.get(cacheKey, QueueView.class);
        if (cached != null) {
            return cached;
        }
        QueueView view = calculate(merchantId);
        redisService.set(cacheKey, view, CACHE_TTL);
        return view;
    }

    @Override
    public void evict(Long merchantId) {
        redisService.delete(RedisKeys.merchantQueue(merchantId));
    }

    /**
     * 实时聚合：先取制作中的订单，再批量取明细，避免 N+1。
     */
    public QueueView calculate(Long merchantId) {
        List<Orders> makingOrders = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getMerchantId, merchantId)
                .eq(Orders::getStatus, OrderStatus.MAKING.name())
                .orderByAsc(Orders::getAcceptTime)
                .orderByAsc(Orders::getId));
        int onlineCount = 0;
        int totalWorkMinutes = 0;
        if (!makingOrders.isEmpty()) {
            onlineCount = (int) makingOrders.stream()
                    .filter(order -> OrderConstants.TYPE_ONLINE.equals(order.getOrderType()))
                    .count();
            List<Long> orderIds = makingOrders.stream().map(Orders::getId).toList();
            List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                    .in(OrderItem::getOrderId, orderIds)
                    .eq(OrderItem::getStatus, OrderConstants.ITEM_NORMAL));
            for (OrderItem item : items) {
                int makeMinutes = item.getMakeMinutes() == null ? 5 : item.getMakeMinutes();
                int quantity = item.getQuantity() == null ? 1 : item.getQuantity();
                totalWorkMinutes += makeMinutes * quantity;
            }
        }

        MerchantProfile merchant = shopProfileService.requireByMerchantId(merchantId);
        int parallel = resolveParallel(merchant);
        int buffer = resolveBuffer(merchant);
        int workMinutes = (int) Math.ceil((double) totalWorkMinutes / parallel);
        int waitMinutes = workMinutes + buffer;
        LocalDateTime estimatedPickupTime = LocalDateTime.now().plusMinutes(waitMinutes);
        return new QueueView(onlineCount, totalWorkMinutes, waitMinutes, estimatedPickupTime, parallel);
    }

    private int resolveParallel(MerchantProfile merchant) {
        Integer parallel = merchant.getParallelCount();
        return parallel == null || parallel < 1 ? DEFAULT_PARALLEL : parallel;
    }

    private int resolveBuffer(MerchantProfile merchant) {
        Integer buffer = merchant.getBufferMinutes();
        if (buffer != null && buffer > 0) {
            return buffer;
        }
        // 商家未设置时回落到平台默认值（13.1）
        return bizProperties.getQueue().getBufferMinutes() > 0
                ? bizProperties.getQueue().getBufferMinutes() : DEFAULT_BUFFER_MINUTES;
    }
}
