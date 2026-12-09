package team1.merchant.inspection.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/**
 * 提交巡检记录（5.5.3：逐项结论、问题描述、照片、总体结论与评分）。
 */
public record RecordSubmitRequest(

        Long planId,

        @NotNull(message = "商家不能为空")
        Long merchantId,

        BigDecimal score,

        String remark,

        @NotEmpty(message = "巡检项不能为空")
        @Valid
        List<Item> items
) {

    public record Item(
            Long templateItemId,

            @NotNull(message = "巡检项名称不能为空")
            String itemName,

            @NotNull(message = "巡检结论不能为空")
            String result,

            String problemDesc,

            List<Long> photoIds,

            Integer sortNo
    ) {
    }
}
