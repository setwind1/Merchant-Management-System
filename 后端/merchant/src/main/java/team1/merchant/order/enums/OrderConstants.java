package team1.merchant.order.enums;

/**
 * 订单模块的枚举字符串常量。
 *
 * <p>这些值在库里是 {@code varchar} 且只在订单域内使用，单独建枚举类收益不大，
 * 这里集中定义避免魔法字符串（8.3 的同一思路）。</p>
 */
public final class OrderConstants {

    private OrderConstants() {
    }

    // ===================== 订单类型 =====================
    public static final String TYPE_ONLINE = "ONLINE";
    public static final String TYPE_INSTORE = "INSTORE";

    // ===================== 明细状态 =====================
    public static final String ITEM_NORMAL = "NORMAL";
    public static final String ITEM_REPLACED = "REPLACED";
    public static final String ITEM_REMOVED = "REMOVED";

    // ===================== 明细选项状态 =====================
    public static final String OPTION_NORMAL = "NORMAL";
    public static final String OPTION_REMOVED = "REMOVED";
    public static final String OPTION_REPLACED = "REPLACED";

    // ===================== 取消发起方与类型 =====================
    public static final String SIDE_USER = "USER";
    public static final String SIDE_MERCHANT = "MERCHANT";
    public static final String SIDE_SYSTEM = "SYSTEM";

    public static final String CANCEL_USER = "USER_CANCEL";
    public static final String CANCEL_MERCHANT_REJECT = "MERCHANT_REJECT";
    public static final String CANCEL_TIMEOUT_UNACCEPTED = "TIMEOUT_UNACCEPTED";
    public static final String CANCEL_MERCHANT_AGREE = "MERCHANT_AGREE";
    public static final String CANCEL_SHORTAGE_USER = "SHORTAGE_USER_CANCEL";
    public static final String CANCEL_SHORTAGE_TIMEOUT = "SHORTAGE_TIMEOUT";

    // ===================== 取消申请 =====================
    public static final String APPLY_NONE = "NONE";
    public static final String APPLY_PENDING = "PENDING";
    public static final String APPLY_AGREED = "AGREED";
    public static final String APPLY_REFUSED = "REFUSED";

    // ===================== 缺料 =====================
    public static final String SHORTAGE_WAIT = "WAIT_USER";
    public static final String SHORTAGE_ACCEPTED = "ACCEPTED";
    public static final String SHORTAGE_CANCELLED = "CANCELLED";
    public static final String SHORTAGE_TIMEOUT = "TIMEOUT";

    public static final String HANDLE_REPLACE = "REPLACE";
    public static final String HANDLE_REMOVE = "REMOVE";
    public static final String HANDLE_SUGGEST_CANCEL = "SUGGEST_CANCEL";

    public static final String CHOICE_ACCEPT = "ACCEPT";
    public static final String CHOICE_CANCEL = "CANCEL";
    public static final String CHOICE_CHANGE_PRODUCT = "CHANGE_PRODUCT";

    // ===================== 操作日志 =====================
    public static final String OPERATOR_USER = "USER";
    public static final String OPERATOR_MERCHANT = "MERCHANT";
    public static final String OPERATOR_SYSTEM = "SYSTEM";

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_ACCEPT = "ACCEPT";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_MAKE_DONE = "MAKE_DONE";
    public static final String ACTION_PICKUP = "PICKUP";
    public static final String ACTION_CANCEL_APPLY = "CANCEL_APPLY";
    public static final String ACTION_CANCEL_AGREE = "CANCEL_AGREE";
    public static final String ACTION_CANCEL_REFUSE = "CANCEL_REFUSE";
    public static final String ACTION_USER_CANCEL = "USER_CANCEL";
    public static final String ACTION_SHORTAGE_INIT = "SHORTAGE_INIT";
    public static final String ACTION_SHORTAGE_CONFIRM = "SHORTAGE_CONFIRM";
    public static final String ACTION_SHORTAGE_CANCEL = "SHORTAGE_CANCEL";
    public static final String ACTION_TIMEOUT_CANCEL = "TIMEOUT_CANCEL";
    public static final String ACTION_AUTO_COMPLETE = "AUTO_COMPLETE";

    // ===================== 变更记录 =====================
    public static final String CHANGE_SHORTAGE_ACCEPT = "SHORTAGE_ACCEPT";
    public static final String CHANGE_SHORTAGE_CANCEL = "SHORTAGE_CANCEL";
    public static final String CHANGE_PRODUCT = "CHANGE_PRODUCT";
}
