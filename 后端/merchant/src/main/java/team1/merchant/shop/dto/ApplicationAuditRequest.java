package team1.merchant.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 逐项审核请求（5.2.2、BR-30）。
 *
 * <p>以资料项配置为准：{@code itemId} 必填，后端据此派生 itemGroup / itemCode / itemName / sortNo。
 * 为兼容旧前端，itemGroup / itemCode / itemName 仍可传但会被忽略。</p>
 *
 * <p>驳回时 overallOpinion 必须留空，由后端自动汇总所有不通过项的意见（规格 5.2.2）；
 * 全部通过时 overallOpinion 可选，作为审核通过备注保存。</p>
 */
public record ApplicationAuditRequest(

        @NotEmpty(message = "必须逐项给出审核结论")
        List<@Valid AuditItem> items,

        @Size(max = 1000, message = "总体意见过长")
        String overallOpinion
) {

    /**
     * 单个资料项的结论。
     *
     * @param itemId  资料项定义 ID（application_item.id），必填
     * @param result  PASS / REJECT
     * @param opinion REJECT 时必填，直接展示给商家
     */
    public record AuditItem(
            @NotNull(message = "资料项 ID 不能为空")
            Long itemId,

            @NotBlank(message = "审核结论不能为空")
            String result,

            @Size(max = 500, message = "审核意见过长")
            String opinion,

            // 以下为兼容旧客户端保留，后端不信任、不使用
            String itemGroup,
            String itemCode,
            String itemName,
            Integer sortNo
    ) {
    }
}
