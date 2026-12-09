package team1.merchant.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * 选项组整组保存请求（4.4.3 表 15）。
 *
 * <p>整组覆盖：先逻辑删除该商品原有的组与选项，再按本次请求重建。
 * 历史订单只依赖 {@code order_item_option} 的快照，不依赖这些行。</p>
 */
public record OptionGroupSaveRequest(

        @Valid
        List<GroupItem> groups
) {

    /**
     * 单个选项组。
     *
     * @param groupType SINGLE / MULTI
     * @param required  是否必选
     * @param minSelect 最少选几项（仅多选组）
     * @param maxSelect 最多选几项（0 表示不限）
     */
    public record GroupItem(

            @NotBlank(message = "选项组名称不能为空")
            @Size(max = 30, message = "选项组名称最长 30 字")
            String name,

            @NotBlank(message = "选项组类型不能为空")
            String groupType,

            Boolean required,

            Integer minSelect,

            Integer maxSelect,

            Integer sortNo,

            @Valid
            List<OptionItem> options
    ) {
    }

    /**
     * 单个选项。
     */
    public record OptionItem(

            @NotBlank(message = "选项名称不能为空")
            @Size(max = 30, message = "选项名称最长 30 字")
            String name,

            @NotNull(message = "选项加价不能为空")
            @DecimalMin(value = "0.00", message = "选项加价不能为负")
            BigDecimal addPrice,

            Integer sortNo,

            Boolean enabled
    ) {
    }
}
