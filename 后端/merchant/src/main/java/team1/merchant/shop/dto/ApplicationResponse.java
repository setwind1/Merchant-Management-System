package team1.merchant.shop.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 入驻审核状态视图（4.1.3：当前状态、审核记录、逐项结果）。
 *
 * @param merchantId   商家 ID
 * @param merchantStatus 商家六态（WAIT_AUDIT / REJECTED / RESTING / ...）
 * @param applicationId 当前申请版本 ID
 * @param submitVersion 版本号
 * @param status        本次提交状态
 * @param submitTime    提交时间
 * @param auditTime     审核时间
 * @param auditOpinion  总体意见
 * @param items         逐项结果
 */
public record ApplicationResponse(
        Long merchantId,
        String merchantStatus,
        Long applicationId,
        Integer submitVersion,
        String status,
        LocalDateTime submitTime,
        LocalDateTime auditTime,
        String auditOpinion,
        List<AuditItemView> items
) {

    /**
     * 逐项审核结果视图。
     *
     * @param itemGroup SUBJECT / BUSINESS / QUALIFICATION / LOCATION
     * @param itemCode  资料项编码
     * @param itemName  资料项名称（快照）
     * @param result    PASS / REJECT
     * @param opinion   审核意见，REJECT 时非空
     */
    public record AuditItemView(
            String itemGroup,
            String itemCode,
            String itemName,
            String result,
            String opinion
    ) {
    }
}
