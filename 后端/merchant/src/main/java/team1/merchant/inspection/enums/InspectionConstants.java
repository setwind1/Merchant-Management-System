package team1.merchant.inspection.enums;

/**
 * 巡检与整改常量（5.5、表 7）。
 */
public final class InspectionConstants {

    private InspectionConstants() {
    }

    // ===================== 计划状态 =====================
    public static final String PLAN_WAIT = "WAIT_EXEC";
    public static final String PLAN_EXECUTED = "EXECUTED";
    public static final String PLAN_RECTIFYING = "RECTIFYING";
    public static final String PLAN_CLOSED = "CLOSED";

    // ===================== 巡检结论 =====================
    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_NA = "NA";

    // ===================== 整改状态 =====================
    public static final String RECT_WAIT_SUBMIT = "WAIT_SUBMIT";
    public static final String RECT_WAIT_REVIEW = "WAIT_REVIEW";
    public static final String RECT_CLOSED = "CLOSED";

    // ===================== 整改来源 =====================
    public static final String SOURCE_INSPECTION = "INSPECTION";
    public static final String SOURCE_COMPLAINT = "COMPLAINT";
    public static final String SOURCE_WARNING = "WARNING";

    // ===================== 复核结论 =====================
    public static final String REVIEW_PASS = "PASS";
    public static final String REVIEW_REJECT = "REJECT";

    /** 默认整改期限（天）。 */
    public static final int RECTIFY_DAYS = 7;
}
