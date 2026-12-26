package team1.merchant.content.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.content.dto.AdminTaskRow;
import team1.merchant.content.dto.TaskCardView;
import team1.merchant.content.dto.TaskDetailView;
import team1.merchant.content.dto.TaskPublishRequest;
import team1.merchant.content.dto.TaskReceiverDetailView;
import team1.merchant.content.dto.TaskReceiverView;
import team1.merchant.content.dto.TaskSubmitRequest;

/**
 * 任务服务（4.8.2、5.4.2、BR-29）。
 *
 * <p>比公告多出截止时间、提交与审核：可多次提交，以最后一次为准；逾期单独标记。</p>
 */
public interface TaskService {

    /**
     * 下发任务：展开接收明细并发站内消息。
     */
    Long publish(Long publisherId, TaskPublishRequest request);

    PageResult<TaskCardView> merchantList(Long merchantId, String status, int page, int size);

    TaskDetailView merchantDetail(Long merchantId, Long taskId);

    /**
     * 商家提交材料：截止时间后拒绝提交，可多次提交。
     */
    void submit(Long merchantId, Long taskId, TaskSubmitRequest request);

    /**
     * 管理员审核：结论以最新一条提交记录为准（D-08）。
     */
    void review(Long adminId, Long taskId, Long receiverId, boolean pass, String opinion);

    /**
     * 逾期标记：超过截止时间未提交，返回标记条数（每小时）。
     */
    int markOverdue();

    /**
     * 管理端查看某任务的提交情况（已提交/未提交/已驳回/已逾期）。
     */
    PageResult<TaskReceiverView> taskReceivers(Long taskId, int page, int size);

    /**
     * 关闭任务：关闭后不再接收新提交。
     */
    void close(Long taskId);

    // ===================== 管理端 =====================

    /**
     * 管理端任务列表/详情：按状态筛选，返回接收与提交统计。
     */
    PageResult<AdminTaskRow> adminList(String status, int page, int size);

    AdminTaskRow adminDetail(Long taskId);

    /**
     * 管理端任务接收详情：任务信息、接收者信息与全部提交记录。
     */
    TaskReceiverDetailView receiverDetail(Long taskId, Long receiverId);

    /**
     * 一键催办：仅对 WAIT_SUBMIT（含已逾期未提交）的接收者发站内消息，返回发送条数。
     */
    int remind(Long taskId);
}
