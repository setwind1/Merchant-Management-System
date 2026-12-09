package team1.merchant.infra.mq.message;

/**
 * 待确认订单超时消息（{@code ORDER_TIMEOUT_UNACCEPTED}）。
 *
 * <p>下单成功后投递到 {@code order.delay.10m}，到期转入 {@code order.timeout.queue}，
 * 由 {@code OrderTimeoutConsumer} 执行“条件更新取消订单”（BR-08）。</p>
 *
 * @param type    消息类型，固定 {@code ORDER_TIMEOUT_UNACCEPTED}
 * @param orderId 订单 ID
 */
public record OrderTimeoutMessage(String type, Long orderId) {
}
