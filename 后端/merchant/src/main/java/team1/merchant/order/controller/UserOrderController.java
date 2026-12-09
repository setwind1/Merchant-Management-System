package team1.merchant.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.order.dto.CreateOrderRequest;
import team1.merchant.order.dto.OrderCardView;
import team1.merchant.order.dto.OrderCreatedView;
import team1.merchant.order.dto.OrderDetailView;
import team1.merchant.order.dto.ShortageRespondRequest;
import team1.merchant.order.service.OrderService;
import team1.merchant.order.service.ShortageService;

/**
 * 用户端订单接口（3.4、3.6）。
 */
@Tag(name = "用户 · 订单")
@RestController
@RequestMapping("/api/app/user/orders")
@RequiredArgsConstructor
public class UserOrderController {

    private final OrderService orderService;
    private final ShortageService shortageService;

    @Operation(summary = "提交订单", description = "幂等令牌防重复；在途 1-2 单需二次确认，3 单拦截")
    @PostMapping
    public Result<OrderCreatedView> create(@Valid @RequestBody CreateOrderRequest request) {
        return Result.ok(orderService.create(CurrentUser.accountId(), request));
    }

    @Operation(summary = "我的订单", description = "group=active 进行中，history 历史；不传为全部")
    @GetMapping
    public Result<PageResult<OrderCardView>> list(@RequestParam(required = false) String group,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderService.userList(CurrentUser.accountId(), group, page, size));
    }

    @Operation(summary = "订单详情", description = "含明细、缺料与状态时间轴")
    @GetMapping("/{id}")
    public Result<OrderDetailView> detail(@PathVariable Long id) {
        return Result.ok(orderService.userDetail(CurrentUser.accountId(), id));
    }

    @Operation(summary = "取消订单", description = "仅待确认订单可直接取消（BR-06）")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id,
                               @RequestParam(required = false) String reason) {
        orderService.userCancel(CurrentUser.accountId(), id, reason);
        return Result.ok();
    }

    @Operation(summary = "申请取消", description = "制作中订单需商家同意（BR-07）")
    @PostMapping("/{id}/cancel-apply")
    public Result<Void> applyCancel(@PathVariable Long id,
                                    @Valid @RequestBody ReasonRequest request) {
        orderService.applyCancel(CurrentUser.accountId(), id, request.reason());
        return Result.ok();
    }

    @Operation(summary = "响应缺料", description = "同意替换/减项、整单取消或更换其他商品（3.6.4）")
    @PostMapping("/{id}/shortage/{shortageId}/respond")
    public Result<Void> respondShortage(@PathVariable Long id,
                                        @PathVariable Long shortageId,
                                        @Valid @RequestBody ShortageRespondRequest request) {
        shortageService.respond(CurrentUser.accountId(), id, shortageId, request);
        return Result.ok();
    }

    /**
     * 需要填写原因的请求体。
     */
    public record ReasonRequest(@NotBlank(message = "原因不能为空") String reason) {
    }
}
