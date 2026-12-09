package team1.merchant.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 用户响应缺料（3.6.4）。
 *
 * @param choice  ACCEPT-同意替换或减项；CANCEL-整单取消；CHANGE_PRODUCT-更换其他商品
 * @param remark  补充说明
 * @param newItems 选择“更换其他商品”时提交的新明细
 */
public record ShortageRespondRequest(

        @NotBlank(message = "请选择处理方式")
        String choice,

        @Size(max = 255, message = "说明过长")
        String remark,

        @Valid
        List<CreateOrderRequest.Item> newItems
) {
}
