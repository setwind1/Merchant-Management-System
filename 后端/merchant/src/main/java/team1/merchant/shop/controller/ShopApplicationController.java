package team1.merchant.shop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.shop.dto.ApplicationResponse;
import team1.merchant.shop.dto.ApplicationSubmitRequest;
import team1.merchant.shop.service.ShopApplicationService;

import java.util.List;

/**
 * 商家端入驻接口（4.1）。
 *
 * <p>审核动作不在这里：管理端入口在 admin 模块（第 4 步），
 * 审核逻辑由 {@link ShopApplicationService#audit} 提供。</p>
 */
@Tag(name = "商家 · 入驻")
@RestController
@RequestMapping("/api/app/merchant/apply")
@RequiredArgsConstructor
public class ShopApplicationController {

    private final ShopApplicationService shopApplicationService;

    @Operation(summary = "提交入驻资料", description = "首次提交创建商家档案；驳回后重新提交生成新版本")
    @PostMapping
    public Result<ApplicationResponse> submit(@Valid @RequestBody ApplicationSubmitRequest request) {
        return Result.ok(shopApplicationService.submit(CurrentUser.accountId(), request));
    }

    @Operation(summary = "查看入驻状态", description = "当前状态、最新版本与逐项审核结果")
    @GetMapping
    public Result<ApplicationResponse> current() {
        return Result.ok(shopApplicationService.current(CurrentUser.accountId()));
    }

    @Operation(summary = "查看审核历史", description = "历次提交版本与审核意见，永久保留")
    @GetMapping("/history")
    public Result<List<ApplicationResponse>> history() {
        return Result.ok(shopApplicationService.history(CurrentUser.accountId()));
    }
}
