package team1.merchant.inspection.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 商家提交整改材料（5.5.4）。
 */
public record RectificationSubmitRequest(

        @NotBlank(message = "整改说明不能为空")
        @Size(max = 1000, message = "整改说明最长 1000 字")
        String content,

        List<Long> fileIds
) {
}
