package team1.merchant.complaint.dto;

/**
 * 管理端投诉计数（按当前筛选条件统计，不含状态条件的计数用于页签）。
 */
public record AdminComplaintStats(
        long total,
        long waitAccept,
        long processing,
        long waitConfirm,
        long closed,
        long acceptOverdue,
        long handleOverdue,
        long dueSoon
) {
}
