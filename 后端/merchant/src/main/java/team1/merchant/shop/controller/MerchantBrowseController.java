package team1.merchant.shop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.constant.CommonConstants;
import team1.merchant.shop.dto.MerchantCardResponse;
import team1.merchant.shop.dto.MerchantDetailResponse;
import team1.merchant.shop.dto.MerchantQuery;
import team1.merchant.shop.dto.ScanResultView;
import team1.merchant.shop.service.ShopBrowseService;

/**
 * 用户端商家发现接口（3.2）。
 *
 * <p>浏览不受登录限制（3.1.1：未登录也能看商家与菜单），因此这两个路径在
 * {@code AuthPaths.WHITELIST} 里匿名放行；但下单等写操作仍要求登录。</p>
 */
@Tag(name = "用户 · 商家发现")
@RestController
@RequestMapping("/api/app/user/merchants")
@RequiredArgsConstructor
public class MerchantBrowseController {

    private final ShopBrowseService shopBrowseService;

    @Operation(summary = "附近商家列表", description = "只返回用户可见的商家；位置超 2 小时标注、超 6 小时置底")
    @GetMapping
    public Result<PageResult<MerchantCardResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) String areaCode,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Integer radiusMeters,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {

        MerchantQuery query = new MerchantQuery(keyword, categoryCode, areaCode,
                lng, lat, radiusMeters, sort, page, Math.min(size, CommonConstants.MAX_PAGE_SIZE));
        return Result.ok(shopBrowseService.list(query));
    }

    @Operation(summary = "扫码校验", description = "校验签名与有效期，并返回是否在商家 500 米内（BR-26/27）")
    @GetMapping("/scan")
    public Result<ScanResultView> scan(@RequestParam String scene,
                                       @RequestParam String sign,
                                       @RequestParam(required = false) Double lng,
                                       @RequestParam(required = false) Double lat) {
        return Result.ok(shopBrowseService.scan(scene, sign, lng, lat));
    }

    @Operation(summary = "商家详情", description = "头部与位置区信息；菜单与队列由后续模块补充")
    @GetMapping("/{id}")
    public Result<MerchantDetailResponse> detail(@PathVariable Long id,
                                                 @RequestParam(required = false) Double lng,
                                                 @RequestParam(required = false) Double lat) {
        return Result.ok(shopBrowseService.detail(id, lng, lat));
    }
}
