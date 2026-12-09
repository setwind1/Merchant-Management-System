package team1.merchant.complaint.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员处理投诉（5.6.3、表 18）。
 *
 * @param responsibility MERCHANT / USER / BOTH / UNKNOWN
 * @param measure        NONE / WARNING / RECTIFY / DISABLE
 * @param handleOpinion  处理说明，对用户可见
 */
public record ComplaintHandleRequest(

        @NotBlank(message = "责任认定不能为空")
        String responsibility,

        @NotBlank(message = "处理措施不能为空")
        String measure,

        @NotBlank(message = "处理说明不能为空")
        @Size(max = 1000, message = "处理说明最长 1000 字")
        String handleOpinion
) {
}
