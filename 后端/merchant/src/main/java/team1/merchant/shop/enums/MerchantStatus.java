package team1.merchant.shop.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

import java.util.EnumSet;
import java.util.Set;

/**
 * 商家六态与状态机（表 13、2.4.1 表 5）。
 *
 * <pre>
 * WAIT_AUDIT ──通过──▶ RESTING ──开始营业──▶ OPEN ⇄ PAUSED
 *      │                   ▲                  │
 *      └──驳回──▶ REJECTED │                  └──结束营业──▶ RESTING
 *                  │       │
 *                  └─重提─▶ WAIT_AUDIT
 * 任意（OPEN/RESTING/PAUSED）──停用──▶ DISABLED ──恢复──▶ RESTING
 * </pre>
 */
public enum MerchantStatus {

    /** 待审核：已提交资料，不能接单，不出现在用户端。 */
    WAIT_AUDIT,

    /** 已驳回：等待修改后重新提交。 */
    REJECTED,

    /** 休息中：可见但置灰，不能接单。 */
    RESTING,

    /** 营业中：可见，可接新单。 */
    OPEN,

    /** 暂停接单：可见，只停止新单，已接订单正常处理。 */
    PAUSED,

    /** 被停用：平台处罚，不出现在任何列表与搜索中。 */
    DISABLED;

    private static final Set<MerchantStatus> STOPPABLE = EnumSet.of(OPEN, RESTING, PAUSED);

    /**
     * 是否允许从当前状态流转到目标状态。
     */
    public boolean canTransitionTo(MerchantStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case WAIT_AUDIT -> target == RESTING || target == REJECTED;
            case REJECTED -> target == WAIT_AUDIT;
            case RESTING -> target == OPEN || target == DISABLED;
            case OPEN -> target == RESTING || target == PAUSED || target == DISABLED;
            case PAUSED -> target == OPEN || target == DISABLED;
            case DISABLED -> target == RESTING;
        };
    }

    /**
     * 校验流转，不在转移表内抛 30008。
     */
    public void checkTransitionTo(MerchantStatus target) {
        if (!canTransitionTo(target)) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL,
                    "商家状态不允许从 " + this + " 变更为 " + target);
        }
    }

    public boolean isStoppable() {
        return STOPPABLE.contains(this);
    }

    /**
     * 用户端是否可见（BR-01、BR-03：未过审与被停用都不可见）。
     */
    public boolean isVisibleToUser() {
        return this == RESTING || this == OPEN || this == PAUSED;
    }

    public static MerchantStatus of(String value) {
        if (value == null) {
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND);
        }
        try {
            return MerchantStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND);
        }
    }
}
