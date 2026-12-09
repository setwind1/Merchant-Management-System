package team1.merchant.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品详情（3.3.2）：选项组、选项、缺料状态与加价。
 */
public record ProductDetailView(
        Long id,
        Long categoryId,
        String name,
        String imageUrl,
        String description,
        BigDecimal basePrice,
        Integer makeMinutes,
        boolean soldOut,
        List<OptionGroupView> optionGroups
) {

    public record OptionGroupView(
            Long id,
            String name,
            String groupType,
            boolean required,
            Integer minSelect,
            Integer maxSelect,
            List<OptionView> options
    ) {
    }

    /**
     * @param shortage 该选项今日缺料（营业日口径），前端置灰不可选
     * @param enabled  停用的选项对用户不可见，管理端仍可见
     */
    public record OptionView(
            Long id,
            String name,
            BigDecimal addPrice,
            boolean shortage,
            boolean enabled
    ) {
    }
}
