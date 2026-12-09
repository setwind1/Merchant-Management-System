package team1.merchant.shop.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 位置更新请求（4.3.3）。
 *
 * <p>{@code stallMark} 是摊位明显标识，例如“红色遮阳棚，近地铁口”，
 * 流动经营时用户靠它找到摊位。</p>
 */
public record UpdateLocationRequest(

        @NotNull(message = "经度不能为空")
        @DecimalMin(value = "-180.0", message = "经度不合法")
        @DecimalMax(value = "180.0", message = "经度不合法")
        BigDecimal lng,

        @NotNull(message = "纬度不能为空")
        @DecimalMin(value = "-90.0", message = "纬度不合法")
        @DecimalMax(value = "90.0", message = "纬度不合法")
        BigDecimal lat,

        @Size(max = 255, message = "地址文本过长")
        String address,

        @Size(max = 100, message = "摊位标识过长")
        String stallMark
) {
}
