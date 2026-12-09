package team1.merchant.order.service;

import team1.merchant.order.dto.ShortageCreateRequest;
import team1.merchant.order.dto.ShortageRespondRequest;

/**
 * 缺料流程（2.3.3、3.6.4、4.6.4、BR-09、BR-10）。
 *
 * <p>只有用户确认才能改单，商家不能单方面修改订单内容；用户确认与 5 分钟超时任务
 * 会并发争同一行，因此缺料表一律带 {@code version} 条件更新。</p>
 */
public interface ShortageService {

    /**
     * 商家发起缺料：订单 MAKING → SHORTAGE_WAIT，写入缺料明细并投递 5 分钟超时消息。
     */
    void create(Long merchantId, Long operatorAccountId, Long orderId, ShortageCreateRequest request);

    /**
     * 用户响应：同意替换/减项、整单取消、更换其他商品（3.6.4）。
     */
    void respond(Long accountId, Long orderId, Long shortageId, ShortageRespondRequest request);

    /**
     * 缺料超时：整单取消（BR-09）。由 MQ 消费者或定时扫描调用，幂等。
     */
    void cancelByTimeout(Long shortageId);

    /**
     * 扫描并取消超时的缺料申请，返回处理条数（定时扫描兜底，9.4）。
     */
    int cancelOverdueShortages();
}
