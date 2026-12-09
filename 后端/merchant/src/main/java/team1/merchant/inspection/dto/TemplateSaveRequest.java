package team1.merchant.inspection.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 保存巡检模板（5.5.1）。
 *
 * <p>整组覆盖巡检项：先逻辑删除原有条目，再按本次请求重建。</p>
 */
public record TemplateSaveRequest(

        @NotBlank(message = "模板名称不能为空")
        @Size(max = 50, message = "模板名称最长 50 字")
        String name,

        @Size(max = 255, message = "说明最长 255 字")
        String remark,

        @Valid
        List<Item> items
) {

    public record Item(
            @NotBlank(message = "巡检项名称不能为空")
            @Size(max = 50, message = "巡检项名称最长 50 字")
            String itemName,

            @Size(max = 255, message = "检查标准最长 255 字")
            String standard,

            Integer sortNo
    ) {
    }
}
