package team1.merchant.complaint.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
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
import team1.merchant.complaint.dto.ComplaintCardView;
import team1.merchant.complaint.dto.ComplaintDetailView;
import team1.merchant.complaint.dto.ComplaintSubmitRequest;
import team1.merchant.complaint.service.ComplaintService;

/**
 * 用户端投诉接口（3.8）。
 */
@Tag(name = "用户 · 投诉")
@RestController
@RequestMapping("/api/app/user/complaints")
@RequiredArgsConstructor
public class UserComplaintController {

    private final ComplaintService complaintService;

    @Operation(summary = "提交投诉", description = "提交后生成投诉编号，状态为待受理；时限按类型计算")
    @PostMapping
    public Result<Long> submit(@Valid @RequestBody ComplaintSubmitRequest request) {
        return Result.ok(complaintService.submit(CurrentUser.accountId(), request));
    }

    @Operation(summary = "我的投诉", description = "按提交时间倒序")
    @GetMapping
    public Result<PageResult<ComplaintCardView>> list(@RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(complaintService.myList(CurrentUser.accountId(), status, page, size));
    }

    @Operation(summary = "投诉详情", description = "含处理进度时间轴")
    @GetMapping("/{id}")
    public Result<ComplaintDetailView> detail(@PathVariable Long id) {
        return Result.ok(complaintService.myDetail(CurrentUser.accountId(), id));
    }

    @Operation(summary = "确认解决或仍有问题", description = "选择仍有问题可重开一次（BR-37）")
    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id, @Valid @RequestBody ConfirmRequest request) {
        complaintService.confirm(CurrentUser.accountId(), id, request.resolved(), request.remark());
        return Result.ok();
    }

    @Operation(summary = "撤回投诉", description = "处理中可撤回，状态转为已关闭")
    @PostMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        complaintService.withdraw(CurrentUser.accountId(), id);
        return Result.ok();
    }

    public record ConfirmRequest(boolean resolved,
                                 @Size(max = 500, message = "说明最长 500 字") String remark) {
    }
}
