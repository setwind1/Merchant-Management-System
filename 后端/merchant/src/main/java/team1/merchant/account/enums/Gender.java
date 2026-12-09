package team1.merchant.account.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 性别（表 9：默认“保密”，可修改）。
 */
public enum Gender {

    UNKNOWN,
    MALE,
    FEMALE;

    public static Gender of(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        try {
            return Gender.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "性别取值不正确");
        }
    }
}
