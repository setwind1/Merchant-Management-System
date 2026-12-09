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
 * <p>管理端接口在 admin 模块（第 4 步），本 DTO 供 shop 的审核服务使用。</p>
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
     * @param itemGroup SUBJECT / BUSINESS / QUALIFICATION / LOCATION
     * @param itemCode  资料项编码
     * @param itemName  资料项名称
     * @param result    PASS / REJECT
     * @param opinion   REJECT 时必填，直接展示给商家
     * @param sortNo    展示顺序
     */
    public record AuditItem(
            @NotBlank(message = "资料组不能为空")
            String itemGroup,

            @NotBlank(message = "资料项编码不能为空")
            String itemCode,

            @NotBlank(message = "资料项名称不能为空")
            String itemName,

            @NotNull(message = "审核结论不能为空")
            String result,

            @Size(max = 500, message = "审核意见过长")
            String opinion,

            Integer sortNo
    ) {
    }
}
