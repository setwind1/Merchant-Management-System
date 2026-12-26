package team1.merchant.content.enums;

/**
 * 内容模块常量（4.8、5.4、BR-29）。
 */
public final class ContentConstants {

    private ContentConstants() {
    }

    // ===================== 公告状态 =====================
    public static final String ANN_DRAFT = "DRAFT";
    public static final String ANN_SCHEDULED = "SCHEDULED";
    public static final String ANN_PUBLISHED = "PUBLISHED";
    public static final String ANN_WITHDRAWN = "WITHDRAWN";

    // ===================== 任务状态（管理侧） =====================
    public static final String TASK_DRAFT = "DRAFT";
    public static final String TASK_PUBLISHED = "PUBLISHED";
    public static final String TASK_CLOSED = "CLOSED";

    // ===================== 接收范围 =====================
    public static final String SCOPE_ALL = "ALL";
    public static final String SCOPE_MERCHANT = "MERCHANT";
    public static final String SCOPE_CATEGORY = "CATEGORY";

    // ===================== 任务接收状态 =====================
    public static final String RECEIVER_WAIT = "WAIT_SUBMIT";
    public static final String RECEIVER_SUBMITTED = "SUBMITTED";
    public static final String RECEIVER_APPROVED = "APPROVED";
    public static final String RECEIVER_REJECTED = "REJECTED";

    // ===================== 审核结论 =====================
    public static final String REVIEW_PASS = "PASS";
    public static final String REVIEW_REJECT = "REJECT";

    // ===================== 发布时间类型 =====================
    public static final String PUBLISH_NOW = "NOW";
    public static final String PUBLISH_SCHEDULED = "SCHEDULED";

    // ===================== 任务材料类型 =====================
    public static final String MATERIAL_TEXT = "TEXT";
    public static final String MATERIAL_IMAGE = "IMAGE";
    public static final String MATERIAL_FILE = "FILE";
}
