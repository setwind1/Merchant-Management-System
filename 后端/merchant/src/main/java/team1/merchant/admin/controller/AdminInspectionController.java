package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.dto.AdminInspectionRecordView;
import team1.merchant.admin.dto.AdminRectificationDetailView;
import team1.merchant.admin.dto.AdminRectificationSummaryView;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.admin.service.AdminNameService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.inspection.dto.AdminInspectionRecordRow;
import team1.merchant.inspection.dto.AdminRectificationDetail;
import team1.merchant.inspection.dto.AdminRectificationSummary;
import team1.merchant.inspection.dto.PlanGenerateRequest;
import team1.merchant.inspection.dto.RecordSubmitRequest;
import team1.merchant.inspection.dto.RectificationView;
import team1.merchant.inspection.dto.TemplateSaveRequest;
import team1.merchant.inspection.entity.InspectionPlan;
import team1.merchant.inspection.entity.InspectionTemplate;
import team1.merchant.inspection.entity.InspectionTemplateItem;
import team1.merchant.inspection.service.InspectionService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端巡检与整改接口（5.5）。
 */
@Tag(name = "管理端 · 巡检")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminInspectionController {

    private final InspectionService inspectionService;
    private final AdminNameService adminNameService;
    private final ShopProfileService shopProfileService;

    @Operation(summary = "巡检模板列表")
    @GetMapping("/inspection-templates")
    @RequireModule(AdminModule.INSPECTION)
    public Result<List<InspectionTemplate>> templates() {
        return Result.ok(inspectionService.listTemplates());
    }

    @Operation(summary = "模板巡检项")
    @GetMapping("/inspection-templates/{id}/items")
    @RequireModule(AdminModule.INSPECTION)
    public Result<List<InspectionTemplateItem>> templateItems(@PathVariable Long id) {
        return Result.ok(inspectionService.listTemplateItems(id));
    }

    @Operation(summary = "新增巡检模板", description = "巡检项整组保存")
    @PostMapping("/inspection-templates")
    @RequireModule(AdminModule.INSPECTION)
    @AuditLog(module = "INSPECTION", action = "CREATE", objectType = "INSPECTION")
    public Result<Long> createTemplate(@Valid @RequestBody TemplateSaveRequest request) {
        Long id = inspectionService.saveTemplate(CurrentUser.adminId(), null, request);
        AuditLogContext.objectId(id);
        return Result.ok(id);
    }

    @Operation(summary = "修改巡检模板")
    @PostMapping("/inspection-templates/{id}")
    @RequireModule(AdminModule.INSPECTION)
    @AuditLog(module = "INSPECTION", action = "UPDATE", objectType = "INSPECTION", objectIdParam = "id")
    public Result<Long> updateTemplate(@PathVariable Long id,
                                       @Valid @RequestBody TemplateSaveRequest request) {
        return Result.ok(inspectionService.saveTemplate(CurrentUser.adminId(), id, request));
    }

    @Operation(summary = "生成巡检计划", description = "支持按周批量；同日同商家重复生成自动跳过")
    @PostMapping("/inspection-plans")
    @RequireModule(AdminModule.INSPECTION)
    @AuditLog(module = "INSPECTION", action = "CREATE", objectType = "INSPECTION")
    public Result<Integer> generatePlans(@Valid @RequestBody PlanGenerateRequest request) {
        return Result.ok(inspectionService.generatePlans(CurrentUser.adminId(), request));
    }

    @Operation(summary = "按日期查看巡检计划")
    @GetMapping("/inspection-plans")
    @RequireModule(AdminModule.INSPECTION)
    public Result<List<InspectionPlan>> plans(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(inspectionService.listPlans(date));
    }

    @Operation(summary = "提交巡检记录",
            description = "存在不通过项时自动生成整改任务；一条计划只对应一条记录，仅 WAIT_EXEC 计划可提交")
    @PostMapping("/inspection-records")
    @RequireModule(AdminModule.INSPECTION)
    @AuditLog(module = "INSPECTION", action = "CREATE", objectType = "INSPECTION")
    public Result<Long> submitRecord(@Valid @RequestBody RecordSubmitRequest request) {
        Long id = inspectionService.submitRecord(CurrentUser.adminId(), request);
        AuditLogContext.objectId(id);
        return Result.ok(id);
    }
    @Operation(summary = "巡检记录列表",
            description = "按商家、计划、结论、巡检时间筛选；含商家名称、巡检人姓名与逐项照片 ID")
    @GetMapping("/inspection-records")
    @RequireModule(AdminModule.INSPECTION)
    public Result<PageResult<AdminInspectionRecordView>> records(
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) Long planId,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminInspectionRecordRow> rows =
                inspectionService.adminRecords(merchantId, planId, result, start, end, page, size);
        Map<Long, String> shopNames = shopProfileService.shopNames(rows.getList().stream()
                .map(AdminInspectionRecordRow::merchantId).collect(Collectors.toSet()));
        Map<Long, String> adminNames = adminNameService.adminNames(rows.getList().stream()
                .map(AdminInspectionRecordRow::inspectorId).collect(Collectors.toSet()));
        List<AdminInspectionRecordView> views = rows.getList().stream()
                .map(row -> AdminInspectionRecordView.of(row,
                        shopNames.get(row.merchantId()), adminNames.get(row.inspectorId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "巡检记录详情", description = "含逐项结论、问题描述与解析后的照片 ID 数组")
    @GetMapping("/inspection-records/{id}")
    @RequireModule(AdminModule.INSPECTION)
    public Result<AdminInspectionRecordView> recordDetail(@PathVariable Long id) {
        AdminInspectionRecordRow row = inspectionService.adminRecordDetail(id);
        Map<Long, String> shopNames = shopProfileService.shopNames(Set.of(row.merchantId()));
        Map<Long, String> adminNames = row.inspectorId() == null ? Map.of()
                : adminNameService.adminNames(Set.of(row.inspectorId()));
        return Result.ok(AdminInspectionRecordView.of(row,
                shopNames.get(row.merchantId()), adminNames.get(row.inspectorId())));
    }

    @Operation(summary = "整改任务列表",
            description = "按状态筛选；行内只含最近一次提交，全部提交记录在详情接口")
    @GetMapping("/rectifications")
    @RequireModule(AdminModule.INSPECTION)
    public Result<PageResult<AdminRectificationSummaryView>> rectifications(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminRectificationSummary> rows =
                inspectionService.adminRectificationRows(status, page, size);
        Map<Long, String> shopNames = shopProfileService.shopNames(rows.getList().stream()
                .map(AdminRectificationSummary::merchantId).collect(Collectors.toSet()));
        List<AdminRectificationSummaryView> views = rows.getList().stream()
                .map(row -> AdminRectificationSummaryView.of(row, shopNames.get(row.merchantId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "整改任务详情", description = "含全部提交记录与 fileIds，用于复核")
    @GetMapping("/rectifications/{id}")
    @RequireModule(AdminModule.INSPECTION)
    public Result<AdminRectificationDetailView> rectificationDetail(@PathVariable Long id) {
        AdminRectificationDetail detail = inspectionService.adminRectificationDetail(id);
        Map<Long, String> shopNames = shopProfileService.shopNames(Set.of(detail.merchantId()));
        return Result.ok(AdminRectificationDetailView.of(detail, shopNames.get(detail.merchantId())));
    }

    @Operation(summary = "复核整改", description = "通过闭环；退回后重新计时")
    @PostMapping("/rectifications/{id}/review")
    @RequireModule(AdminModule.INSPECTION)
    @AuditLog(module = "INSPECTION", action = "AUDIT", objectType = "INSPECTION", objectIdParam = "id")
    public Result<Void> reviewRectification(@PathVariable Long id,
                                            @Valid @RequestBody ReviewRequest request) {
        inspectionService.reviewRectification(CurrentUser.adminId(), id, request.pass(), request.opinion());
        return Result.ok();
    }

    public record ReviewRequest(@NotNull(message = "复核结论不能为空") Boolean pass,
                                @Size(max = 500, message = "意见过长") String opinion) {
    }
}
