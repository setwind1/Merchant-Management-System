package team1.merchant.admin.dto;

import team1.merchant.inspection.dto.AdminInspectionRecordRow;
import team1.merchant.inspection.dto.InspectionRecordView;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端巡检记录视图：业务行 + 商家名称 + 巡检人姓名。
 */
public record AdminInspectionRecordView(
        Long id,
        Long planId,
        Long merchantId,
        String shopName,
        Long inspectorId,
        String inspectorName,
        LocalDateTime inspectTime,
        String result,
        BigDecimal score,
        String remark,
        List<InspectionRecordView.ItemView> items
) {

    public static AdminInspectionRecordView of(AdminInspectionRecordRow row, String shopName, String inspectorName) {
        return new AdminInspectionRecordView(row.id(), row.planId(), row.merchantId(), shopName,
                row.inspectorId(), inspectorName, row.inspectTime(), row.result(), row.score(),
                row.remark(), row.items());
    }
}
