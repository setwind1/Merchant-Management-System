package team1.merchant.infra.mq.message;

/**
 * 订阅消息发送任务（{@code SUBSCRIBE_SEND}）。
 *
 * <p>事务提交后投递到 {@code notify.exchange}，由 {@code NotifyConsumer} 调微信接口；
 * 发送前先原子扣减额度，失败重试最多 3 次（9.2、8.6）。</p>
 *
 * @param type         消息类型，固定 {@code SUBSCRIBE_SEND}
 * @param templateType 模板类型，与 notify_subscribe_quota.template_type 一致
 * @param bizType      业务类型（ORDER / SHORTAGE / AUDIT / COMPLAINT）
 * @param bizId        业务 ID，用于消费幂等
 * @param accountId    接收账号
 * @param pagePath     点击消息跳转的小程序页面路径
 */
public record SubscribeSendMessage(String type, String templateType, String bizType,
                                   Long bizId, Long accountId, String pagePath) {
}
