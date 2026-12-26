package team1.merchant.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import team1.merchant.account.entity.Account;
import team1.merchant.account.service.AccountService;
import team1.merchant.catalog.dto.OrderableProduct;
import team1.merchant.catalog.service.CatalogAdminService;
import team1.merchant.catalog.service.CatalogQueryService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.properties.BizProperties;
import team1.merchant.common.port.MerchantBizDatePort;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.IpUtils;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;
import team1.merchant.infra.mq.MqConstants;
import team1.merchant.infra.mq.MqProducer;
import team1.merchant.infra.mq.message.SubscribeSendMessage;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.order.dto.CreateOrderRequest;
import team1.merchant.order.dto.OrderCardView;
import team1.merchant.order.dto.OrderCreatedView;
import team1.merchant.order.dto.OrderDailySummary;
import team1.merchant.order.dto.OrderDetailView;
import team1.merchant.order.entity.OrderItem;
import team1.merchant.order.entity.OrderItemOption;
import team1.merchant.order.entity.OrderOperationLog;
import team1.merchant.order.entity.OrderShortage;
import team1.merchant.order.entity.OrderShortageItem;
import team1.merchant.order.entity.Orders;
import team1.merchant.order.enums.OrderConstants;
import team1.merchant.order.enums.OrderStatus;
import team1.merchant.order.mapper.OrderItemMapper;
import team1.merchant.order.mapper.OrderItemOptionMapper;
import team1.merchant.order.mapper.OrderOperationLogMapper;
import team1.merchant.order.mapper.OrderShortageItemMapper;
import team1.merchant.order.mapper.OrderShortageMapper;
import team1.merchant.order.mapper.OrdersMapper;
import team1.merchant.order.service.OrderService;
import team1.merchant.order.service.PickupNoService;
import team1.merchant.order.service.QueueService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.enums.MerchantStatus;
import team1.merchant.shop.qrcode.MerchantQrcodeService;
import team1.merchant.shop.service.ShopProfileService;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 订单服务实现。
 *
 * <p>下单顺序严格按 6.1：幂等占位 → 校验商家 → 校验商品与选项 → 校验在途订单 →
 * 发取餐号 → 写订单 → 写日志。任一步失败都释放幂等键，用户可以用同一 requestId 重试。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final int MAX_ACTIVE_ORDERS = 3;
    private static final Duration IDEM_TTL = Duration.ofMinutes(10);
    private static final String IDEM_LOCK_VALUE = "LOCK";
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final String GROUP_ACTIVE = "active";
    private static final String GROUP_HISTORY = "history";
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderItemOptionMapper orderItemOptionMapper;
    private final OrderOperationLogMapper orderOperationLogMapper;
    private final OrderShortageMapper orderShortageMapper;
    private final OrderShortageItemMapper orderShortageItemMapper;
    private final ShopProfileService shopProfileService;
    private final AccountService accountService;
    private final NotifyService notifyService;
    private final MerchantQrcodeService merchantQrcodeService;
    private final CatalogQueryService catalogQueryService;
    private final CatalogAdminService catalogAdminService;
    private final MerchantBizDatePort merchantBizDatePort;
    private final PickupNoService pickupNoService;
    private final QueueService queueService;
    private final RedisService redisService;
    private final MqProducer mqProducer;
    private final BizProperties bizProperties;

    // ===================== 下单 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreatedView create(Long accountId, CreateOrderRequest request) {
        String idemKey = RedisKeys.orderIdem(accountId, request.requestId());
        boolean acquired = redisService.setIfAbsent(idemKey, IDEM_LOCK_VALUE, IDEM_TTL);
        if (!acquired) {
            String existing = redisService.getString(idemKey);
            if (existing != null && !IDEM_LOCK_VALUE.equals(existing)) {
                Orders order = ordersMapper.selectById(Long.valueOf(existing));
                if (order != null) {
                    // 同一令牌重复提交：返回首次结果，不报错（8.6）
                    return buildCreated(order);
                }
            }
            throw new BizException(ErrorCode.DUPLICATE_SUBMIT, "订单提交中，请稍候");
        }
        try {
            OrderCreatedView view = doCreate(accountId, request);
            redisService.set(idemKey, String.valueOf(view.orderId()), IDEM_TTL);
            return view;
        } catch (RuntimeException e) {
            // 校验失败必须释放占位，否则用户改完菜单再提交会被判重复（6.1）
            redisService.delete(idemKey);
            throw e;
        }
    }

    private OrderCreatedView doCreate(Long accountId, CreateOrderRequest request) {
        MerchantProfile merchant = shopProfileService.requireByMerchantId(request.merchantId());
        checkMerchantCanAccept(merchant);

        // 扫码下单：校验签名/有效期/500 米范围，通过则标记为到店单（3.7、BR-26/27）
        String orderType = OrderConstants.TYPE_ONLINE;
        if (StringUtils.hasText(request.scene())) {
            Long qrMerchantId = merchantQrcodeService.verify(request.scene(), request.sign());
            if (!qrMerchantId.equals(merchant.getId())) {
                throw new BizException(ErrorCode.QRCODE_INVALID);
            }
            if (!merchantQrcodeService.isWithinRange(merchant.getId(), request.lng(), request.lat())) {
                throw new BizException(ErrorCode.SCAN_OUT_OF_RANGE);
            }
            orderType = OrderConstants.TYPE_INSTORE;
        }

        // BR-04：未绑定手机号不能下单（浏览不受限制）
        Account account = accountService.requireActive(accountId);
        if (!accountService.isPhoneBound(account)) {
            throw new BizException(ErrorCode.PHONE_NOT_BOUND);
        }

        List<Orders> active = activeOrders(accountId, merchant.getId());
        if (active.size() >= MAX_ACTIVE_ORDERS) {
            throw new BizException(ErrorCode.ORDER_LIMIT_EXCEEDED);
        }
        if (!active.isEmpty() && !Boolean.TRUE.equals(request.confirm())) {
            Orders latest = active.get(0);
            throw new BizException(ErrorCode.NEED_CONFIRM,
                    "您在该商家还有 " + active.size() + " 个未完成订单（最近一单 "
                            + latest.getPickupNo() + "），确定继续下单？");
        }

        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchant.getId());

        BigDecimal totalAmount = ZERO;
        int itemCount = 0;
        List<ResolvedItem> resolvedItems = new ArrayList<>();
        for (CreateOrderRequest.Item item : request.items()) {
            if (item.quantity() == null || item.quantity() < 1) {
                throw new BizException(ErrorCode.PARAM_INVALID, "商品数量至少为 1");
            }
            OrderableProduct product = catalogQueryService.resolveForOrder(
                    merchant.getId(), item.productId(), item.optionIds());
            BigDecimal itemAmount = product.unitAmount().multiply(BigDecimal.valueOf(item.quantity()));
            totalAmount = totalAmount.add(itemAmount);
            itemCount += item.quantity();
            resolvedItems.add(new ResolvedItem(item, product, itemAmount));
        }

        // 发号放在商品校验之后：校验失败不消耗取餐号，避免队列出现空号（6.1 的步骤顺序）
        String pickupNo = pickupNoService.nextPickupNo(merchant.getId(), bizDate);

        Orders order = new Orders();
        order.setOrderNo("O" + IdWorker.getIdStr());
        order.setMerchantId(merchant.getId());
        order.setAccountId(accountId);
        order.setBizDate(bizDate);
        order.setPickupNo(pickupNo);
        order.setOrderType(orderType);
        order.setStatus(OrderStatus.PENDING.name());
        order.setTotalAmount(totalAmount);
        order.setItemCount(itemCount);
        order.setRemark(request.remark());
        order.setRequestId(request.requestId());
        order.setCancelApplyStatus(OrderConstants.APPLY_NONE);
        order.setTimeoutUnaccepted(0);
        order.setTimeoutNotPicked(0);
        ordersMapper.insert(order);

        for (ResolvedItem resolved : resolvedItems) {
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setMerchantId(merchant.getId());
            orderItem.setProductId(resolved.product().productId());
            orderItem.setProductName(resolved.product().name());
            orderItem.setBasePrice(resolved.product().basePrice());
            orderItem.setOptionAmount(resolved.product().optionAmount());
            orderItem.setUnitAmount(resolved.product().unitAmount());
            orderItem.setQuantity(resolved.item().quantity());
            orderItem.setItemAmount(resolved.itemAmount());
            orderItem.setMakeMinutes(resolved.product().makeMinutes());
            orderItem.setRemark(resolved.item().remark());
            orderItem.setStatus(OrderConstants.ITEM_NORMAL);
            orderItemMapper.insert(orderItem);

            for (OrderableProduct.SelectedOption option : resolved.product().options()) {
                OrderItemOption itemOption = new OrderItemOption();
                itemOption.setOrderId(order.getId());
                itemOption.setOrderItemId(orderItem.getId());
                itemOption.setGroupId(option.groupId());
                itemOption.setGroupName(option.groupName());
                itemOption.setGroupType(option.groupType());
                itemOption.setOptionId(option.optionId());
                itemOption.setOptionName(option.optionName());
                itemOption.setAddPrice(option.addPrice());
                itemOption.setStatus(OrderConstants.OPTION_NORMAL);
                orderItemOptionMapper.insert(itemOption);
            }
        }

        writeLog(order, OrderConstants.ACTION_CREATE, null, OrderStatus.PENDING,
                OrderConstants.OPERATOR_USER, accountId, "用户下单");
        // 站内消息与订单同事务（必达通道，D-14）；订阅消息在提交后走 MQ
        notifyService.writeInApp(merchant.getAccountId(), Role.MERCHANT, NotifyConstants.MSG_ORDER_STATUS,
                "新订单", "您有新的订单，取餐号 " + pickupNo, NotifyConstants.BIZ_ORDER, order.getId());
        // 事务提交后再投递延迟消息；投递失败不回滚订单，由定时扫描兜底（6.1、9.4）
        afterCommit(() -> mqProducer.sendOrderAcceptTimeout(order.getId()));
        queueService.evict(merchant.getId());
        log.info("下单成功 orderId={} pickupNo={} amount={}", order.getId(), pickupNo, totalAmount);
        return buildCreated(order);
    }

    private void checkMerchantCanAccept(MerchantProfile merchant) {
        MerchantStatus status = MerchantStatus.of(merchant.getStatus());
        if (status == MerchantStatus.OPEN) {
            return;
        }
        throw switch (status) {
            case PAUSED -> new BizException(ErrorCode.MERCHANT_PAUSED);
            case RESTING -> new BizException(ErrorCode.MERCHANT_RESTING);
            case DISABLED -> new BizException(ErrorCode.MERCHANT_DISABLED);
            default -> new BizException(ErrorCode.MERCHANT_NOT_APPROVED);
        };
    }

    private List<Orders> activeOrders(Long accountId, Long merchantId) {
        return ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getAccountId, accountId)
                .eq(Orders::getMerchantId, merchantId)
                .in(Orders::getStatus, OrderStatus.activeNames())
                .orderByDesc(Orders::getCreateTime));
    }

    // ===================== 商家操作 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long merchantId, Long operatorAccountId, Long orderId) {
        Orders order = requireMerchantOrder(merchantId, orderId);
        transition(order, OrderStatus.MAKING, OrderConstants.ACTION_ACCEPT,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, "商家接单",
                wrapper -> wrapper.set(Orders::getAcceptTime, LocalDateTime.now()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long merchantId, Long operatorAccountId, Long orderId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "拒单必须填写原因");
        }
        Orders order = requireMerchantOrder(merchantId, orderId);
        transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_REJECT,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, reason,
                wrapper -> wrapper
                        .set(Orders::getCancelTime, LocalDateTime.now())
                        .set(Orders::getCancelSide, OrderConstants.SIDE_MERCHANT)
                        .set(Orders::getCancelType, OrderConstants.CANCEL_MERCHANT_REJECT)
                        .set(Orders::getCancelReason, reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void makeDone(Long merchantId, Long operatorAccountId, Long orderId) {
        Orders order = requireMerchantOrder(merchantId, orderId);
        transition(order, OrderStatus.WAIT_PICKUP, OrderConstants.ACTION_MAKE_DONE,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, "制作完成",
                wrapper -> wrapper.set(Orders::getMakeDoneTime, LocalDateTime.now()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void pickup(Long merchantId, Long operatorAccountId, Long orderId) {
        Orders order = requireMerchantOrder(merchantId, orderId);
        transition(order, OrderStatus.COMPLETED, OrderConstants.ACTION_PICKUP,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, "确认取餐",
                wrapper -> wrapper
                        .set(Orders::getPickupTime, LocalDateTime.now())
                        .set(Orders::getTimeoutNotPicked, 0));
        // 销量只在订单完成时累加（7.6）
        for (OrderItem item : normalItems(order.getId())) {
            catalogAdminService.increaseSales(item.getProductId(), item.getQuantity());
        }
    }

    // ===================== 取消 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void userCancel(Long accountId, Long orderId, String reason) {
        Orders order = requireUserOrder(accountId, orderId);
        OrderStatus status = OrderStatus.of(order.getStatus());
        if (status == OrderStatus.MAKING) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "制作中的订单请先申请取消");
        }
        if (status == OrderStatus.WAIT_PICKUP) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "已制作完成，请尽快取餐");
        }
        if (status != OrderStatus.PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL);
        }
        transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_USER_CANCEL,
                OrderConstants.OPERATOR_USER, accountId,
                StringUtils.hasText(reason) ? reason : "用户取消",
                wrapper -> wrapper
                        .set(Orders::getCancelTime, LocalDateTime.now())
                        .set(Orders::getCancelSide, OrderConstants.SIDE_USER)
                        .set(Orders::getCancelType, OrderConstants.CANCEL_USER)
                        .set(Orders::getCancelReason, reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyCancel(Long accountId, Long orderId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "申请取消必须填写原因");
        }
        Orders order = requireUserOrder(accountId, orderId);
        if (OrderStatus.of(order.getStatus()) != OrderStatus.MAKING) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "只有制作中的订单可以申请取消");
        }
        int rows = ordersMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .eq(Orders::getStatus, OrderStatus.MAKING.name())
                .eq(Orders::getCancelApplyStatus, OrderConstants.APPLY_NONE)
                .set(Orders::getCancelApplyStatus, OrderConstants.APPLY_PENDING)
                .set(Orders::getCancelApplyReason, reason)
                .set(Orders::getCancelApplyTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED, "已有待处理的取消申请");
        }
        writeLog(order, OrderConstants.ACTION_CANCEL_APPLY, OrderStatus.MAKING, OrderStatus.MAKING,
                OrderConstants.OPERATOR_USER, accountId, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void agreeCancel(Long merchantId, Long operatorAccountId, Long orderId) {
        Orders order = requireMerchantOrder(merchantId, orderId);
        if (!OrderConstants.APPLY_PENDING.equals(order.getCancelApplyStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "没有待处理的取消申请");
        }
        transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_CANCEL_AGREE,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, "商家同意取消",
                wrapper -> wrapper
                        .set(Orders::getCancelTime, LocalDateTime.now())
                        .set(Orders::getCancelSide, OrderConstants.SIDE_MERCHANT)
                        .set(Orders::getCancelType, OrderConstants.CANCEL_MERCHANT_AGREE)
                        .set(Orders::getCancelApplyStatus, OrderConstants.APPLY_AGREED));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refuseCancel(Long merchantId, Long operatorAccountId, Long orderId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "拒绝取消必须填写原因");
        }
        Orders order = requireMerchantOrder(merchantId, orderId);
        int rows = ordersMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .eq(Orders::getStatus, OrderStatus.MAKING.name())
                .eq(Orders::getCancelApplyStatus, OrderConstants.APPLY_PENDING)
                .set(Orders::getCancelApplyStatus, OrderConstants.APPLY_REFUSED)
                .set(Orders::getCancelRefuseReason, reason));
        if (rows == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED, "没有待处理的取消申请");
        }
        writeLog(order, OrderConstants.ACTION_CANCEL_REFUSE, OrderStatus.MAKING, OrderStatus.MAKING,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, reason);
    }

    // ===================== 超时 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelAcceptTimeout(Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || OrderStatus.of(order.getStatus()) != OrderStatus.PENDING) {
            return;
        }
        int timeoutMinutes = bizProperties.getOrder().getAcceptTimeoutMinutes();
        if (order.getCreateTime() != null
                && order.getCreateTime().plusMinutes(timeoutMinutes).isAfter(LocalDateTime.now())) {
            return;
        }
        transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_TIMEOUT_CANCEL,
                OrderConstants.OPERATOR_SYSTEM, null, "商家超时未接单",
                wrapper -> wrapper
                        .set(Orders::getCancelTime, LocalDateTime.now())
                        .set(Orders::getCancelSide, OrderConstants.SIDE_SYSTEM)
                        .set(Orders::getCancelType, OrderConstants.CANCEL_TIMEOUT_UNACCEPTED)
                        .set(Orders::getTimeoutUnaccepted, 1));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePickupTimeout(Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || OrderStatus.of(order.getStatus()) != OrderStatus.WAIT_PICKUP) {
            return;
        }
        int timeoutHours = bizProperties.getOrder().getPickupTimeoutHours();
        if (order.getMakeDoneTime() == null
                || order.getMakeDoneTime().plusHours(timeoutHours).isAfter(LocalDateTime.now())) {
            return;
        }
        transition(order, OrderStatus.COMPLETED, OrderConstants.ACTION_AUTO_COMPLETE,
                OrderConstants.OPERATOR_SYSTEM, null, "超时未取自动完成",
                wrapper -> wrapper
                        .set(Orders::getPickupTime, LocalDateTime.now())
                        .set(Orders::getTimeoutNotPicked, 1));
    }

    @Override
    public int cancelOverdueAcceptOrders() {
        int minutes = Math.max(1, bizProperties.getOrder().getAcceptTimeoutMinutes());
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(minutes);
        List<Orders> overdue = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, OrderStatus.PENDING.name())
                .lt(Orders::getCreateTime, threshold)
                .orderByAsc(Orders::getCreateTime)
                .last("limit 100"));
        int count = 0;
        for (Orders order : overdue) {
            try {
                cancelAcceptTimeout(order.getId());
                count++;
            } catch (Exception e) {
                log.warn("扫描取消超时订单失败 orderId={}", order.getId(), e);
            }
        }
        return count;
    }

    @Override
    public int completeOverduePickupOrders() {
        int hours = Math.max(1, bizProperties.getOrder().getPickupTimeoutHours());
        LocalDateTime threshold = LocalDateTime.now().minusHours(hours);
        List<Orders> overdue = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, OrderStatus.WAIT_PICKUP.name())
                .isNotNull(Orders::getMakeDoneTime)
                .lt(Orders::getMakeDoneTime, threshold)
                .orderByAsc(Orders::getMakeDoneTime)
                .last("limit 100"));
        int count = 0;
        for (Orders order : overdue) {
            try {
                completePickupTimeout(order.getId());
                count++;
            } catch (Exception e) {
                log.warn("扫描自动完成订单失败 orderId={}", order.getId(), e);
            }
        }
        return count;
    }

    @Override
    public OrderDailySummary summarize(Long merchantId, LocalDate statDate) {
        LocalDateTime start = statDate.atStartOfDay();
        LocalDateTime end = statDate.plusDays(1).atStartOfDay();

        List<Orders> completed = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getMerchantId, merchantId)
                .eq(Orders::getStatus, OrderStatus.COMPLETED.name())
                .eq(Orders::getTimeoutNotPicked, 0)
                .ge(Orders::getPickupTime, start)
                .lt(Orders::getPickupTime, end));
        Long cancelCount = ordersMapper.selectCount(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getMerchantId, merchantId)
                .eq(Orders::getStatus, OrderStatus.CANCELLED.name())
                .ge(Orders::getCancelTime, start)
                .lt(Orders::getCancelTime, end));

        BigDecimal amount = ZERO;
        long makeSum = 0;
        long waitSum = 0;
        int makeCount = 0;
        int waitCount = 0;
        for (Orders order : completed) {
            if (order.getTotalAmount() != null) {
                amount = amount.add(order.getTotalAmount());
            }
            if (order.getAcceptTime() != null && order.getMakeDoneTime() != null) {
                makeSum += Duration.between(order.getAcceptTime(), order.getMakeDoneTime()).getSeconds();
                makeCount++;
            }
            if (order.getCreateTime() != null && order.getPickupTime() != null) {
                waitSum += Duration.between(order.getCreateTime(), order.getPickupTime()).getSeconds();
                waitCount++;
            }
        }

        int shortageCount = 0;
        List<OrderShortage> shortages = orderShortageMapper.selectList(
                new LambdaQueryWrapper<OrderShortage>()
                        .eq(OrderShortage::getMerchantId, merchantId)
                        .ge(OrderShortage::getCreateTime, start)
                        .lt(OrderShortage::getCreateTime, end)
                        .select(OrderShortage::getOrderId));
        shortageCount = (int) shortages.stream().map(OrderShortage::getOrderId).distinct().count();

        return new OrderDailySummary(
                completed.size(),
                cancelCount == null ? 0 : cancelCount.intValue(),
                amount,
                shortageCount,
                makeCount == 0 ? 0 : (int) (makeSum / makeCount),
                waitCount == 0 ? 0 : (int) (waitSum / waitCount));
    }

    @Override
    public List<Long> merchantsWithOrders(LocalDate statDate) {
        LocalDateTime start = statDate.atStartOfDay();
        LocalDateTime end = statDate.plusDays(1).atStartOfDay();
        List<Orders> orders = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, OrderStatus.COMPLETED.name())
                .ge(Orders::getPickupTime, start)
                .lt(Orders::getPickupTime, end)
                .select(Orders::getMerchantId));
        return orders.stream().map(Orders::getMerchantId).distinct().toList();
    }

    // ===================== 查询 =====================

    @Override
    public OrderDetailView userDetail(Long accountId, Long orderId) {
        return buildDetail(requireUserOrder(accountId, orderId));
    }

    @Override
    public OrderDetailView merchantDetail(Long merchantId, Long orderId) {
        return buildDetail(requireMerchantOrder(merchantId, orderId));
    }

    @Override
    public OrderDetailView adminDetail(Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return buildDetail(order);
    }

    @Override
    public Map<Long, Long> countByAccountIds(java.util.Collection<Long> accountIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (accountIds == null || accountIds.isEmpty()) {
            return counts;
        }
        List<Long> ids = accountIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return counts;
        }
        for (Orders order : ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .in(Orders::getAccountId, ids)
                .select(Orders::getAccountId))) {
            counts.merge(order.getAccountId(), 1L, Long::sum);
        }
        return counts;
    }

    @Override
    public PageResult<OrderCardView> userList(Long accountId, String group, int page, int size) {
        LambdaQueryWrapper<Orders> wrapper = new LambdaQueryWrapper<Orders>()
                .eq(Orders::getAccountId, accountId);
        if (GROUP_ACTIVE.equalsIgnoreCase(group)) {
            wrapper.in(Orders::getStatus, OrderStatus.activeNames());
        } else if (GROUP_HISTORY.equalsIgnoreCase(group)) {
            wrapper.in(Orders::getStatus, OrderStatus.COMPLETED.name(), OrderStatus.CANCELLED.name());
        }
        wrapper.orderByDesc(Orders::getCreateTime);
        return pageOrders(wrapper, page, size, null);
    }

    @Override
    public PageResult<OrderCardView> merchantList(Long merchantId, String status, Long accountId,
                                                  int page, int size) {
        LambdaQueryWrapper<Orders> wrapper = new LambdaQueryWrapper<Orders>()
                .eq(Orders::getMerchantId, merchantId);
        if (accountId != null) {
            wrapper.eq(Orders::getAccountId, accountId)
                    .in(Orders::getStatus, OrderStatus.activeNames());
        } else if (StringUtils.hasText(status)) {
            if (GROUP_ACTIVE.equalsIgnoreCase(status)) {
                wrapper.in(Orders::getStatus, OrderStatus.activeNames());
            } else {
                wrapper.eq(Orders::getStatus, status);
            }
        }
        wrapper.orderByDesc(Orders::getCreateTime);
        return pageOrders(wrapper, page, size, merchantId);
    }

    private PageResult<OrderCardView> pageOrders(LambdaQueryWrapper<Orders> wrapper, int page, int size,
                                                 Long sameUserMerchantId) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<Orders> result = ordersMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<Orders> records = result.getRecords();
        Map<Long, String> summaries = itemSummaries(records);
        Map<Long, Integer> sameUserCounts = sameUserMerchantId == null
                ? Map.of() : sameUserCounts(sameUserMerchantId, records);

        List<OrderCardView> cards = records.stream()
                .map(order -> new OrderCardView(
                        order.getId(),
                        order.getOrderNo(),
                        order.getMerchantId(),
                        order.getPickupNo(),
                        order.getStatus(),
                        order.getOrderType(),
                        order.getTotalAmount(),
                        order.getItemCount(),
                        summaries.getOrDefault(order.getId(), ""),
                        order.getCreateTime(),
                        sameUserCounts.getOrDefault(order.getAccountId(), 1)))
                .toList();
        return PageResult.of(cards, result.getTotal(), pageNo, pageSize);
    }

    private Map<Long, String> itemSummaries(List<Orders> orders) {
        if (orders.isEmpty()) {
            return Map.of();
        }
        List<Long> orderIds = orders.stream().map(Orders::getId).toList();
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .in(OrderItem::getOrderId, orderIds)
                .eq(OrderItem::getStatus, OrderConstants.ITEM_NORMAL));
        Map<Long, List<OrderItem>> byOrder = new LinkedHashMap<>();
        for (OrderItem item : items) {
            byOrder.computeIfAbsent(item.getOrderId(), key -> new ArrayList<>()).add(item);
        }
        Map<Long, String> summaries = new HashMap<>();
        byOrder.forEach((orderId, orderItems) -> {
            String summary = orderItems.stream()
                    .map(item -> item.getProductName() + "×" + item.getQuantity())
                    .reduce((left, right) -> left + "、" + right)
                    .orElse("");
            summaries.put(orderId, summary);
        });
        return summaries;
    }

    /**
     * 同人多单标记（6.13）：按 (merchantId, accountId) 实时聚合进行中订单数，不落库。
     */
    private Map<Long, Integer> sameUserCounts(Long merchantId, List<Orders> orders) {
        List<Long> accountIds = orders.stream().map(Orders::getAccountId).distinct().toList();
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        List<Orders> active = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getMerchantId, merchantId)
                .in(Orders::getAccountId, accountIds)
                .in(Orders::getStatus, OrderStatus.activeNames()));
        Map<Long, Integer> counts = new HashMap<>();
        for (Orders order : active) {
            counts.merge(order.getAccountId(), 1, Integer::sum);
        }
        return counts;
    }

    private OrderDetailView buildDetail(Orders order) {
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getId));
        List<OrderItemOption> options = orderItemOptionMapper.selectList(new LambdaQueryWrapper<OrderItemOption>()
                .eq(OrderItemOption::getOrderId, order.getId())
                .orderByAsc(OrderItemOption::getId));
        Map<Long, List<OrderItemOption>> optionsByItem = new HashMap<>();
        for (OrderItemOption option : options) {
            optionsByItem.computeIfAbsent(option.getOrderItemId(), key -> new ArrayList<>()).add(option);
        }

        List<OrderDetailView.ItemView> itemViews = items.stream()
                .map(item -> new OrderDetailView.ItemView(
                        item.getId(),
                        item.getProductId(),
                        item.getProductName(),
                        item.getBasePrice(),
                        item.getOptionAmount(),
                        item.getUnitAmount(),
                        item.getQuantity(),
                        item.getItemAmount(),
                        item.getMakeMinutes(),
                        item.getRemark(),
                        item.getStatus(),
                        optionsByItem.getOrDefault(item.getId(), List.of()).stream()
                                .map(option -> new OrderDetailView.OptionView(
                                        option.getId(),
                                        option.getGroupName(),
                                        option.getOptionName(),
                                        option.getAddPrice(),
                                        option.getStatus()))
                                .toList()))
                .toList();

        OrderShortage shortage = orderShortageMapper.selectOne(new LambdaQueryWrapper<OrderShortage>()
                .eq(OrderShortage::getOrderId, order.getId())
                .orderByDesc(OrderShortage::getCreateTime)
                .last("limit 1"));
        List<OrderOperationLog> logs = orderOperationLogMapper.selectList(
                new LambdaQueryWrapper<OrderOperationLog>()
                        .eq(OrderOperationLog::getOrderId, order.getId())
                        .orderByAsc(OrderOperationLog::getCreateTime));

        return new OrderDetailView(
                order.getId(),
                order.getOrderNo(),
                order.getMerchantId(),
                order.getAccountId(),
                order.getPickupNo(),
                order.getStatus(),
                order.getOrderType(),
                order.getTotalAmount(),
                order.getItemCount(),
                order.getRemark(),
                order.getCreateTime(),
                order.getAcceptTime(),
                order.getMakeDoneTime(),
                order.getPickupTime(),
                order.getCancelTime(),
                order.getCancelType(),
                order.getCancelReason(),
                order.getCancelApplyStatus(),
                order.getCancelApplyReason(),
                order.getCancelRefuseReason(),
                itemViews,
                buildShortageView(shortage),
                logs.stream()
                        .map(entry -> new OrderDetailView.LogView(
                                entry.getAction(), entry.getFromStatus(), entry.getToStatus(),
                                entry.getOperatorType(), entry.getRemark(), entry.getCreateTime()))
                        .toList());
    }

    private OrderDetailView.ShortageView buildShortageView(OrderShortage shortage) {
        if (shortage == null) {
            return null;
        }
        List<OrderShortageItem> items = orderShortageItemMapper.selectList(
                new LambdaQueryWrapper<OrderShortageItem>()
                        .eq(OrderShortageItem::getShortageId, shortage.getId()));
        return new OrderDetailView.ShortageView(
                shortage.getId(),
                shortage.getStatus(),
                shortage.getHandleType(),
                shortage.getExpireTime(),
                shortage.getUserChoice(),
                shortage.getBeforeAmount(),
                shortage.getAfterAmount(),
                items.stream()
                        .map(item -> new OrderDetailView.ShortageItemView(
                                item.getGroupName(), item.getOptionName(), item.getHandleType(),
                                item.getReplaceOptionName(), item.getReplaceAddPrice()))
                        .toList());
    }

    // ===================== 内部方法 =====================

    private Orders requireUserOrder(Long accountId, Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || !order.getAccountId().equals(accountId)) {
            // 不区分“不存在”与“无权限”，避免探测（5.5）
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private Orders requireMerchantOrder(Long merchantId, Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || !order.getMerchantId().equals(merchantId)) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private List<OrderItem> normalItems(Long orderId) {
        return orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getStatus, OrderConstants.ITEM_NORMAL));
    }

    /**
     * 统一状态变更：转移表校验 + 条件更新 + 日志 + 队列缓存失效（6.2）。
     */
    private void transition(Orders order, OrderStatus to, String action, String operatorType,
                            Long operatorId, String remark,
                            Consumer<LambdaUpdateWrapper<Orders>> extraSets) {
        OrderStatus from = OrderStatus.of(order.getStatus());
        from.checkTransitionTo(to);

        LambdaUpdateWrapper<Orders> wrapper = new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .eq(Orders::getStatus, from.name())
                .set(Orders::getStatus, to.name())
                .setSql("version = version + 1, update_time = now(3)");
        if (extraSets != null) {
            extraSets.accept(wrapper);
        }
        int rows = ordersMapper.update(null, wrapper);
        if (rows == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED);
        }
        writeLog(order, action, from, to, operatorType, operatorId, remark);
        notifyUserOnTransition(order, to);
        queueService.evict(order.getMerchantId());
        log.info("订单状态流转 orderId={} {} -> {}", order.getId(), from, to);
    }

    /**
     * 状态变更给用户发站内消息（必达）与订阅消息（增强，走 MQ）。
     */
    private void notifyUserOnTransition(Orders order, OrderStatus to) {
        String title = switch (to) {
            case MAKING -> "商家已接单";
            case WAIT_PICKUP -> "制作完成，请取餐";
            case COMPLETED -> "订单已完成";
            case CANCELLED -> "订单已取消";
            default -> null;
        };
        if (title == null) {
            return;
        }
        notifyService.writeInApp(order.getAccountId(), Role.USER, NotifyConstants.MSG_ORDER_STATUS,
                title, "取餐号 " + order.getPickupNo(), NotifyConstants.BIZ_ORDER, order.getId());

        String template = switch (to) {
            case MAKING -> NotifyConstants.TEMPLATE_ORDER_ACCEPT;
            case WAIT_PICKUP -> NotifyConstants.TEMPLATE_ORDER_DONE;
            case COMPLETED -> NotifyConstants.TEMPLATE_ORDER_PICKUP;
            case CANCELLED -> NotifyConstants.TEMPLATE_ORDER_CANCEL;
            default -> null;
        };
        if (template != null) {
            afterCommit(() -> mqProducer.sendSubscribe(new SubscribeSendMessage(
                    MqConstants.TYPE_SUBSCRIBE_SEND, template, NotifyConstants.BIZ_ORDER,
                    order.getId(), order.getAccountId(),
                    "/pages-user/order/detail?id=" + order.getId())));
        }
    }

    private void writeLog(Orders order, String action, OrderStatus from, OrderStatus to,
                          String operatorType, Long operatorId, String remark) {
        OrderOperationLog entry = new OrderOperationLog();
        entry.setOrderId(order.getId());
        entry.setMerchantId(order.getMerchantId());
        entry.setOperatorType(operatorType);
        entry.setOperatorId(operatorId);
        entry.setAction(action);
        entry.setFromStatus(from == null ? null : from.name());
        entry.setToStatus(to == null ? null : to.name());
        entry.setRemark(remark);
        entry.setIp(IpUtils.currentIp());
        orderOperationLogMapper.insert(entry);
    }

    private OrderCreatedView buildCreated(Orders order) {
        var queue = queueService.current(order.getMerchantId());
        return new OrderCreatedView(
                order.getId(),
                order.getOrderNo(),
                order.getPickupNo(),
                order.getStatus(),
                order.getBizDate(),
                order.getTotalAmount(),
                order.getItemCount(),
                queue.waitMinutes(),
                queue.estimatedPickupTime());
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * 一条购物车明细的解析结果。
     */
    private record ResolvedItem(CreateOrderRequest.Item item, OrderableProduct product,
                                BigDecimal itemAmount) {
    }
}
