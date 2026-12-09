package team1.merchant.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 下单时的商品解析结果：order 模块只依赖它，不直接读 catalog 的表（4.2）。
 *
 * <p>所有字段都是<b>快照</b>：商品改名改价、选项调价后，历史订单不受影响（4.4.2）。</p>
 *
 * @param productId   商品 ID
 * @param name        商品名称快照
 * @param basePrice   基础价快照
 * @param makeMinutes 制作时长快照（分钟）
 * @param optionAmount 选项加价合计
 * @param unitAmount  单价 = 基础价 + 选项加价合计
 * @param options     选中的选项快照
 */
public record OrderableProduct(
        Long productId,
        String name,
        BigDecimal basePrice,
        Integer makeMinutes,
        BigDecimal optionAmount,
        BigDecimal unitAmount,
        List<SelectedOption> options
) {

    public record SelectedOption(
            Long groupId,
            String groupName,
            String groupType,
            Long optionId,
            String optionName,
            BigDecimal addPrice
    ) {
    }
}
