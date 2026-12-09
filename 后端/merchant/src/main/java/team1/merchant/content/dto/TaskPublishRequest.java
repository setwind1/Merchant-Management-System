package team1.merchant.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 下发任务（5.4.2）。
 *
 * @param materialType TEXT / IMAGE / FILE，多个用逗号分隔
 * @param scopeType    ALL / MERCHANT / CATEGORY
 */
public record TaskPublishRequest(

        @NotBlank(message = "标题不能为空")
        @Size(max = 100, message = "标题最长 100 字")
        String title,

        @NotBlank(message = "要求说明不能为空")
        String requirement,

        @NotBlank(message = "材料类型不能为空")
        String materialType,

        @NotBlank(message = "接收范围不能为空")
        String scopeType,

        List<String> scopeValue,

        @NotNull(message = "截止时间不能为空")
        LocalDateTime deadline
) {
}
