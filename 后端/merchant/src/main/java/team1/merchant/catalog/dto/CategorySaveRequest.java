package team1.merchant.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 分类新增/修改请求（4.4.1）。
 */
public record CategorySaveRequest(

        @NotBlank(message = "分类名称不能为空")
        @Size(max = 30, message = "分类名称最长 30 字")
        String name,

        Integer sortNo
) {
}
