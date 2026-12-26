package team1.merchant.admin.dto;

import team1.merchant.inspection.dto.AdminRectificationDetail;
import team1.merchant.inspection.dto.RectificationView;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端整改详情视图：全部提交记录 + 商家名称。
 */
public record AdminRectificationDetailView(
        Long id,
        Long merchantId,
        String shopName,
        String sourceType,
        Long sourceId,
        String problemDesc,
        String requirement,
        LocalDateTime deadline,
        String status,
        int submitCount,
        int rejectCount,
        LocalDateTime lastSubmitTime,
        List<RectificationView.SubmissionView> submissions
) {

    public static AdminRectificationDetailView of(AdminRectificationDetail detail, String shopName) {
        return new AdminRectificationDetailView(detail.id(), detail.merchantId(), shopName,
                detail.sourceType(), detail.sourceId(), detail.problemDesc(), detail.requirement(),
                detail.deadline(), detail.status(), detail.submitCount(), detail.rejectCount(),
                detail.lastSubmitTime(), detail.submissions());
    }
}
