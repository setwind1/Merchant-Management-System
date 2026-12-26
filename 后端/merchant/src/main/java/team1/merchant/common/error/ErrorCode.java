package team1.merchant.common.error;

/**
 * 全局错误码（见《后端总体设计文档》8.3）。
 *
 * <p>约定：</p>
 * <ul>
 *   <li>错误码集中在枚举里定义，业务代码里不允许写魔法数字；</li>
 *   <li>同一错误码在不同接口的含义必须一致；</li>
 *   <li>默认 HTTP 状态码为 200（业务失败），仅认证/授权/系统异常使用 401/403/500。</li>
 * </ul>
 */
public enum ErrorCode {

    // ===================== 10xxx 通用 =====================
    PARAM_INVALID(10001, "参数校验失败"),
    UNAUTHORIZED(10002, "未登录或令牌已失效", 401),
    FORBIDDEN(10003, "无权限访问", 403),
    DUPLICATE_SUBMIT(10004, "请勿重复提交"),
    NOT_FOUND(10005, "资源不存在"),
    TOO_FREQUENT(10006, "操作过于频繁，请稍后再试"),
    FILE_TYPE_UNSUPPORTED(10007, "文件类型不支持"),
    SYSTEM_BUSY(10008, "系统繁忙，请稍后再试", 500),

    // ===================== 20xxx 账号 =====================
    ACCOUNT_NOT_FOUND(20001, "账号不存在"),
    ACCOUNT_BANNED(20002, "账号已被封禁"),
    PHONE_BOUND_OTHER(20003, "该手机号已绑定其他账号"),
    SMS_CODE_INVALID(20004, "验证码错误或已过期"),
    PHONE_NOT_BOUND(20005, "请先绑定手机号"),
    WX_LOGIN_FAILED(20006, "微信登录失败，请稍后重试"),
    ROLE_NOT_AVAILABLE(20007, "该身份不可用"),
    ACCOUNT_STATUS_ILLEGAL(20008, "账号当前状态不允许该操作"),

    // ===================== 30xxx 商家 =====================
    MERCHANT_NOT_FOUND(30001, "商家不存在"),
    MERCHANT_NOT_APPROVED(30002, "商家尚未通过审核"),
    MERCHANT_RESTING(30003, "商家已休息，暂时无法下单"),
    MERCHANT_PAUSED(30004, "商家已暂停接单"),
    MERCHANT_DISABLED(30005, "商家已被停用"),
    LOCATION_TOO_FREQUENT(30006, "位置更新过于频繁，请稍后再试"),
    QRCODE_INVALID(30007, "二维码已失效"),
    MERCHANT_STATUS_ILLEGAL(30008, "当前商家状态不允许该操作"),
    MERCHANT_STATUS_CHANGED(30009, "商家状态已变化，请刷新后重试"),
    MERCHANT_LOCATION_REQUIRED(30010, "请先确认摊位位置再开始营业"),
    SCAN_OUT_OF_RANGE(30011, "请到摊位附近扫码，或按普通线上单下单"),

    // ===================== 40xxx 订单 =====================
    ORDER_NOT_FOUND(40001, "订单不存在"),
    ORDER_STATUS_CHANGED(40002, "订单状态已变化，请刷新后重试"),
    PRODUCT_SOLD_OUT(40003, "该商品今日已售空"),
    OPTION_SHORTAGE(40004, "所选选项今日缺料，请重新选择"),
    ORDER_LIMIT_EXCEEDED(40005, "在该商家的未完成订单已达上限，请先取餐或取消后再下单"),
    NEED_CONFIRM(40006, "存在未完成订单，请确认后继续下单"),
    PICKUP_NO_DUPLICATE(40007, "取餐号重复，请重试"),
    ORDER_STATUS_ILLEGAL(40008, "当前状态不可执行该操作"),
    PRODUCT_NOT_FOUND(40009, "商品不存在"),
    CATEGORY_NOT_FOUND(40010, "分类不存在"),
    CATEGORY_NOT_EMPTY(40011, "该分类下还有商品，请先移出后再删除"),
    OPTION_CONFIG_INVALID(40012, "选项组配置不合法"),
    SHORTAGE_NOT_FOUND(40013, "缺料申请不存在"),

    // ===================== 50xxx 投诉 =====================
    COMPLAINT_NOT_FOUND(50001, "投诉不存在"),
    COMPLAINT_STATUS_ILLEGAL(50002, "当前状态不允许该操作"),
    COMPLAINT_REOPEN_LIMIT(50003, "已重开过一次，不能再次重开"),
    COMPLAINT_APPEAL_LIMIT(50004, "已申诉过一次或已超过申诉期限"),

    // ===================== 60xxx 内容 / 巡检 =====================
    TASK_CLOSED(60001, "任务已关闭"),
    TASK_DEADLINE_PASSED(60002, "已过截止时间"),
    INSPECTION_PLAN_EXISTS(60003, "该商家当日已有巡检计划"),
    RECTIFICATION_NOT_SUBMITTED(60004, "整改材料尚未提交"),
    TASK_REVIEW_NOT_ALLOWED(60005, "当前提交不可审核"),
    INSPECTION_PLAN_NOT_EXECUTABLE(60006, "当前巡检计划状态不允许提交巡检记录"),
    INSPECTION_RECORD_EXISTS(60007, "该巡检计划已有巡检记录"),
    TASK_SUBMIT_NOT_ALLOWED(60008, "任务接收记录当前状态不允许提交"),

    // ===================== 70xxx 管理端 =====================
    MODULE_PERMISSION_DENIED(70001, "模块权限不足", 403),
    ADMIN_LOCKED(70002, "管理员账号已锁定，请稍后再试"),
    REASON_REQUIRED(70003, "该操作需要填写操作理由"),
    ADMIN_LOGIN_FAILED(70004, "账号或密码错误"),
    ADMIN_DISABLED(70005, "管理员账号已停用"),
    CAPTCHA_INVALID(70006, "验证码错误或已过期"),
    OLD_PASSWORD_INCORRECT(70007, "原密码不正确"),
    ADMIN_ACCOUNT_OPERATION_ILLEGAL(70008, "当前管理员操作不允许"),
    ADMIN_USERNAME_EXISTS(70009, "管理员账号已存在");

    private final int code;
    private final String message;
    private final int httpStatus;

    ErrorCode(int code, String message) {
        this(code, message, 200);
    }

    ErrorCode(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
