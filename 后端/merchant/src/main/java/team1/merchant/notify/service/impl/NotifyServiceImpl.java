package team1.merchant.notify.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.infra.mq.message.SubscribeSendMessage;
import team1.merchant.infra.wx.SubscribeMessageClient;
import team1.merchant.notify.dto.MessageView;
import team1.merchant.notify.entity.Message;
import team1.merchant.notify.entity.NotifySendLog;
import team1.merchant.notify.entity.NotifySubscribeQuota;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.mapper.MessageMapper;
import team1.merchant.notify.mapper.NotifySendLogMapper;
import team1.merchant.notify.mapper.NotifySubscribeQuotaMapper;
import team1.merchant.notify.service.NotifyService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 通知服务实现。
 *
 * <p>站内消息是必达通道：写库即成功，写失败由调用方事务回滚；订阅消息是增强通道：
 * 失败只记录、不抛给业务，最多重试 3 次（6.12、8.6）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyServiceImpl implements NotifyService {

    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_CONTENT_LENGTH = 1000;
    private static final int MAX_FAIL_REASON_LENGTH = 255;
    private static final int MAX_RETRY = 3;
    private static final Duration RETRY_INTERVAL = Duration.ofMinutes(5);
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final MessageMapper messageMapper;
    private final NotifySendLogMapper notifySendLogMapper;
    private final NotifySubscribeQuotaMapper notifySubscribeQuotaMapper;
    private final ObjectProvider<SubscribeMessageClient> subscribeMessageClientProvider;

    @Override
    public void writeInApp(Long accountId, Role role, String msgType, String title, String content,
                           String bizType, Long bizId) {
        if (accountId == null || role == null || !StringUtils.hasText(msgType)) {
            return;
        }
        Message message = new Message();
        message.setAccountId(accountId);
        message.setRole(role.name());
        message.setMsgType(msgType);
        message.setTitle(truncate(title, MAX_TITLE_LENGTH));
        message.setContent(truncate(content, MAX_CONTENT_LENGTH));
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setReadFlag(0);
        messageMapper.insert(message);
    }

    @Override
    public PageResult<MessageView> list(Long accountId, Role role, String msgType, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        LambdaQueryWrapper<Message> wrapper = new LambdaQueryWrapper<Message>()
                .eq(Message::getAccountId, accountId)
                .eq(Message::getRole, role.name())
                .eq(StringUtils.hasText(msgType), Message::getMsgType, msgType)
                .orderByDesc(Message::getCreateTime);
        Page<Message> result = messageMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<MessageView> views = result.getRecords().stream()
                .map(item -> new MessageView(
                        item.getId(), item.getMsgType(), item.getTitle(), item.getContent(),
                        item.getBizType(), item.getBizId(),
                        Integer.valueOf(1).equals(item.getReadFlag()),
                        item.getReadTime(), item.getCreateTime()))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public long unreadCount(Long accountId, Role role) {
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<Message>()
                .eq(Message::getAccountId, accountId)
                .eq(Message::getRole, role.name())
                .eq(Message::getReadFlag, 0));
        return count == null ? 0L : count;
    }

    @Override
    public void markRead(Long accountId, Long messageId) {
        int rows = messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getId, messageId)
                .eq(Message::getAccountId, accountId)
                .eq(Message::getReadFlag, 0)
                .set(Message::getReadFlag, 1)
                .set(Message::getReadTime, LocalDateTime.now()));
        if (rows == 0) {
            // 已经读过或不属于本人：不报错，前端可重复上报
            if (messageMapper.selectById(messageId) == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
            }
        }
    }

    @Override
    public void markAllRead(Long accountId, Role role) {
        messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getAccountId, accountId)
                .eq(Message::getRole, role.name())
                .eq(Message::getReadFlag, 0)
                .set(Message::getReadFlag, 1)
                .set(Message::getReadTime, LocalDateTime.now()));
    }

    @Override
    public void grantQuota(Long accountId, String templateType) {
        if (!StringUtils.hasText(templateType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板类型不能为空");
        }
        int rows = notifySubscribeQuotaMapper.update(null, new LambdaUpdateWrapper<NotifySubscribeQuota>()
                .eq(NotifySubscribeQuota::getAccountId, accountId)
                .eq(NotifySubscribeQuota::getTemplateType, templateType)
                .setSql("remain_count = remain_count + 1")
                .set(NotifySubscribeQuota::getLastGrantTime, LocalDateTime.now()));
        if (rows > 0) {
            return;
        }
        NotifySubscribeQuota quota = new NotifySubscribeQuota();
        quota.setAccountId(accountId);
        quota.setTemplateType(templateType);
        quota.setRemainCount(1);
        quota.setLastGrantTime(LocalDateTime.now());
        try {
            notifySubscribeQuotaMapper.insert(quota);
        } catch (DuplicateKeyException e) {
            // 并发授权时由唯一键兜底，回退成自增
            notifySubscribeQuotaMapper.update(null, new LambdaUpdateWrapper<NotifySubscribeQuota>()
                    .eq(NotifySubscribeQuota::getAccountId, accountId)
                    .eq(NotifySubscribeQuota::getTemplateType, templateType)
                    .setSql("remain_count = remain_count + 1")
                    .set(NotifySubscribeQuota::getLastGrantTime, LocalDateTime.now()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleSubscribeSend(SubscribeSendMessage message) {
        if (message == null || message.accountId() == null || !StringUtils.hasText(message.templateType())) {
            return;
        }
        // 发送前原子扣额度：影响行数为 0 表示没有授权次数，直接跳过（8.6）
        int rows = notifySubscribeQuotaMapper.update(null, new LambdaUpdateWrapper<NotifySubscribeQuota>()
                .eq(NotifySubscribeQuota::getAccountId, message.accountId())
                .eq(NotifySubscribeQuota::getTemplateType, message.templateType())
                .gt(NotifySubscribeQuota::getRemainCount, 0)
                .setSql("remain_count = remain_count - 1"));
        if (rows == 0) {
            log.info("无订阅消息额度，跳过发送 accountId={} template={}",
                    message.accountId(), message.templateType());
            return;
        }

        NotifySendLog entry = new NotifySendLog();
        entry.setAccountId(message.accountId());
        entry.setTemplateType(message.templateType());
        entry.setPagePath(message.pagePath());
        entry.setBizType(message.bizType());
        entry.setBizId(message.bizId());
        entry.setStatus(NotifyConstants.SEND_WAIT);
        entry.setRetryCount(0);
        notifySendLogMapper.insert(entry);

        attemptSend(entry, message);
    }

    @Override
    public int retryFailed() {
        List<NotifySendLog> candidates = notifySendLogMapper.selectList(
                new LambdaQueryWrapper<NotifySendLog>()
                        .in(NotifySendLog::getStatus, NotifyConstants.SEND_WAIT, NotifyConstants.SEND_FAILED)
                        .lt(NotifySendLog::getRetryCount, MAX_RETRY)
                        .and(wrapper -> wrapper.isNull(NotifySendLog::getNextRetryTime)
                                .or().le(NotifySendLog::getNextRetryTime, LocalDateTime.now()))
                        .orderByAsc(NotifySendLog::getCreateTime)
                        .last("limit 50"));
        int handled = 0;
        for (NotifySendLog entry : candidates) {
            attemptRetry(entry);
            handled++;
        }
        return handled;
    }

    // ===================== 内部方法 =====================

    private void attemptSend(NotifySendLog entry, SubscribeSendMessage message) {
        SubscribeMessageClient client = subscribeMessageClientProvider.getIfAvailable();
        if (client == null) {
            markFailed(entry, "订阅消息通道未启用");
            return;
        }
        try {
            boolean success = client.send(message.accountId(), message.templateType(),
                    message.pagePath(), Map.of());
            if (success) {
                markSent(entry);
            } else {
                markFailed(entry, "发送失败");
            }
        } catch (Exception e) {
            log.warn("订阅消息发送异常 accountId={} template={}", message.accountId(), message.templateType(), e);
            markFailed(entry, e.getMessage());
        }
    }

    private void attemptRetry(NotifySendLog entry) {
        SubscribeMessageClient client = subscribeMessageClientProvider.getIfAvailable();
        if (client == null) {
            markFailed(entry, "订阅消息通道未启用");
            return;
        }
        try {
            boolean success = client.send(entry.getAccountId(), entry.getTemplateType(),
                    entry.getPagePath(), Map.of());
            if (success) {
                markSent(entry);
            } else {
                markFailed(entry, "重试发送失败");
            }
        } catch (Exception e) {
            markFailed(entry, e.getMessage());
        }
    }

    private void markSent(NotifySendLog entry) {
        notifySendLogMapper.update(null, new LambdaUpdateWrapper<NotifySendLog>()
                .eq(NotifySendLog::getId, entry.getId())
                .set(NotifySendLog::getStatus, NotifyConstants.SEND_SENT)
                .set(NotifySendLog::getSendTime, LocalDateTime.now())
                .set(NotifySendLog::getNextRetryTime, null)
                .set(NotifySendLog::getFailReason, null));
    }

    private void markFailed(NotifySendLog entry, String reason) {
        int retryCount = (entry.getRetryCount() == null ? 0 : entry.getRetryCount()) + 1;
        boolean exhausted = retryCount >= MAX_RETRY;
        notifySendLogMapper.update(null, new LambdaUpdateWrapper<NotifySendLog>()
                .eq(NotifySendLog::getId, entry.getId())
                .set(NotifySendLog::getStatus, exhausted
                        ? NotifyConstants.SEND_FAILED : NotifyConstants.SEND_WAIT)
                .set(NotifySendLog::getRetryCount, retryCount)
                .set(NotifySendLog::getFailReason, truncate(reason, MAX_FAIL_REASON_LENGTH))
                .set(NotifySendLog::getNextRetryTime,
                        exhausted ? null : LocalDateTime.now().plus(RETRY_INTERVAL)));
        if (exhausted) {
            log.warn("订阅消息重试耗尽 logId={} reason={}", entry.getId(), reason);
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
