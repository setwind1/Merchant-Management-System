package team1.merchant.shop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.shop.dto.QrcodeView;
import team1.merchant.shop.qrcode.MerchantQrcodeService;

/**
 * 商家端摊位码接口（4.7）。
 */
@Tag(name = "商家 · 摊位码")
@RestController
@RequestMapping("/api/app/merchant/qrcode")
@RequiredArgsConstructor
public class QrcodeController {

    private final MerchantQrcodeService merchantQrcodeService;

    @Operation(summary = "生成摊位码", description = "重新生成后旧码立即失效；有效期 DAY / SEVEN_DAYS / LONG_TERM")
    @PostMapping
    public Result<QrcodeView> generate(@Valid @RequestBody GenerateRequest request) {
        return Result.ok(merchantQrcodeService.generate(
                CurrentUser.merchantId(), CurrentUser.accountId(), request.expireType()));
    }

    @Operation(summary = "当前有效摊位码")
    @GetMapping
    public Result<QrcodeView> current() {
        return Result.ok(merchantQrcodeService.current(CurrentUser.merchantId()));
    }

    @Operation(summary = "作废全部摊位码")
    @PostMapping("/invalidate")
    public Result<Void> invalidate() {
        merchantQrcodeService.invalidateAll(CurrentUser.merchantId());
        return Result.ok();
    }

    public record GenerateRequest(@NotBlank(message = "有效期类型不能为空") String expireType) {
    }
}
