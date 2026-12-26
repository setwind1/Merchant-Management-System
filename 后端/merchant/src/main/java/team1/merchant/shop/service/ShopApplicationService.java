package team1.merchant.shop.service;

import team1.merchant.shop.dto.ApplicationAuditRequest;
import team1.merchant.shop.dto.ApplicationDetailView;
import team1.merchant.shop.dto.ApplicationResponse;
import team1.merchant.shop.dto.ApplicationSubmitRequest;
import team1.merchant.shop.dto.PendingApplicationView;
import team1.merchant.common.api.PageResult;

import java.util.List;

/**
 * 入驻申请服务（2.3.1、4.1、5.2）。
 *
 * <p>申请版本归 shop 模块所有；管理端的审核入口在 admin 模块（第 4 步），
 * 但审核动作本身在这里实现，admin 只做鉴权与转发。</p>
 */
public interface ShopApplicationService {

    /**
     * 提交入驻资料：首次创建商家档案，驳回后重新提交生成新版本。
     */
    ApplicationResponse submit(Long accountId, ApplicationSubmitRequest request);

    /**
     * 查看当前入驻状态与最新版本的逐项结果（4.1.3）。
     */
    ApplicationResponse current(Long accountId);

    /**
     * 历史版本与历次审核意见（4.1.4、5.2.3）。
     */
    List<ApplicationResponse> history(Long accountId);

    /**
     * 逐项审核：全部通过则转休息中，否则驳回并回写不通过项意见（BR-30）。
     *
     * @param adminId 审核人 admin.id
     */
    ApplicationDetailView audit(Long adminId, Long applicationId, ApplicationAuditRequest request);

    /**
     * 管理端待审核列表（5.2.1）。
     */
    PageResult<PendingApplicationView> pending(int page, int size);

    /**
     * 管理端查看某个申请版本：按该版本的 snapshot 展示资料、资质与逐项审核结果（5.2.2）。
     */
    ApplicationDetailView adminDetail(Long applicationId);

    /**
     * 管理端查看某商家的历次申请版本（含逐项审核结果），按版本号倒序。
     */
    List<ApplicationDetailView> adminHistory(Long merchantId);
}
