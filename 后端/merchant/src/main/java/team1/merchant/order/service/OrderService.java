package team1.merchant.order.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.order.dto.CreateOrderRequest;
import team1.merchant.order.dto.OrderCardView;
import team1.merchant.order.dto.OrderCreatedView;
import team1.merchant.order.dto.OrderDailySummary;
import team1.merchant.order.dto.OrderDetailView;

import java.time.LocalDate;
import java.util.List;

/**
 * 订单服务：下单、状态机、取消、取餐、超时（3.4、3.6、4.6、6.2、6.5）。
 *
 * <p>所有状态变更走同一个 {@code transition} 方法：校验转移表 → 条件更新（带 status 条件）
 * → 影响行数判断 → 写操作日志 → 失效队列缓存。</p>
 */
public interface OrderService {

    // ===================== 下单 =====================

    /**
     * 创建订单：幂等令牌 → 商家可接单 → 在途订单校验 → 商品与选项二次校验 →
     * 发取餐号 → 写单与明细 → 写日志（6.1）。
     */
    OrderCreatedView create(Long accountId, CreateOrderRequest request);

    // ===================== 查询 =====================

    OrderDetailView userDetail(Long accountId, Long orderId);

    /**
     * 用户订单列表。
     *
     * @param group active-进行中，history-历史，其它-全部
     */
    PageResult<OrderCardView> userList(Long accountId, String group, int page, int size);

    OrderDetailView merchantDetail(Long merchantId, Long orderId);

    /**
     * 管理端按订单 ID 查看详情：只校验订单存在，不做用户/商家归属过滤（仅供管理端投诉处理等场景）。
     */
    OrderDetailView adminDetail(Long orderId);

    /**
     * 批量统计账号的订单数（用户管理列表/详情展示用）。
     */
    java.util.Map<Long, Long> countByAccountIds(java.util.Collection<Long> accountIds);

    /**
     * 商家订单列表；{@code accountId} 非空时返回该用户在该商家的进行中订单（4.6.6 同人展开）。
     */
    PageResult<OrderCardView> merchantList(Long merchantId, String status, Long accountId, int page, int size);

    // ===================== 商家操作 =====================

    void accept(Long merchantId, Long operatorAccountId, Long orderId);

    void reject(Long merchantId, Long operatorAccountId, Long orderId, String reason);

    void makeDone(Long merchantId, Long operatorAccountId, Long orderId);

    void pickup(Long merchantId, Long operatorAccountId, Long orderId);

    // ===================== 取消 =====================

    /**
     * 用户直接取消：仅待确认订单（BR-06）。
     */
    void userCancel(Long accountId, Long orderId, String reason);

    /**
     * 用户申请取消：制作中订单，只写申请不取消（BR-07）。
     */
    void applyCancel(Long accountId, Long orderId, String reason);

    void agreeCancel(Long merchantId, Long operatorAccountId, Long orderId);

    void refuseCancel(Long merchantId, Long operatorAccountId, Long orderId, String reason);

    // ===================== 超时（MQ 与定时扫描共用） =====================

    /**
     * 待确认超时取消（BR-08），幂等：状态已变化直接返回。
     */
    void cancelAcceptTimeout(Long orderId);

    /**
     * 待取餐超时自动完成（BR-15），幂等。
     */
    void completePickupTimeout(Long orderId);

    /**
     * 扫描并取消超时的待确认订单（定时扫描兜底，9.4），返回处理条数。
     */
    int cancelOverdueAcceptOrders();

    /**
     * 扫描并自动完成超时的待取餐订单，返回处理条数。
     */
    int completeOverduePickupOrders();

    /**
     * 按完成时间汇总某一天的订单口径（供 stats 模块归档）。
     */
    OrderDailySummary summarize(Long merchantId, LocalDate statDate);

    /**
     * 某天有已完成订单的商家 ID 列表（供日汇总任务遍历）。
     */
    List<Long> merchantsWithOrders(LocalDate statDate);
}
