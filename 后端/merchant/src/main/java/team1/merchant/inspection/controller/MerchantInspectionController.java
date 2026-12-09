package team1.merchant.inspection.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import team1.merchant.inspection.dto.InspectionRecordView;
import team1.merchant.inspection.dto.RectificationSubmitRequest;
import team1.merchant.inspection.dto.RectificationView;
import team1.merchant.inspection.service.InspectionService;

/**
 * 商家端巡检与整改接口（4.12）。
 */
@Tag(name = "商家 · 巡检与整改")
@RestController
@RequestMapping("/api/app/merchant")
@RequiredArgsConstructor
public class MerchantInspectionController {

    private final InspectionService inspectionService;

    @Operation(summary = "巡检记录列表", description = "含逐项结论、问题描述与现场照片")
    @GetMapping("/inspections")
    public Result<PageResult<InspectionRecordView>> inspections(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(inspectionService.merchantRecords(CurrentUser.merchantId(), page, size));
    }

    @Operation(summary = "巡检记录详情")
    @GetMapping("/inspections/{id}")
    public Result<InspectionRecordView> inspection(@PathVariable Long id) {
        return Result.ok(inspectionService.recordDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "整改任务列表", description = "status=WAIT_SUBMIT 整改中 / WAIT_REVIEW 待复核 / CLOSED 已闭环")
    @GetMapping("/rectifications")
    public Result<PageResult<RectificationView>> rectifications(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(inspectionService.merchantRectifications(
                CurrentUser.merchantId(), status, page, size));
    }

    @Operation(summary = "整改任务详情", description = "含历次提交与复核意见")
    @GetMapping("/rectifications/{id}")
    public Result<RectificationView> rectification(@PathVariable Long id) {
        return Result.ok(inspectionService.rectificationDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "提交整改材料", description = "提交后进入待复核；被退回后可重新提交")
    @PostMapping("/rectifications/{id}/submit")
    public Result<Void> submit(@PathVariable Long id,
                               @Valid @RequestBody RectificationSubmitRequest request) {
        inspectionService.submitRectification(CurrentUser.merchantId(), id, request);
        return Result.ok();
    }
}
