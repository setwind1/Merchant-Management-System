package team1.merchant.catalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.catalog.dto.AdminProductView;
import team1.merchant.catalog.dto.CategorySaveRequest;
import team1.merchant.catalog.dto.OptionGroupSaveRequest;
import team1.merchant.catalog.dto.ProductSaveRequest;
import team1.merchant.catalog.entity.ProductCategory;
import team1.merchant.catalog.service.CatalogAdminService;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;

import java.util.List;

/**
 * 商家端商品管理接口（4.4、4.5）。
 *
 * <p>全部在 {@code /api/app/merchant/**} 下，merchantId 只从令牌取。</p>
 */
@Tag(name = "商家 · 商品管理")
@RestController
@RequestMapping("/api/app/merchant")
@RequiredArgsConstructor
public class CatalogAdminController {

    private final CatalogAdminService catalogAdminService;

    // ===================== 分类 =====================

    @Operation(summary = "分类列表")
    @GetMapping("/categories")
    public Result<List<ProductCategory>> listCategories() {
        return Result.ok(catalogAdminService.listCategories(CurrentUser.merchantId()));
    }

    @Operation(summary = "新增分类", description = "建议不超过 10 个，保证用户端左侧导航可用")
    @PostMapping("/categories")
    public Result<ProductCategory> createCategory(@Valid @RequestBody CategorySaveRequest request) {
        return Result.ok(catalogAdminService.createCategory(CurrentUser.merchantId(), request));
    }

    @Operation(summary = "修改分类")
    @PutMapping("/categories/{id}")
    public Result<Void> updateCategory(@PathVariable Long id,
                                       @Valid @RequestBody CategorySaveRequest request) {
        catalogAdminService.updateCategory(CurrentUser.merchantId(), id, request);
        return Result.ok();
    }

    @Operation(summary = "删除分类", description = "必须先移出该分类下的所有商品")
    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        catalogAdminService.deleteCategory(CurrentUser.merchantId(), id);
        return Result.ok();
    }

    // ===================== 商品 =====================

    @Operation(summary = "商品列表", description = "含上下架、售空、销量与选项组")
    @GetMapping("/products")
    public Result<List<AdminProductView>> listProducts(@RequestParam(required = false) Long categoryId) {
        return Result.ok(catalogAdminService.listProducts(CurrentUser.merchantId(), categoryId));
    }

    @Operation(summary = "商品详情")
    @GetMapping("/products/{id}")
    public Result<AdminProductView> getProduct(@PathVariable Long id) {
        return Result.ok(catalogAdminService.getProduct(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "新增商品", description = "制作时长未填默认 5 分钟")
    @PostMapping("/products")
    public Result<Long> createProduct(@Valid @RequestBody ProductSaveRequest request) {
        return Result.ok(catalogAdminService.createProduct(CurrentUser.merchantId(), request));
    }

    @Operation(summary = "修改商品")
    @PutMapping("/products/{id}")
    public Result<Void> updateProduct(@PathVariable Long id,
                                      @Valid @RequestBody ProductSaveRequest request) {
        catalogAdminService.updateProduct(CurrentUser.merchantId(), id, request);
        return Result.ok();
    }

    @Operation(summary = "删除商品", description = "有历史订单的商品应只下架；删除为逻辑删除")
    @DeleteMapping("/products/{id}")
    public Result<Void> deleteProduct(@PathVariable Long id) {
        catalogAdminService.deleteProduct(CurrentUser.merchantId(), id);
        return Result.ok();
    }

    @Operation(summary = "上架/下架")
    @PutMapping("/products/{id}/on-shelf")
    public Result<Void> setOnShelf(@PathVariable Long id, @RequestParam boolean onShelf) {
        catalogAdminService.setOnShelf(CurrentUser.merchantId(), id, onShelf);
        return Result.ok();
    }

    @Operation(summary = "今日售空开关", description = "按营业日生效，营业日切换后自动失效")
    @PutMapping("/products/{id}/sold-out")
    public Result<Void> setSoldOut(@PathVariable Long id, @RequestParam boolean soldOut) {
        catalogAdminService.setSoldOut(CurrentUser.merchantId(), id, soldOut);
        return Result.ok();
    }

    // ===================== 选项 =====================

    @Operation(summary = "保存选项组与选项", description = "整组覆盖；必选组至少一个选项，加价不可为负")
    @PutMapping("/products/{id}/options")
    public Result<Void> saveOptionGroups(@PathVariable Long id,
                                         @Valid @RequestBody OptionGroupSaveRequest request) {
        catalogAdminService.saveOptionGroups(CurrentUser.merchantId(), id, request.groups());
        return Result.ok();
    }

    @Operation(summary = "选项缺料开关", description = "按营业日生效；恢复后由缺料推导的自动售空自动解除")
    @PutMapping("/options/{id}/shortage")
    public Result<Void> setOptionShortage(@PathVariable Long id, @RequestParam boolean shortage) {
        catalogAdminService.setOptionShortage(CurrentUser.merchantId(), id, shortage);
        return Result.ok();
    }
}
