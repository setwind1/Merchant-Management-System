package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.admin.service.AuditLogQueryService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.audit.AuditLogRecord;

import java.io.IOException;
import java.time.LocalDate;

/**
 * 管理端审计日志查询（5.8.3）：只读，不提供修改与删除入口。
 */
@Tag(name = "管理端 · 审计日志")
@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AuditLogQueryService auditLogQueryService;

    @Operation(summary = "审计日志列表", description = "按模块、对象、操作人、时间范围检索；operatorName 为空时按 admin 表补全")
    @GetMapping
    @RequireModule(AdminModule.AUDIT_LOG)
    public Result<PageResult<AuditLogRecord>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) Long objectId,
            @RequestParam(required = false) Long operatorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(auditLogQueryService.list(module, objectType, objectId, operatorId,
                start, end, page, size));
    }

    @Operation(summary = "导出审计日志",
            description = "按当前筛选条件导出 CSV（最多 10000 条）；敏感操作，必须填写理由并写审计")
    @GetMapping("/export")
    @RequireModule(AdminModule.AUDIT_LOG)
    @AuditLog(module = "AUDIT_LOG", action = "EXPORT", objectType = "AUDIT_LOG", sensitive = true,
            reasonParam = "reason")
    public void export(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) Long objectId,
            @RequestParam(required = false) Long operatorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam String reason,
            HttpServletResponse response) throws IOException {
        AuditLogContext.reason(reason);
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"audit-logs.csv\"");
        auditLogQueryService.writeCsv(response.getOutputStream(), module, objectType, objectId, operatorId,
                start, end);
    }
}
