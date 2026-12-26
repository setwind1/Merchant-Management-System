package team1.merchant.inspection.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.inspection.dto.AdminInspectionRecordRow;
import team1.merchant.inspection.dto.AdminRectificationDetail;
import team1.merchant.inspection.dto.AdminRectificationSummary;
import team1.merchant.inspection.dto.InspectionRecordView;
import team1.merchant.inspection.dto.PlanGenerateRequest;
import team1.merchant.inspection.dto.RecordSubmitRequest;
import team1.merchant.inspection.dto.RectificationSubmitRequest;
import team1.merchant.inspection.dto.RectificationView;
import team1.merchant.inspection.dto.TemplateSaveRequest;
import team1.merchant.inspection.entity.InspectionPlan;
import team1.merchant.inspection.entity.InspectionTemplate;
import team1.merchant.inspection.entity.InspectionTemplateItem;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 巡检与整改服务（5.5、5.6.4、7.7）。
 *
 * <p>管理端（模板、计划、记录、复核）与商家端（查看记录、提交整改）共用一套服务，
 * HTTP 入口按模块分控制器。</p>
 */
public interface InspectionService {

    // ===================== 模板（管理端） =====================

    Long saveTemplate(Long adminId, Long templateId, TemplateSaveRequest request);

    List<InspectionTemplate> listTemplates();

    List<InspectionTemplateItem> listTemplateItems(Long templateId);

    // ===================== 计划（管理端） =====================

    /**
     * 按周批量生成计划，唯一键 (plan_date, merchant_id) 保证重复点击不重复建。
     *
     * @return 实际新增条数
     */
    int generatePlans(Long adminId, PlanGenerateRequest request);

    List<InspectionPlan> listPlans(LocalDate planDate);

    /**
     * 巡检前 1 天提醒，返回提醒条数。
     */
    int remindTomorrow();

    // ===================== 记录（管理端录入） =====================

    /**
     * 提交巡检记录：逐项结论落库，存在不通过项时自动生成整改任务。
     */
    Long submitRecord(Long adminId, RecordSubmitRequest request);

    // ===================== 商家端 =====================

    PageResult<InspectionRecordView> merchantRecords(Long merchantId, int page, int size);

    InspectionRecordView recordDetail(Long merchantId, Long recordId);

    PageResult<RectificationView> merchantRectifications(Long merchantId, String status, int page, int size);

    RectificationView rectificationDetail(Long merchantId, Long rectificationId);

    void submitRectification(Long merchantId, Long rectificationId, RectificationSubmitRequest request);

    // ===================== 复核（管理端） =====================

    /**
     * 复核整改：通过关闭，不通过退回并重新计时（5.5.4）。
     */
    void reviewRectification(Long adminId, Long rectificationId, boolean pass, String opinion);

    /**
     * 管理端整改任务列表（按状态筛选）。
     */
    PageResult<RectificationView> adminRectifications(String status, int page, int size);

    /**
     * 管理端整改列表行：只含最近一次提交，不含全部提交记录。
     */
    PageResult<AdminRectificationSummary> adminRectificationRows(String status, int page, int size);

    /**
     * 管理端整改详情：不做商家归属过滤，返回全部提交记录。
     */
    AdminRectificationDetail adminRectificationDetail(Long rectificationId);

    /**
     * 管理端巡检记录列表：按商家、计划、结论、巡检时间范围筛选。
     */
    PageResult<AdminInspectionRecordRow> adminRecords(Long merchantId, Long planId, String result,
                                                       LocalDate start, LocalDate end, int page, int size);

    /**
     * 管理端巡检记录详情。
     */
    AdminInspectionRecordRow adminRecordDetail(Long recordId);

    // ===================== 投诉联动 =====================

    /**
     * 投诉处理措施为“整改”时生成整改任务（5.6.4）。
     */
    Long createRectificationFromComplaint(Long merchantId, Long complaintId, String problem, LocalDateTime deadline);
}
