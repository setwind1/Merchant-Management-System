package team1.merchant.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 下单请求（3.4、BR-20）。
 *
 * @param merchantId 商家 ID
 * @param requestId  客户端生成的幂等令牌（时间戳+随机数），同一令牌只生成一笔订单
 * @param remark     订单备注，限 50 字
 * @param confirm    在途订单 1–2 个时的二次确认标记（BR-05）
 * @param items      购物车明细
 * @param scene      扫码下单时的小程序码 scene（可选；传了即按到店单处理）
 * @param sign       码的签名
 * @param lng        扫码时的用户经度（500 米校验用）
 * @param lat        扫码时的用户纬度
 */
public record CreateOrderRequest(

        @NotNull(message = "商家不能为空")
        Long merchantId,

        @NotBlank(message = "幂等令牌不能为空")
        @Size(max = 64, message = "幂等令牌过长")
        String requestId,

        @Size(max = 50, message = "备注限 50 字")
        String remark,

        Boolean confirm,

        @NotEmpty(message = "购物车不能为空")
        @Valid
        List<Item> items,

        String scene,

        String sign,

        Double lng,

        Double lat
) {

    /**
     * 一条购物车明细。
     *
     * @param productId 商品 ID
     * @param quantity  数量
     * @param optionIds 所选选项 ID（服务端会再次校验缺料与必选组，BR-19）
     * @param remark    单项备注
     */
    public record Item(

            @NotNull(message = "商品不能为空")
            Long productId,

            @NotNull(message = "数量不能为空")
            @Min(value = 1, message = "数量至少为 1")
            @Max(value = 99, message = "数量过大")
            Integer quantity,

            List<Long> optionIds,

            @Size(max = 100, message = "单项备注过长")
            String remark
    ) {
    }
}
