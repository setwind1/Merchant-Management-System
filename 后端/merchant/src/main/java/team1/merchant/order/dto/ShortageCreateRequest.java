package team1.merchant.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 商家发起缺料（4.6.4）。
 *
 * @param handleType 订单级处理方式：REPLACE / REMOVE / SUGGEST_CANCEL
 * @param remark     说明
 * @param items      被标记缺料的选项明细
 */
public record ShortageCreateRequest(

        @NotBlank(message = "处理方式不能为空")
        String handleType,

        @Size(max = 255, message = "说明过长")
        String remark,

        @Valid
        List<Item> items
) {

    /**
     * 单条缺料明细。
     *
     * @param orderItemId     订单明细 ID
     * @param orderOptionId   订单明细选项 ID（被标记缺料的那一项）
     * @param handleType      REPLACE / REMOVE
     * @param replaceOptionId 替换目标选项 ID（handleType=REPLACE 时必填）
     */
    public record Item(

            @NotNull(message = "订单明细不能为空")
            Long orderItemId,

            @NotNull(message = "缺料选项不能为空")
            Long orderOptionId,

            @NotBlank(message = "明细处理方式不能为空")
            String handleType,

            Long replaceOptionId
    ) {
    }
}
