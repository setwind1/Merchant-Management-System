package team1.merchant.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商家端商品视图（4.4.2、4.4.3）：比用户端多上下架、排序、销量与停用选项。
 */
public record AdminProductView(
        Long id,
        Long categoryId,
        String name,
        String imageUrl,
        String description,
        BigDecimal basePrice,
        Integer makeMinutes,
        Integer sortNo,
        boolean onShelf,
        boolean soldOut,
        Integer salesCount,
        List<ProductDetailView.OptionGroupView> optionGroups
) {
}
