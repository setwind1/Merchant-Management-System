package team1.merchant.notify.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.common.security.Role;
import team1.merchant.infra.mq.message.SubscribeSendMessage;
import team1.merchant.notify.dto.MessageView;

/**
 * 通知服务（6.1、6.12）。
 *
 * <p>三条通道各走一条路径，互不交叉：站内消息在业务事务内写库（必达）；
 * 订阅消息走 MQ + 发送记录（可重试）；WebSocket 由第 4 步的推送模块负责。</p>
 */
public interface NotifyService {

    /**
     * 写站内消息：由业务模块在**事务内**调用，事务回滚时消息一起回滚（D-14）。
     */
    void writeInApp(Long accountId, Role role, String msgType, String title, String content,
                    String bizType, Long bizId);

    PageResult<MessageView> list(Long accountId, Role role, String msgType, int page, int size);

    long unreadCount(Long accountId, Role role);

    void markRead(Long accountId, Long messageId);

    void markAllRead(Long accountId, Role role);

    /**
     * 前端授权成功后上报：本地额度 +1（微信无法查询剩余次数，D-07）。
     */
    void grantQuota(Long accountId, String templateType);

    /**
     * 消费订阅消息发送任务：先原子扣额度，再发送并记录结果。
     */
    void handleSubscribeSend(SubscribeSendMessage message);

    /**
     * 重试失败或待发送的订阅消息，返回本次处理条数。
     */
    int retryFailed();
}
