package team1.merchant.notify.enums;

/**
 * 通知模块常量（6.1 表 21、表 23）。
 */
public final class NotifyConstants {

    private NotifyConstants() {
    }

    // ===================== 站内消息类型 =====================
    public static final String MSG_ORDER_STATUS = "ORDER_STATUS";
    public static final String MSG_SHORTAGE = "SHORTAGE";
    public static final String MSG_AUDIT_RESULT = "AUDIT_RESULT";
    public static final String MSG_ANNOUNCEMENT = "ANNOUNCEMENT";
    public static final String MSG_TASK = "TASK";
    public static final String MSG_TASK_OVERDUE = "TASK_OVERDUE";
    public static final String MSG_INSPECTION = "INSPECTION";
    public static final String MSG_COMPLAINT = "COMPLAINT";
    public static final String MSG_ACCOUNT_STATUS = "ACCOUNT_STATUS";
    public static final String MSG_QUALIFICATION = "QUALIFICATION";

    // ===================== 关联对象类型 =====================
    public static final String BIZ_ORDER = "ORDER";
    public static final String BIZ_MERCHANT = "MERCHANT";
    public static final String BIZ_ANNOUNCEMENT = "ANNOUNCEMENT";
    public static final String BIZ_TASK = "TASK";
    public static final String BIZ_COMPLAINT = "COMPLAINT";
    public static final String BIZ_INSPECTION = "INSPECTION";

    // ===================== 订阅消息发送状态 =====================
    public static final String SEND_WAIT = "WAIT";
    public static final String SEND_SENT = "SENT";
    public static final String SEND_FAILED = "FAILED";

    // ===================== 订阅消息模板类型 =====================
    public static final String TEMPLATE_ORDER_ACCEPT = "ORDER_ACCEPT";
    public static final String TEMPLATE_ORDER_DONE = "ORDER_DONE";
    public static final String TEMPLATE_ORDER_PICKUP = "ORDER_PICKUP";
    public static final String TEMPLATE_ORDER_CANCEL = "ORDER_CANCEL";
    public static final String TEMPLATE_SHORTAGE = "SHORTAGE";
    public static final String TEMPLATE_COMPLAINT_RESULT = "COMPLAINT_RESULT";
}
