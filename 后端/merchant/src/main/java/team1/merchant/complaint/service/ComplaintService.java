package team1.merchant.complaint.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.complaint.dto.AdminComplaintRow;
import team1.merchant.complaint.dto.AdminComplaintStats;
import team1.merchant.complaint.dto.ComplaintCardView;
import team1.merchant.complaint.dto.ComplaintDetailView;
import team1.merchant.complaint.dto.ComplaintHandleRequest;
import team1.merchant.complaint.dto.ComplaintSubmitRequest;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/**
 * 投诉服务（3.8、2.3.4、5.6）。
 *
 * <p>时限在提交时算好写入 {@code accept_deadline} / {@code handle_deadline}，
 * “是否超时”退化成一次比较，不做批量刷字段的定时任务（6.9）。</p>
 */
public interface ComplaintService {

    // ===================== 用户 =====================

    Long submit(Long accountId, ComplaintSubmitRequest request);

    PageResult<ComplaintCardView> myList(Long accountId, String status, int page, int size);

    ComplaintDetailView myDetail(Long accountId, Long complaintId);

    /**
     * 确认解决或仍有问题（重开一次，BR-37）。
     */
    void confirm(Long accountId, Long complaintId, boolean resolved, String remark);

    void withdraw(Long accountId, Long complaintId);

    // ===================== 商家 =====================

    PageResult<ComplaintCardView> merchantList(Long merchantId, String status, int page, int size);

    ComplaintDetailView merchantDetail(Long merchantId, Long complaintId);

    /**
     * 商家申诉：7 天内一次，复核结论为最终结论（BR-38）。
     */
    void appeal(Long merchantId, Long complaintId, String reason);

    // ===================== 管理端（由 admin 模块调用） =====================

    PageResult<ComplaintCardView> adminList(String status, String type, Long merchantId,
                                            LocalDate start, LocalDate end, int page, int size);

    /**
     * 管理端投诉列表（带 accountId）：sort=urgent 时按“已超时 → 6 小时内即将到期 → 其余”排序，
     * 仅 WAIT_ACCEPT（受理时限）/ PROCESSING（处理时限）参与紧急排序。
     */
    PageResult<AdminComplaintRow> adminRows(String status, String type, Long merchantId,
                                            LocalDate start, LocalDate end, String sort, int page, int size);

    /**
     * 管理端投诉计数：待受理、处理中、待确认、已关闭、受理超时、处理超时、6 小时内即将到期。
     */
    AdminComplaintStats adminStats(String type, Long merchantId, LocalDate start, LocalDate end);

    /**
     * 管理端投诉所属账号（用于聚合用户昵称）。
     */
    Long adminAccountId(Long complaintId);

    /**
     * 某账号的投诉数（批量，用户管理列表/详情使用）。
     */
    Map<Long, Long> countByAccountIds(Collection<Long> accountIds);

    ComplaintDetailView adminDetail(Long complaintId);

    void accept(Long adminId, Long complaintId);

    void handle(Long adminId, Long complaintId, ComplaintHandleRequest request);

    /**
     * 申诉复核：结论为最终结论，不可再次申诉。
     */
    void reviewAppeal(Long adminId, Long complaintId, String opinion);

    /**
     * 待用户确认超过 7 天自动关闭，返回处理条数。
     */
    int autoCloseExpired();
}
