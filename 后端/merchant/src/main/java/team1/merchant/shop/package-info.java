/**
 * 商家域（shop）模块。
 *
 * <p>包名约定：根包 {@code team1.merchant}，业务域一律用<b>字母数不重复</b>的短名，避免
 * 出现 {@code team1.merchant.merchant} 这种叠加。当前约定：</p>
 *
 * <pre>
 * team1.merchant.common      公共（响应、错误码、异常、审计、安全上下文）
 * team1.merchant.infra       基础设施（Redis、MQ、文件、微信、短信）
 * team1.merchant.auth        认证（登录、令牌、身份切换）
 * team1.merchant.account     账号与用户档案
 * team1.merchant.shop        商家域（入驻、营业状态、位置、资质、二维码）  ← 本包
 * team1.merchant.catalog     商品与菜单
 * team1.merchant.order       订单
 * team1.merchant.notify      通知
 * team1.merchant.complaint   投诉
 * team1.merchant.content     公告与任务
 * team1.merchant.inspection  巡检与整改
 * team1.merchant.admin       管理端
 * team1.merchant.stats       统计
 * </pre>
 *
 * <p>包内仍按 Controller—Service—Mapper—Entity 闭环组织，跨模块只注入对方 Service 接口。</p>
 */
package team1.merchant.shop;
