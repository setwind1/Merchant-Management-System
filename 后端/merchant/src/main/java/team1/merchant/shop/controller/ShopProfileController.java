package team1.merchant.shop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.shop.dto.BusinessHoursRequest;
import team1.merchant.shop.dto.ShopProfileResponse;
import team1.merchant.shop.dto.UpdateLocationRequest;
import team1.merchant.shop.dto.UpdateShopProfileRequest;
import team1.merchant.shop.service.ShopBusinessHoursService;
import team1.merchant.shop.service.ShopLocationService;
import team1.merchant.shop.service.ShopProfileService;

import java.util.List;

/**
 * 商家端营业管理接口（4.3、4.11）。
 *
 * <p>全部在 {@code /api/app/merchant/**} 下，由商家身份链保护；merchantId 只从令牌取。</p>
 */
@Tag(name = "商家 · 营业管理")
@RestController
@RequestMapping("/api/app/merchant")
@RequiredArgsConstructor
public class ShopProfileController {

    private final ShopProfileService shopProfileService;
    private final ShopLocationService shopLocationService;
    private final ShopBusinessHoursService shopBusinessHoursService;

    @Operation(summary = "查看店铺资料", description = "含营业状态、位置、接单参数与语音设置")
    @GetMapping("/profile")
    public Result<ShopProfileResponse> profile() {
        return Result.ok(shopProfileService.getProfile(CurrentUser.merchantId()));
    }

    @Operation(summary = "修改店铺资料", description = "即时生效、不审核；字段级记录变更")
    @PutMapping("/profile")
    public Result<ShopProfileResponse> updateProfile(@Valid @RequestBody UpdateShopProfileRequest request) {
        return Result.ok(shopProfileService.updateProfile(
                CurrentUser.merchantId(), CurrentUser.accountId(), request));
    }

    @Operation(summary = "开始营业", description = "休息中 → 营业中；必须已确认位置，记录开始营业时间")
    @PostMapping("/status/start")
    public Result<ShopProfileResponse> startBusiness() {
        return Result.ok(shopProfileService.startBusiness(CurrentUser.merchantId()));
    }

    @Operation(summary = "结束营业", description = "营业中 → 休息中")
    @PostMapping("/status/stop")
    public Result<ShopProfileResponse> stopBusiness() {
        return Result.ok(shopProfileService.stopBusiness(CurrentUser.merchantId()));
    }

    @Operation(summary = "暂停接单", description = "营业中 → 暂停接单；只停止新单，已接订单正常处理")
    @PostMapping("/status/pause")
    public Result<ShopProfileResponse> pauseBusiness() {
        return Result.ok(shopProfileService.pauseBusiness(CurrentUser.merchantId()));
    }

    @Operation(summary = "恢复接单", description = "暂停接单 → 营业中")
    @PostMapping("/status/resume")
    public Result<ShopProfileResponse> resumeBusiness() {
        return Result.ok(shopProfileService.resumeBusiness(CurrentUser.merchantId()));
    }

    @Operation(summary = "更新摊位位置", description = "10 分钟限频一次，记录新老坐标与时间")
    @PutMapping("/location")
    public Result<Void> updateLocation(@Valid @RequestBody UpdateLocationRequest request) {
        shopLocationService.updateByMerchant(CurrentUser.merchantId(), CurrentUser.accountId(), request);
        return Result.ok();
    }

    @Operation(summary = "查看营业时段", description = "按周多时段，start > end 表示跨零点")
    @GetMapping("/business-hours")
    public Result<List<BusinessHoursRequest.BusinessHourItem>> businessHours() {
        return Result.ok(shopBusinessHoursService.list(CurrentUser.merchantId()));
    }

    @Operation(summary = "保存营业时段", description = "整组覆盖保存；非营业时段系统自动置休息中（BR-40）")
    @PutMapping("/business-hours")
    public Result<Void> saveBusinessHours(@Valid @RequestBody BusinessHoursRequest request) {
        shopBusinessHoursService.save(CurrentUser.merchantId(), request.hours());
        return Result.ok();
    }
}
