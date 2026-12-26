package team1.merchant.shop.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端入驻申请详情（从该申请版本的 snapshot 解析，不读当前商家档案）。
 *
 * @param status            本次申请状态
 * @param snapshotAvailable 快照是否成功解析；解析失败时为 false，其余元数据仍返回
 * @param snapshotWarning   快照解析失败时的提示，成功时为 null
 * @param auditItems        待审核项定义（application_item）+ 本次提交的取值
 * @param auditResults      该版本的逐项审核结果（application_audit_item）
 */
public record ApplicationDetailView(
        Long merchantId,
        String merchantStatus,
        Long applicationId,
        Integer submitVersion,
        String status,
        LocalDateTime submitTime,
        LocalDateTime auditTime,
        String auditOpinion,
        Long auditorId,
        String auditorName,
        String shopName,
        String operatorName,
        String idCard,
        String contactPhone,
        String categoryCode,
        String areaCode,
        String intro,
        String address,
        String stallMark,
        BigDecimal lng,
        BigDecimal lat,
        List<QualificationView> qualifications,
        List<AuditItemDefView> auditItems,
        List<AuditResultView> auditResults,
        boolean snapshotAvailable,
        String snapshotWarning
) {

    /**
     * 由 admin 层聚合补入审核人姓名，shop 模块本身不查询 admin 表。
     */
    public static ApplicationDetailView of(ApplicationDetailView source, String auditorName) {
        return new ApplicationDetailView(source.merchantId(), source.merchantStatus(), source.applicationId(),
                source.submitVersion(), source.status(), source.submitTime(), source.auditTime(),
                source.auditOpinion(), source.auditorId(), auditorName, source.shopName(),
                source.operatorName(), source.idCard(), source.contactPhone(), source.categoryCode(),
                source.areaCode(), source.intro(), source.address(), source.stallMark(), source.lng(),
                source.lat(), source.qualifications(), source.auditItems(), source.auditResults(),
                source.snapshotAvailable(), source.snapshotWarning());
    }

    public record QualificationView(
            String qualType,
            Long fileId,
            String certNo,
            LocalDate expireDate
    ) {
    }

    /**
     * 待审核资料项定义与当前提交取值。
     *
     * @param value    文本值（TEXT / PHONE / ID_CARD 等），FILE 项为空
     * @param fileId   资质文件 ID（FILE 项），其余为空
     * @param certNo   证件编号（资质项）
     * @param expireDate 有效期（资质项）
     */
    public record AuditItemDefView(
            Long itemId,
            String itemGroup,
            String itemCode,
            String itemName,
            String valueType,
            boolean required,
            Integer maxLength,
            int sortNo,
            String value,
            Long fileId,
            String certNo,
            LocalDate expireDate
    ) {
    }

    /**
     * 逐项审核结果。itemId 已由后端按 itemCode 补齐（旧记录 item_id 为空的情况）。
     */
    public record AuditResultView(
            Long itemId,
            String itemGroup,
            String itemCode,
            String itemName,
            String result,
            String opinion,
            Integer sortNo
    ) {
    }
}
