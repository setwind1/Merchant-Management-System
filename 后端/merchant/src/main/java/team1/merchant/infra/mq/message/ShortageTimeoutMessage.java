package team1.merchant.infra.mq.message;

/**
 * 缺料确认超时消息（{@code SHORTAGE_TIMEOUT}）。
 *
 * <p>商家发起缺料后投递到 {@code order.delay.5m}，到期后整单取消（BR-09）。</p>
 *
 * @param type       消息类型，固定 {@code SHORTAGE_TIMEOUT}
 * @param shortageId 缺料申请 ID
 * @param orderId    订单 ID
 */
public record ShortageTimeoutMessage(String type, Long shortageId, Long orderId) {
}
