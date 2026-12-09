package team1.merchant.order.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 订单状态与允许的流转（表 6、6.2）。
 *
 * <pre>
 * PENDING ──接单──▶ MAKING ──发起缺料──▶ SHORTAGE_WAIT ──用户确认──▶ MAKING
 *    │                 │                      │
 *    └──拒单/取消/超时──▶ CANCELLED ◀──缺料取消/超时──┘
 *                      └──制作完成──▶ WAIT_PICKUP ──取餐/超时──▶ COMPLETED
 * </pre>
 */
public enum OrderStatus {

    PENDING,
    MAKING,
    SHORTAGE_WAIT,
    WAIT_PICKUP,
    COMPLETED,
    CANCELLED;

    private static final Set<OrderStatus> ACTIVE =
            EnumSet.of(PENDING, MAKING, SHORTAGE_WAIT, WAIT_PICKUP);

    /**
     * 是否属于“进行中”（BR-05 在途订单、同人多单标记的口径）。
     */
    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    public static List<String> activeNames() {
        return ACTIVE.stream().map(Enum::name).toList();
    }

    public boolean canTransitionTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == MAKING || target == CANCELLED;
            case MAKING -> target == SHORTAGE_WAIT || target == WAIT_PICKUP || target == CANCELLED;
            case SHORTAGE_WAIT -> target == MAKING || target == CANCELLED;
            case WAIT_PICKUP -> target == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public void checkTransitionTo(OrderStatus target) {
        if (!canTransitionTo(target)) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL,
                    "订单状态不允许从 " + this + " 变更为 " + target);
        }
    }

    public static OrderStatus of(String value) {
        if (value == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        try {
            return OrderStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
    }
}
