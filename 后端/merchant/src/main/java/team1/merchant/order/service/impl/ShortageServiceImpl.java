package team1.merchant.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import team1.merchant.catalog.dto.OrderableProduct;
import team1.merchant.catalog.dto.ProductDetailView;
import team1.merchant.catalog.service.CatalogQueryService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.properties.BizProperties;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.IpUtils;
import team1.merchant.common.util.JsonUtils;
import team1.merchant.infra.mq.MqProducer;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.order.dto.CreateOrderRequest;
import team1.merchant.order.dto.ShortageCreateRequest;
import team1.merchant.order.dto.ShortageRespondRequest;
import team1.merchant.order.entity.OrderChangeRecord;
import team1.merchant.order.entity.OrderItem;
import team1.merchant.order.entity.OrderItemOption;
import team1.merchant.order.entity.OrderOperationLog;
import team1.merchant.order.entity.OrderShortage;
import team1.merchant.order.entity.OrderShortageItem;
import team1.merchant.order.entity.Orders;
import team1.merchant.order.enums.OrderConstants;
import team1.merchant.order.enums.OrderStatus;
import team1.merchant.order.mapper.OrderChangeRecordMapper;
import team1.merchant.order.mapper.OrderItemMapper;
import team1.merchant.order.mapper.OrderItemOptionMapper;
import team1.merchant.order.mapper.OrderOperationLogMapper;
import team1.merchant.order.mapper.OrderShortageItemMapper;
import team1.merchant.order.mapper.OrderShortageMapper;
import team1.merchant.order.mapper.OrdersMapper;
import team1.merchant.order.service.QueueService;
import team1.merchant.order.service.ShortageService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.service.ShopProfileService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 缺料流程实现。
 *
 * <p>改单口径（7.7）：换菜/减项不删除旧行，用 {@code status = REPLACED/REMOVED} 软作废，
 * 所有金额聚合只统计 {@code NORMAL}；改单与重算主表金额在同一事务内完成（BR-10）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShortageServiceImpl implements ShortageService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final int MAX_REMARK_LENGTH = 255;

    private final OrdersMapper ordersMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderItemOptionMapper orderItemOptionMapper;
    private final OrderShortageMapper orderShortageMapper;
    private final OrderShortageItemMapper orderShortageItemMapper;
    private final OrderChangeRecordMapper orderChangeRecordMapper;
    private final OrderOperationLogMapper orderOperationLogMapper;
    private final CatalogQueryService catalogQueryService;
    private final QueueService queueService;
    private final MqProducer mqProducer;
    private final BizProperties bizProperties;
    private final NotifyService notifyService;
    private final ShopProfileService shopProfileService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Long merchantId, Long operatorAccountId, Long orderId, ShortageCreateRequest request) {
        Orders order = requireMerchantOrder(merchantId, orderId);
        if (OrderStatus.of(order.getStatus()) != OrderStatus.MAKING) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "只有制作中的订单可以发起缺料");
        }
        String handleType = normalizeOrderHandleType(request.handleType());

        Map<Long, OrderItem> itemById = new HashMap<>();
        for (OrderItem item : normalItems(orderId)) {
            itemById.put(item.getId(), item);
        }
        Map<Long, OrderItemOption> optionById = new HashMap<>();
        for (OrderItemOption option : normalOptions(orderId)) {
            optionById.put(option.getId(), option);
        }

        List<DraftItem> drafts = new ArrayList<>();
        if (request.items() != null) {
            for (ShortageCreateRequest.Item reqItem : request.items()) {
                OrderItem orderItem = itemById.get(reqItem.orderItemId());
                if (orderItem == null) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "明细不属于该订单");
                }
                OrderItemOption option = optionById.get(reqItem.orderOptionId());
                if (option == null || !option.getOrderItemId().equals(orderItem.getId())) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "选项不属于该明细");
                }
                String itemHandle = normalizeItemHandleType(reqItem.handleType());
                String replaceName = null;
                BigDecimal replacePrice = null;
                if (OrderConstants.HANDLE_REPLACE.equals(itemHandle)) {
                    if (reqItem.replaceOptionId() == null) {
                        throw new BizException(ErrorCode.PARAM_INVALID, "替换项不能为空");
                    }
                    ProductDetailView.OptionView replace = catalogQueryService.option(
                            merchantId, reqItem.replaceOptionId());
                    if (replace.shortage() || !replace.enabled()) {
                        throw new BizException(ErrorCode.OPTION_SHORTAGE, "替换项也不可用：" + replace.name());
                    }
                    replaceName = replace.name();
                    replacePrice = replace.addPrice();
                }
                drafts.add(new DraftItem(orderItem, option, itemHandle,
                        reqItem.replaceOptionId(), replaceName, replacePrice));
            }
        }
        if (drafts.isEmpty() && !OrderConstants.HANDLE_SUGGEST_CANCEL.equals(handleType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请勾选无法提供的选项");
        }

        int confirmMinutes = bizProperties.getShortage().getConfirmTimeoutMinutes();
        OrderShortage shortage = new OrderShortage();
        shortage.setOrderId(orderId);
        shortage.setMerchantId(merchantId);
        shortage.setHandleType(handleType);
        shortage.setStatus(OrderConstants.SHORTAGE_WAIT);
        shortage.setInitiatorAccountId(operatorAccountId);
        shortage.setExpireTime(LocalDateTime.now().plusMinutes(confirmMinutes));
        shortage.setBeforeAmount(order.getTotalAmount());
        shortage.setRemark(truncate(request.remark()));
        orderShortageMapper.insert(shortage);

        for (DraftItem draft : drafts) {
            OrderShortageItem item = new OrderShortageItem();
            item.setShortageId(shortage.getId());
            item.setOrderId(orderId);
            item.setOrderItemId(draft.orderItem().getId());
            item.setOrderOptionId(draft.option().getId());
            item.setOptionId(draft.option().getOptionId());
            item.setOptionName(draft.option().getOptionName());
            item.setGroupId(draft.option().getGroupId());
            item.setGroupName(draft.option().getGroupName());
            item.setHandleType(draft.handleType());
            item.setReplaceOptionId(draft.replaceOptionId());
            item.setReplaceOptionName(draft.replaceName());
            item.setReplaceAddPrice(draft.replacePrice());
            orderShortageItemMapper.insert(item);
        }

        transition(order, OrderStatus.SHORTAGE_WAIT, OrderConstants.ACTION_SHORTAGE_INIT,
                OrderConstants.OPERATOR_MERCHANT, operatorAccountId, "商家发起缺料", null);
        notifyService.writeInApp(order.getAccountId(), Role.USER, NotifyConstants.MSG_SHORTAGE,
                "缺料待确认", "商家发起缺料，请在 " + confirmMinutes + " 分钟内确认，超时将整单取消",
                NotifyConstants.BIZ_ORDER, order.getId());
        afterCommit(() -> mqProducer.sendShortageTimeout(shortage.getId(), orderId));
        log.info("发起缺料 shortageId={} orderId={}", shortage.getId(), orderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void respond(Long accountId, Long orderId, Long shortageId, ShortageRespondRequest request) {
        Orders order = requireUserOrder(accountId, orderId);
        if (OrderStatus.of(order.getStatus()) != OrderStatus.SHORTAGE_WAIT) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "订单不在缺料待确认状态");
        }
        OrderShortage shortage = orderShortageMapper.selectById(shortageId);
        if (shortage == null || !shortage.getOrderId().equals(orderId)) {
            throw new BizException(ErrorCode.SHORTAGE_NOT_FOUND);
        }
        if (!OrderConstants.SHORTAGE_WAIT.equals(shortage.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED, "缺料已处理");
        }
        if (shortage.getExpireTime().isBefore(LocalDateTime.now())) {
            // 不在本次请求里取消订单：取消会改动订单，随后抛异常会把事务回滚掉。
            // 由 MQ 消费者或定时扫描按 expire_time 兜底取消（9.4）。
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED, "缺料确认已超时，请刷新订单状态");
        }

        String choice = request.choice().trim().toUpperCase();
        if (!OrderConstants.CHOICE_ACCEPT.equals(choice)
                && !OrderConstants.CHOICE_CANCEL.equals(choice)
                && !OrderConstants.CHOICE_CHANGE_PRODUCT.equals(choice)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择同意、取消或更换商品");
        }

        String shortageStatus = OrderConstants.CHOICE_CANCEL.equals(choice)
                ? OrderConstants.SHORTAGE_CANCELLED : OrderConstants.SHORTAGE_ACCEPTED;
        int rows = orderShortageMapper.update(null, new LambdaUpdateWrapper<OrderShortage>()
                .eq(OrderShortage::getId, shortageId)
                .eq(OrderShortage::getStatus, OrderConstants.SHORTAGE_WAIT)
                .eq(OrderShortage::getVersion, shortage.getVersion())
                .set(OrderShortage::getStatus, shortageStatus)
                .set(OrderShortage::getUserChoice, choice)
                .set(OrderShortage::getUserChoiceTime, LocalDateTime.now())
                .set(OrderShortage::getFinishTime, LocalDateTime.now())
                .setSql("version = version + 1"));
        if (rows == 0) {
            // 用户确认与超时任务并发，后到者影响行数为 0
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED, "缺料已被处理");
        }

        String beforeSnapshot = itemsSnapshot(orderId);
        BigDecimal beforeAmount = order.getTotalAmount();

        if (OrderConstants.CHOICE_CANCEL.equals(choice)) {
            transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_SHORTAGE_CANCEL,
                    OrderConstants.OPERATOR_USER, accountId, "用户因缺料整单取消",
                    wrapper -> wrapper
                            .set(Orders::getCancelTime, LocalDateTime.now())
                            .set(Orders::getCancelSide, OrderConstants.SIDE_USER)
                            .set(Orders::getCancelType, OrderConstants.CANCEL_SHORTAGE_USER)
                            .set(Orders::getCancelReason, request.remark()));
            writeChangeRecord(order, shortageId, OrderConstants.CHANGE_SHORTAGE_CANCEL,
                    beforeSnapshot, beforeAmount, null, ZERO, OrderConstants.OPERATOR_USER, accountId);
            notifyMerchant(order, choice);
            return;
        }

        if (OrderConstants.CHOICE_ACCEPT.equals(choice)) {
            applyAccept(order, shortage);
        } else {
            rebuildItems(order, request.newItems());
        }

        BigDecimal afterAmount = recomputeTotals(order);
        orderShortageMapper.update(null, new LambdaUpdateWrapper<OrderShortage>()
                .eq(OrderShortage::getId, shortageId)
                .set(OrderShortage::getAfterAmount, afterAmount));

        transition(order, OrderStatus.MAKING, OrderConstants.ACTION_SHORTAGE_CONFIRM,
                OrderConstants.OPERATOR_USER, accountId, "用户确认改单", null);
        writeChangeRecord(order, shortageId,
                OrderConstants.CHOICE_ACCEPT.equals(choice)
                        ? OrderConstants.CHANGE_SHORTAGE_ACCEPT : OrderConstants.CHANGE_PRODUCT,
                beforeSnapshot, beforeAmount, itemsSnapshot(orderId), afterAmount,
                OrderConstants.OPERATOR_USER, accountId);
        notifyMerchant(order, choice);
    }

    @Override
    public int cancelOverdueShortages() {
        List<OrderShortage> overdue = orderShortageMapper.selectList(new LambdaQueryWrapper<OrderShortage>()
                .eq(OrderShortage::getStatus, OrderConstants.SHORTAGE_WAIT)
                .lt(OrderShortage::getExpireTime, LocalDateTime.now())
                .orderByAsc(OrderShortage::getExpireTime)
                .last("limit 100"));
        int count = 0;
        for (OrderShortage shortage : overdue) {
            try {
                cancelByTimeout(shortage.getId());
                count++;
            } catch (Exception e) {
                log.warn("扫描取消超时缺料失败 shortageId={}", shortage.getId(), e);
            }
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByTimeout(Long shortageId) {
        OrderShortage shortage = orderShortageMapper.selectById(shortageId);
        if (shortage == null) {
            return;
        }
        Orders order = ordersMapper.selectById(shortage.getOrderId());
        cancelTimeoutInternal(shortage, order);
    }

    // ===================== 改单 =====================

    /**
     * 同意替换或减项：换菜保留旧行标 REPLACED，减项标 REMOVED，再重算明细与主表金额。
     */
    private void applyAccept(Orders order, OrderShortage shortage) {
        List<OrderShortageItem> shortageItems = orderShortageItemMapper.selectList(
                new LambdaQueryWrapper<OrderShortageItem>()
                        .eq(OrderShortageItem::getShortageId, shortage.getId()));
        Map<Long, BigDecimal> affectedItems = new HashMap<>();
        for (OrderShortageItem item : shortageItems) {
            if (OrderConstants.HANDLE_REPLACE.equals(item.getHandleType())) {
                orderItemOptionMapper.update(null, new LambdaUpdateWrapper<OrderItemOption>()
                        .eq(OrderItemOption::getId, item.getOrderOptionId())
                        .set(OrderItemOption::getOptionId, item.getReplaceOptionId())
                        .set(OrderItemOption::getOptionName, item.getReplaceOptionName())
                        .set(OrderItemOption::getAddPrice, item.getReplaceAddPrice())
                        .set(OrderItemOption::getStatus, OrderConstants.OPTION_NORMAL));
            } else {
                orderItemOptionMapper.update(null, new LambdaUpdateWrapper<OrderItemOption>()
                        .eq(OrderItemOption::getId, item.getOrderOptionId())
                        .set(OrderItemOption::getStatus, OrderConstants.OPTION_REMOVED));
            }
            affectedItems.put(item.getOrderItemId(), ZERO);
        }
        affectedItems.keySet().forEach(this::recomputeItem);
        queueService.evict(order.getMerchantId());
    }

    /**
     * 更换其他商品：旧明细整体作废，按新明细重建。
     */
    private void rebuildItems(Orders order, List<CreateOrderRequest.Item> newItems) {
        if (newItems == null || newItems.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择要更换的商品");
        }
        orderItemMapper.update(null, new LambdaUpdateWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, order.getId())
                .eq(OrderItem::getStatus, OrderConstants.ITEM_NORMAL)
                .set(OrderItem::getStatus, OrderConstants.ITEM_REPLACED));
        orderItemOptionMapper.update(null, new LambdaUpdateWrapper<OrderItemOption>()
                .eq(OrderItemOption::getOrderId, order.getId())
                .eq(OrderItemOption::getStatus, OrderConstants.OPTION_NORMAL)
                .set(OrderItemOption::getStatus, OrderConstants.OPTION_REPLACED));

        for (CreateOrderRequest.Item item : newItems) {
            OrderableProduct product = catalogQueryService.resolveForOrder(
                    order.getMerchantId(), item.productId(), item.optionIds());
            BigDecimal itemAmount = product.unitAmount().multiply(BigDecimal.valueOf(item.quantity()));
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setMerchantId(order.getMerchantId());
            orderItem.setProductId(product.productId());
            orderItem.setProductName(product.name());
            orderItem.setBasePrice(product.basePrice());
            orderItem.setOptionAmount(product.optionAmount());
            orderItem.setUnitAmount(product.unitAmount());
            orderItem.setQuantity(item.quantity());
            orderItem.setItemAmount(itemAmount);
            orderItem.setMakeMinutes(product.makeMinutes());
            orderItem.setRemark(item.remark());
            orderItem.setStatus(OrderConstants.ITEM_NORMAL);
            orderItemMapper.insert(orderItem);

            for (OrderableProduct.SelectedOption option : product.options()) {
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
        queueService.evict(order.getMerchantId());
    }

    private void recomputeItem(Long orderItemId) {
        OrderItem item = orderItemMapper.selectById(orderItemId);
        if (item == null) {
            return;
        }
        List<OrderItemOption> options = orderItemOptionMapper.selectList(
                new LambdaQueryWrapper<OrderItemOption>()
                        .eq(OrderItemOption::getOrderItemId, orderItemId)
                        .eq(OrderItemOption::getStatus, OrderConstants.OPTION_NORMAL));
        BigDecimal optionAmount = options.stream()
                .map(OrderItemOption::getAddPrice)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal unitAmount = item.getBasePrice().add(optionAmount);
        BigDecimal itemAmount = unitAmount.multiply(BigDecimal.valueOf(item.getQuantity()));
        orderItemMapper.update(null, new LambdaUpdateWrapper<OrderItem>()
                .eq(OrderItem::getId, orderItemId)
                .set(OrderItem::getOptionAmount, optionAmount)
                .set(OrderItem::getUnitAmount, unitAmount)
                .set(OrderItem::getItemAmount, itemAmount));
    }

    /**
     * 按 status=NORMAL 的明细重算主表金额与件数（7.6），返回新金额。
     */
    private BigDecimal recomputeTotals(Orders order) {
        List<OrderItem> items = normalItems(order.getId());
        BigDecimal total = ZERO;
        int count = 0;
        for (OrderItem item : items) {
            total = total.add(item.getItemAmount());
            count += item.getQuantity();
        }
        ordersMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .set(Orders::getTotalAmount, total)
                .set(Orders::getItemCount, count));
        return total;
    }

    // ===================== 超时 =====================

    private void cancelTimeoutInternal(OrderShortage shortage, Orders order) {
        if (!OrderConstants.SHORTAGE_WAIT.equals(shortage.getStatus())) {
            return;
        }
        int rows = orderShortageMapper.update(null, new LambdaUpdateWrapper<OrderShortage>()
                .eq(OrderShortage::getId, shortage.getId())
                .eq(OrderShortage::getStatus, OrderConstants.SHORTAGE_WAIT)
                .eq(OrderShortage::getVersion, shortage.getVersion())
                .set(OrderShortage::getStatus, OrderConstants.SHORTAGE_TIMEOUT)
                .set(OrderShortage::getFinishTime, LocalDateTime.now())
                .setSql("version = version + 1"));
        if (rows == 0) {
            return;
        }
        if (order == null || OrderStatus.of(order.getStatus()) != OrderStatus.SHORTAGE_WAIT) {
            return;
        }
        transition(order, OrderStatus.CANCELLED, OrderConstants.ACTION_TIMEOUT_CANCEL,
                OrderConstants.OPERATOR_SYSTEM, null, "缺料超时未响应",
                wrapper -> wrapper
                        .set(Orders::getCancelTime, LocalDateTime.now())
                        .set(Orders::getCancelSide, OrderConstants.SIDE_SYSTEM)
                        .set(Orders::getCancelType, OrderConstants.CANCEL_SHORTAGE_TIMEOUT));
    }

    // ===================== 内部方法 =====================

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
        if (ordersMapper.update(null, wrapper) == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_CHANGED);
        }
        OrderOperationLog entry = new OrderOperationLog();
        entry.setOrderId(order.getId());
        entry.setMerchantId(order.getMerchantId());
        entry.setOperatorType(operatorType);
        entry.setOperatorId(operatorId);
        entry.setAction(action);
        entry.setFromStatus(from.name());
        entry.setToStatus(to.name());
        entry.setRemark(remark);
        entry.setIp(IpUtils.currentIp());
        orderOperationLogMapper.insert(entry);
        queueService.evict(order.getMerchantId());
    }

    private void writeChangeRecord(Orders order, Long shortageId, String changeType,
                                   String beforeSnapshot, BigDecimal beforeAmount,
                                   String afterSnapshot, BigDecimal afterAmount,
                                   String operatorType, Long operatorId) {
        OrderChangeRecord record = new OrderChangeRecord();
        record.setOrderId(order.getId());
        record.setMerchantId(order.getMerchantId());
        record.setShortageId(shortageId);
        record.setChangeType(changeType);
        record.setBeforeSnapshot(beforeSnapshot);
        record.setAfterSnapshot(afterSnapshot);
        record.setBeforeAmount(beforeAmount);
        record.setAfterAmount(afterAmount);
        record.setOperatorType(operatorType);
        record.setOperatorId(operatorId);
        orderChangeRecordMapper.insert(record);
    }

    private String itemsSnapshot(Long orderId) {
        List<Map<String, Object>> snapshot = new ArrayList<>();
        for (OrderItem item : normalItems(orderId)) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("productId", item.getProductId());
            entry.put("productName", item.getProductName());
            entry.put("quantity", item.getQuantity());
            entry.put("itemAmount", item.getItemAmount());
            snapshot.add(entry);
        }
        return JsonUtils.toJson(snapshot);
    }

    private List<OrderItem> normalItems(Long orderId) {
        return orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getStatus, OrderConstants.ITEM_NORMAL));
    }

    private List<OrderItemOption> normalOptions(Long orderId) {
        return orderItemOptionMapper.selectList(new LambdaQueryWrapper<OrderItemOption>()
                .eq(OrderItemOption::getOrderId, orderId)
                .eq(OrderItemOption::getStatus, OrderConstants.OPTION_NORMAL));
    }

    private Orders requireMerchantOrder(Long merchantId, Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || !order.getMerchantId().equals(merchantId)) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private Orders requireUserOrder(Long accountId, Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null || !order.getAccountId().equals(accountId)) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private String normalizeOrderHandleType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "处理方式不能为空");
        }
        String handleType = value.trim().toUpperCase();
        if (!OrderConstants.HANDLE_REPLACE.equals(handleType)
                && !OrderConstants.HANDLE_REMOVE.equals(handleType)
                && !OrderConstants.HANDLE_SUGGEST_CANCEL.equals(handleType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "处理方式只能是 REPLACE / REMOVE / SUGGEST_CANCEL");
        }
        return handleType;
    }

    private String normalizeItemHandleType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "明细处理方式不能为空");
        }
        String handleType = value.trim().toUpperCase();
        if (!OrderConstants.HANDLE_REPLACE.equals(handleType)
                && !OrderConstants.HANDLE_REMOVE.equals(handleType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "明细处理方式只能是 REPLACE 或 REMOVE");
        }
        return handleType;
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_REMARK_LENGTH ? value : value.substring(0, MAX_REMARK_LENGTH);
    }

    /**
     * 缺料处理结果通知商家（商家端需要知道用户确认还是取消）。
     */
    private void notifyMerchant(Orders order, String choice) {
        MerchantProfile profile = shopProfileService.requireByMerchantId(order.getMerchantId());
        String content = OrderConstants.CHOICE_CANCEL.equals(choice)
                ? "用户因缺料取消了订单" : "用户已确认改单，订单回到制作中";
        notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT, NotifyConstants.MSG_ORDER_STATUS,
                "缺料处理结果", content, NotifyConstants.BIZ_ORDER, order.getId());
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

    private record DraftItem(OrderItem orderItem, OrderItemOption option, String handleType,
                             Long replaceOptionId, String replaceName, BigDecimal replacePrice) {
    }
}
