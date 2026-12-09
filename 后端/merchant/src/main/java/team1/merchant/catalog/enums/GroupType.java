package team1.merchant.catalog.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 选项组类型（表 15）：单选或多选。
 */
public enum GroupType {

    SINGLE,
    MULTI;

    public static GroupType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "选项组类型不能为空");
        }
        try {
            return GroupType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "选项组类型只能是 SINGLE 或 MULTI");
        }
    }
}
