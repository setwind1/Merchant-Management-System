package team1.merchant.catalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.catalog.dto.MenuResponse;
import team1.merchant.catalog.dto.ProductDetailView;
import team1.merchant.catalog.service.CatalogQueryService;
import team1.merchant.common.api.Result;

/**
 * 用户端菜单接口（3.3）。
 *
 * <p>路径在 {@code /api/app/user/merchants/**} 之下，按 3.1.1 匿名可浏览；
 * 下单等写操作仍要求登录。</p>
 */
@Tag(name = "用户 · 菜单")
@RestController
@RequestMapping("/api/app/user/merchants/{merchantId}/menu")
@RequiredArgsConstructor
public class MenuController {

    private final CatalogQueryService catalogQueryService;

    @Operation(summary = "商家菜单", description = "分类 + 商品卡片；只显示今日售空，不显示缺料细节")
    @GetMapping
    public Result<MenuResponse> menu(@PathVariable Long merchantId) {
        return Result.ok(catalogQueryService.menu(merchantId));
    }

    @Operation(summary = "商品详情", description = "选项组与选项；缺料选项置灰不可选")
    @GetMapping("/{productId}")
    public Result<ProductDetailView> detail(@PathVariable Long merchantId, @PathVariable Long productId) {
        return Result.ok(catalogQueryService.detail(merchantId, productId));
    }
}
