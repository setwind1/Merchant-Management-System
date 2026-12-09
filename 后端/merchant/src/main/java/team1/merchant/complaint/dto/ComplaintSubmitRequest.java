package team1.merchant.complaint.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 提交投诉（3.8.2）。
 *
 * @param source       入口：ORDER / MERCHANT / FEEDBACK
 * @param type         类型
 * @param merchantId   关联商家（意见反馈可为空）
 * @param orderId      关联订单（可选）
 * @param content      问题描述，10–500 字
 * @param images       图片 ID，最多 3 张
 * @param contactPhone 联系方式（仅管理员可见）
 */
public record ComplaintSubmitRequest(

        @NotBlank(message = "投诉入口不能为空")
        String source,

        @NotBlank(message = "投诉类型不能为空")
        String type,

        Long merchantId,

        Long orderId,

        @NotBlank(message = "问题描述不能为空")
        @Size(min = 10, max = 500, message = "问题描述需 10–500 字")
        String content,

        @Size(max = 3, message = "最多上传 3 张图片")
        List<Long> images,

        @Size(max = 20, message = "联系方式过长")
        String contactPhone
) {
}
