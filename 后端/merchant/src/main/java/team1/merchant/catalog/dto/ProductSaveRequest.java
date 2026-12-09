package team1.merchant.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 商品新增/修改请求（表 14）。
 */
public record ProductSaveRequest(

        @NotBlank(message = "商品名称不能为空")
        @Size(max = 64, message = "商品名称最长 64 字")
        String name,

        @Size(max = 500, message = "图片地址过长")
        String imageUrl,

        @Size(max = 500, message = "描述最长 500 字")
        String description,

        @NotNull(message = "基础价格不能为空")
        @DecimalMin(value = "0.00", message = "基础价格不能为负")
        BigDecimal basePrice,

        @Min(value = 1, message = "制作时长至少 1 分钟")
        @Max(value = 240, message = "制作时长过大")
        Integer makeMinutes,

        @NotNull(message = "所属分类不能为空")
        Long categoryId,

        Integer sortNo,

        Boolean onShelf
) {
}
