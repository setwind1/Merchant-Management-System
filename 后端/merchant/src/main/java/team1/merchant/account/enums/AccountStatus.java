package team1.merchant.account.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 账号状态（3.1.3、5.7.2）。
 */
public enum AccountStatus {

    /** 正常。 */
    NORMAL,

    /** 封禁：无法登录与下单，进行中的订单仍由商家处理完毕。 */
    BANNED,

    /** 已注销（软删除）：不可登录，历史订单与投诉保留。 */
    CLOSED;

    public static AccountStatus of(String value) {
        if (value == null) {
            return NORMAL;
        }
        try {
            return AccountStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }
}
