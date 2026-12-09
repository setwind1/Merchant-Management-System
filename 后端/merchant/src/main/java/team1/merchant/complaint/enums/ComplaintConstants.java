package team1.merchant.complaint.enums;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 投诉常量与时限（表 17、表 18、5.6）。
 */
public final class ComplaintConstants {

    private ComplaintConstants() {
    }

    // ===================== 状态 =====================
    public static final String WAIT_ACCEPT = "WAIT_ACCEPT";
    public static final String PROCESSING = "PROCESSING";
    public static final String WAIT_CONFIRM = "WAIT_CONFIRM";
    public static final String CLOSED = "CLOSED";

    // ===================== 入口 =====================
    public static final String SOURCE_ORDER = "ORDER";
    public static final String SOURCE_MERCHANT = "MERCHANT";
    public static final String SOURCE_FEEDBACK = "FEEDBACK";

    // ===================== 类型 =====================
    public static final String TYPE_FOOD_QUALITY = "FOOD_QUALITY";
    public static final String TYPE_MISSING_ITEM = "MISSING_ITEM";
    public static final String TYPE_SERVICE = "SERVICE";
    public static final String TYPE_FAKE_LOCATION = "FAKE_LOCATION";
    public static final String TYPE_HYGIENE = "HYGIENE";
    public static final String TYPE_OTHER = "OTHER";

    // ===================== 责任认定 =====================
    public static final String RESP_MERCHANT = "MERCHANT";
    public static final String RESP_USER = "USER";
    public static final String RESP_BOTH = "BOTH";
    public static final String RESP_UNKNOWN = "UNKNOWN";

    // ===================== 处理措施 =====================
    public static final String MEASURE_NONE = "NONE";
    public static final String MEASURE_WARNING = "WARNING";
    public static final String MEASURE_RECTIFY = "RECTIFY";
    public static final String MEASURE_DISABLE = "DISABLE";

    // ===================== 关闭方式 =====================
    public static final String CLOSE_USER_CONFIRM = "USER_CONFIRM";
    public static final String CLOSE_AUTO = "AUTO_CLOSE";
    public static final String CLOSE_USER_WITHDRAW = "USER_WITHDRAW";
    public static final String CLOSE_ADMIN = "ADMIN_CLOSE";

    // ===================== 处理流水动作 =====================
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_ACCEPT = "ACCEPT";
    public static final String ACTION_HANDLE = "HANDLE";
    public static final String ACTION_RESULT = "RESULT";
    public static final String ACTION_USER_CONFIRM = "USER_CONFIRM";
    public static final String ACTION_USER_REOPEN = "USER_REOPEN";
    public static final String ACTION_USER_WITHDRAW = "USER_WITHDRAW";
    public static final String ACTION_MERCHANT_APPEAL = "MERCHANT_APPEAL";
    public static final String ACTION_APPEAL_REVIEW = "APPEAL_REVIEW";
    public static final String ACTION_AUTO_CLOSE = "AUTO_CLOSE";

    // ===================== 操作方 =====================
    public static final String OPERATOR_ADMIN = "ADMIN";
    public static final String OPERATOR_USER = "USER";
    public static final String OPERATOR_MERCHANT = "MERCHANT";
    public static final String OPERATOR_SYSTEM = "SYSTEM";

    /** 用户重开上限（BR-37）。 */
    public static final int MAX_REOPEN = 1;
    /** 商家申诉上限（BR-38）。 */
    public static final int MAX_APPEAL = 1;
    /** 申诉期限（天）。 */
    public static final int APPEAL_DAYS = 7;
    /** 待用户确认的自动关闭期限（天）。 */
    public static final int AUTO_CLOSE_DAYS = 7;
    /** 要求商家说明的回复期限（小时）。 */
    public static final int MERCHANT_REPLY_HOURS = 24;

    /**
     * 受理时限（小时），按表 17。
     */
    public static int acceptHours(String type) {
        return switch (normalizeType(type)) {
            case TYPE_FAKE_LOCATION, TYPE_HYGIENE -> 12;
            case TYPE_OTHER -> 48;
            default -> 24;
        };
    }

    /**
     * 处理时限（小时），按表 17。
     */
    public static int handleHours(String type) {
        return switch (normalizeType(type)) {
            case TYPE_MISSING_ITEM -> 24;
            case TYPE_FAKE_LOCATION -> 24;
            case TYPE_FOOD_QUALITY, TYPE_SERVICE, TYPE_HYGIENE -> 48;
            default -> 72;
        };
    }

    public static String normalizeType(String type) {
        if (type == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投诉类型不能为空");
        }
        String value = type.trim().toUpperCase();
        return switch (value) {
            case TYPE_FOOD_QUALITY, TYPE_MISSING_ITEM, TYPE_SERVICE,
                 TYPE_FAKE_LOCATION, TYPE_HYGIENE, TYPE_OTHER -> value;
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "不支持的投诉类型: " + type);
        };
    }
}
