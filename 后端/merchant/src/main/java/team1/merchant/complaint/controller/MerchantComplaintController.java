package team1.merchant.complaint.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import team1.merchant.complaint.service.ComplaintService;

/**
 * 商家端投诉接口（5.6.6：查看结果与申诉）。
 */
@Tag(name = "商家 · 投诉")
@RestController
@RequestMapping("/api/app/merchant/complaints")
@RequiredArgsConstructor
public class MerchantComplaintController {

    private final ComplaintService complaintService;

    @Operation(summary = "被投诉列表")
    @GetMapping
    public Result<PageResult<ComplaintCardView>> list(@RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(complaintService.merchantList(CurrentUser.merchantId(), status, page, size));
    }

    @Operation(summary = "投诉详情")
    @GetMapping("/{id}")
    public Result<ComplaintDetailView> detail(@PathVariable Long id) {
        return Result.ok(complaintService.merchantDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "发起申诉", description = "7 天内一次，申诉期间维持原措施（BR-38）")
    @PostMapping("/{id}/appeal")
    public Result<Void> appeal(@PathVariable Long id, @Valid @RequestBody AppealRequest request) {
        complaintService.appeal(CurrentUser.merchantId(), id, request.reason());
        return Result.ok();
    }

    public record AppealRequest(
            @NotBlank(message = "申诉理由不能为空")
            @Size(max = 500, message = "申诉理由最长 500 字") String reason) {
    }
}
