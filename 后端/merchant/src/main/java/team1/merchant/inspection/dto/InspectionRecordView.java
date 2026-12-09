package team1.merchant.inspection.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 巡检记录视图（商家端查看历史巡检）。
 */
public record InspectionRecordView(
        Long id,
        Long planId,
        Long merchantId,
        LocalDateTime inspectTime,
        String result,
        BigDecimal score,
        String remark,
        List<ItemView> items
) {

    public record ItemView(
            String itemName,
            String result,
            String problemDesc,
            List<String> photoIds
    ) {
    }
}
