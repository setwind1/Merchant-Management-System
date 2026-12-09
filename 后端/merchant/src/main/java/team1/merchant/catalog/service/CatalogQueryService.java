package team1.merchant.catalog.service;

import team1.merchant.catalog.dto.MenuResponse;
import team1.merchant.catalog.dto.OrderableProduct;
import team1.merchant.catalog.dto.ProductDetailView;

import java.util.List;

/**
 * 菜单查询服务（3.3）与下单前的商品解析（BR-19）。
 *
 * <p>售空与缺料按商家当前<b>营业日</b>判定：手动售空看 {@code sold_out_date}，
 * 选项缺料看 {@code shortage_date}，自动售空由必选组实时推导（4.5.2、7.5）。</p>
 */
public interface CatalogQueryService {

    /**
     * 用户端菜单：分类 + 可售商品 + 起价 + 售空标记。
     */
    MenuResponse menu(Long merchantId);

    /**
     * 用户端商品详情：选项组、缺料选项、加价。
     */
    ProductDetailView detail(Long merchantId, Long productId);

    /**
     * 查询单个选项（供缺料替换时取名称与加价快照）。
     */
    ProductDetailView.OptionView option(Long merchantId, Long optionId);

    /**
     * 下单前解析商品：校验上下架、售空、选项缺料与必选组满足情况，
     * 返回带价格与制作时长快照的解析结果（BR-19）。
     *
     * @param optionIds 用户选中的选项 ID
     */
    OrderableProduct resolveForOrder(Long merchantId, Long productId, List<Long> optionIds);
}
