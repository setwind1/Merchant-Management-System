package team1.merchant.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户端菜单（3.3.1：左侧分类、右侧商品）。
 *
 * <p>卡片只显示“今日售空”，不出现选项缺料信息；缺料只在商品详情体现（4.5.3）。</p>
 */
public record MenuResponse(
        Long merchantId,
        List<CategoryView> categories
) {

    public record CategoryView(
            Long id,
            String name,
            Integer sortNo,
            List<ProductCard> products
    ) {
    }

    /**
     * @param priceFrom 起价 = 基础价 + 必选组最低加价
     * @param soldOut   手动售空或由必选组缺料推导出的自动售空
     */
    public record ProductCard(
            Long id,
            String name,
            String imageUrl,
            String description,
            BigDecimal priceFrom,
            Integer makeMinutes,
            Integer salesCount,
            boolean soldOut
    ) {
    }
}
