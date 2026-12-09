package team1.merchant.notify.controller;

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
import team1.merchant.common.security.Role;
import team1.merchant.notify.dto.MessageView;
import team1.merchant.notify.dto.UnreadCountView;
import team1.merchant.notify.service.NotifyService;

/**
 * 消息中心接口（3.9、6.1）。
 *
 * <p>用户与商家共用一套消息表，按 {@code role} 区分；路径分别落在 user / merchant 前缀下，
 * 由各自的过滤器链保证角色正确。</p>
 */
@Tag(name = "消息中心")
@RestController
@RequestMapping("/api/app")
@RequiredArgsConstructor
public class MessageController {

    private final NotifyService notifyService;

    @Operation(summary = "用户消息列表")
    @GetMapping("/user/messages")
    public Result<PageResult<MessageView>> userMessages(@RequestParam(required = false) String msgType,
                                                        @RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "10") int size) {
        return Result.ok(notifyService.list(CurrentUser.accountId(), Role.USER, msgType, page, size));
    }

    @Operation(summary = "用户未读数")
    @GetMapping("/user/messages/unread-count")
    public Result<UnreadCountView> userUnread() {
        return Result.ok(new UnreadCountView(
                notifyService.unreadCount(CurrentUser.accountId(), Role.USER)));
    }

    @Operation(summary = "用户消息标记已读")
    @PostMapping("/user/messages/{id}/read")
    public Result<Void> userRead(@PathVariable Long id) {
        notifyService.markRead(CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "用户消息全部已读")
    @PostMapping("/user/messages/read-all")
    public Result<Void> userReadAll() {
        notifyService.markAllRead(CurrentUser.accountId(), Role.USER);
        return Result.ok();
    }

    @Operation(summary = "上报订阅消息授权", description = "小程序 requestSubscribeMessage 成功后调用，本地额度 +1")
    @PostMapping("/user/messages/quota")
    public Result<Void> grantQuota(@Valid @RequestBody QuotaGrantRequest request) {
        notifyService.grantQuota(CurrentUser.accountId(), request.templateType());
        return Result.ok();
    }

    @Operation(summary = "商家消息列表")
    @GetMapping("/merchant/messages")
    public Result<PageResult<MessageView>> merchantMessages(@RequestParam(required = false) String msgType,
                                                            @RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(notifyService.list(CurrentUser.accountId(), Role.MERCHANT, msgType, page, size));
    }

    @Operation(summary = "商家未读数")
    @GetMapping("/merchant/messages/unread-count")
    public Result<UnreadCountView> merchantUnread() {
        return Result.ok(new UnreadCountView(
                notifyService.unreadCount(CurrentUser.accountId(), Role.MERCHANT)));
    }

    @Operation(summary = "商家消息标记已读")
    @PostMapping("/merchant/messages/{id}/read")
    public Result<Void> merchantRead(@PathVariable Long id) {
        notifyService.markRead(CurrentUser.accountId(), id);
        return Result.ok();
    }

    @Operation(summary = "商家消息全部已读")
    @PostMapping("/merchant/messages/read-all")
    public Result<Void> merchantReadAll() {
        notifyService.markAllRead(CurrentUser.accountId(), Role.MERCHANT);
        return Result.ok();
    }

    public record QuotaGrantRequest(@NotBlank(message = "模板类型不能为空") String templateType) {
    }
}
