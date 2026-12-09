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
import team1.merchant.order.dto.OrderCardView;
import team1.merchant.order.dto.OrderDetailView;
import team1.merchant.order.dto.QueueView;
import team1.merchant.order.dto.ShortageCreateRequest;
import team1.merchant.order.service.OrderService;
import team1.merchant.order.service.QueueService;
import team1.merchant.order.service.ShortageService;

/**
 * 商家端订单接口（4.6）。
 */
@Tag(name = "商家 · 订单")
@RestController
@RequestMapping("/api/app/merchant")
@RequiredArgsConstructor
public class MerchantOrderController {

    private final OrderService orderService;
    private final ShortageService shortageService;
    private final QueueService queueService;

    @Operation(summary = "订单列表", description = "status=active 进行中；传 accountId 展开该用户的进行中订单")
    @GetMapping("/orders")
    public Result<PageResult<OrderCardView>> list(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) Long accountId,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderService.merchantList(CurrentUser.merchantId(), status, accountId, page, size));
    }

    @Operation(summary = "订单详情", description = "含明细、变更记录与操作日志")
    @GetMapping("/orders/{id}")
    public Result<OrderDetailView> detail(@PathVariable Long id) {
        return Result.ok(orderService.merchantDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "接单", description = "待确认 → 制作中")
    @PostMapping("/orders/{id}/accept")
    public Result<Void> accept(@PathVariable Long id) {
        orderService.accept(CurrentUser.merchantId(), CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "拒单", description = "必须填写原因，订单随即取消")
    @PostMapping("/orders/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        orderService.reject(CurrentUser.merchantId(), CurrentUser.accountId(), id, request.reason());
        return Result.ok();
    }

    @Operation(summary = "制作完成", description = "制作中 → 待取餐")
    @PostMapping("/orders/{id}/done")
    public Result<Void> makeDone(@PathVariable Long id) {
        orderService.makeDone(CurrentUser.merchantId(), CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "确认取餐", description = "待取餐 → 已完成，并累加销量")
    @PostMapping("/orders/{id}/pickup")
    public Result<Void> pickup(@PathVariable Long id) {
        orderService.pickup(CurrentUser.merchantId(), CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "发起缺料", description = "勾选缺料选项并选择替换/减项/建议取消")
    @PostMapping("/orders/{id}/shortage")
    public Result<Void> createShortage(@PathVariable Long id,
                                       @Valid @RequestBody ShortageCreateRequest request) {
        shortageService.create(CurrentUser.merchantId(), CurrentUser.accountId(), id, request);
        return Result.ok();
    }

    @Operation(summary = "同意取消申请")
    @PostMapping("/orders/{id}/cancel-apply/agree")
    public Result<Void> agreeCancel(@PathVariable Long id) {
        orderService.agreeCancel(CurrentUser.merchantId(), CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "拒绝取消申请", description = "必须填写原因，用户可见")
    @PostMapping("/orders/{id}/cancel-apply/refuse")
    public Result<Void> refuseCancel(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        orderService.refuseCancel(CurrentUser.merchantId(), CurrentUser.accountId(), id, request.reason());
        return Result.ok();
    }

    @Operation(summary = "队列与预计等待", description = "对外只算线上单，等待时长把到店单一起算入")
    @GetMapping("/queue")
    public Result<QueueView> queue() {
        return Result.ok(queueService.current(CurrentUser.merchantId()));
    }

    /**
     * 需要填写原因的请求体。
     */
    public record ReasonRequest(@NotBlank(message = "原因不能为空") String reason) {
    }
}
