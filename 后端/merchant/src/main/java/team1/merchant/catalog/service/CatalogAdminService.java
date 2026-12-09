package team1.merchant.catalog.service;

import team1.merchant.catalog.dto.AdminProductView;
import team1.merchant.catalog.dto.CategorySaveRequest;
import team1.merchant.catalog.dto.OptionGroupSaveRequest;
import team1.merchant.catalog.dto.ProductSaveRequest;
import team1.merchant.catalog.entity.ProductCategory;

import java.util.List;

/**
 * 商家端菜单维护服务（4.4、4.5）。
 *
 * <p>所有方法都以 merchantId 做归属校验：先按“ID + merchantId”查，查不到即“不存在”，
 * 不区分“不存在”与“无权限”（5.5）。</p>
 */
public interface CatalogAdminService {

    // ===================== 分类（4.4.1） =====================

    List<ProductCategory> listCategories(Long merchantId);

    ProductCategory createCategory(Long merchantId, CategorySaveRequest request);

    void updateCategory(Long merchantId, Long categoryId, CategorySaveRequest request);

    /**
     * 删除分类前必须先把该分类下的商品移走（4.4.1）。
     */
    void deleteCategory(Long merchantId, Long categoryId);

    // ===================== 商品（4.4.2） =====================

    List<AdminProductView> listProducts(Long merchantId, Long categoryId);

    AdminProductView getProduct(Long merchantId, Long productId);

    Long createProduct(Long merchantId, ProductSaveRequest request);

    void updateProduct(Long merchantId, Long productId, ProductSaveRequest request);

    /**
     * 有历史订单的商品不物理删除，只做逻辑删除；调用方应先下架。
     */
    void deleteProduct(Long merchantId, Long productId);

    void setOnShelf(Long merchantId, Long productId, boolean onShelf);

    /**
     * 手动售空：写入当前营业日，营业日切换后自动失效（4.5.2、D-16）。
     */
    void setSoldOut(Long merchantId, Long productId, boolean soldOut);

    // ===================== 选项（4.4.3、4.5.1） =====================

    /**
     * 整组覆盖保存选项组与选项。
     */
    void saveOptionGroups(Long merchantId, Long productId, List<OptionGroupSaveRequest.GroupItem> groups);

    /**
     * 缺料标记：写入当前营业日，营业日切换后自动失效。
     */
    void setOptionShortage(Long merchantId, Long optionId, boolean shortage);

    /**
     * 订单完成时累加销量（7.6：销量是“完成”口径，改单不追溯扣减）。
     */
    void increaseSales(Long productId, int quantity);
}
