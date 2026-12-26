package team1.merchant.inspection.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端巡检记录视图（不修改商家端共用的 InspectionRecordView）。
 *
 * <p>照片、商家名称、巡检人姓名由 admin 层聚合补全。</p>
 */
public record AdminInspectionRecordRow(
        Long id,
        Long planId,
        Long merchantId,
        Long inspectorId,
        LocalDateTime inspectTime,
        String result,
        BigDecimal score,
        String remark,
        List<InspectionRecordView.ItemView> items
) {
}
