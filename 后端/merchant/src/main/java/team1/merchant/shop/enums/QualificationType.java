package team1.merchant.shop.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 资质类型（表 12 资质材料）。
 */
public enum QualificationType {

    ID_CARD_FRONT,
    ID_CARD_BACK,
    HEALTH_CERT,
    FOOD_LICENSE,
    SMALL_STALL_FILING;

    public static QualificationType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "资质类型不能为空");
        }
        try {
            return QualificationType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不支持的资质类型: " + value);
        }
    }
}
