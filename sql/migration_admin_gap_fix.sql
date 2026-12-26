-- =====================================================================
-- 管理端后端缺口补齐 · 增量迁移脚本
-- 适用：已执行 merchant_mgmt_schema.sql 的已有数据库
-- 说明：新库直接执行主建表脚本即可，无需再跑本脚本；主脚本已包含以下变更。
-- 数据库：MySQL 8.0+
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. admin.token_version：令牌版本，停用/改密/重置密码时 +1，旧令牌立即失效
--    注意：增加后旧管理员令牌缺少 tv 声明，全部失效，需重新登录
-- ---------------------------------------------------------------------
ALTER TABLE `admin`
  ADD COLUMN `token_version` INT NOT NULL DEFAULT 1
  COMMENT '令牌版本：改密/停用/重置密码时+1，旧令牌立即失效'
  AFTER `deleted`;

-- ---------------------------------------------------------------------
-- 2. 巡检计划状态收敛：一条计划只对应一条巡检记录，取消 EXECUTED 状态
--    先把历史 EXECUTED 数据迁移到 RECTIFYING 或 CLOSED：
--      - 已有记录且记录为 FAIL：整改任务存在且未闭环 => RECTIFYING，否则 CLOSED
--      - 已有记录且记录为 PASS：CLOSED
--      - 无记录：WAIT_EXEC
--    执行前建议先备份，并运行末尾的检查查询确认结果。
-- ---------------------------------------------------------------------
UPDATE `inspection_plan` p
LEFT JOIN `inspection_record` r ON r.`plan_id` = p.`id`
LEFT JOIN `rectification` f ON f.`source_type` = 'INSPECTION' AND f.`source_id` = r.`id`
SET p.`status` = CASE
    WHEN r.`id` IS NULL THEN 'WAIT_EXEC'
    WHEN r.`result` = 'FAIL' AND f.`id` IS NOT NULL AND f.`status` <> 'CLOSED' THEN 'RECTIFYING'
    WHEN r.`result` = 'FAIL' THEN 'CLOSED'
    ELSE 'CLOSED'
END
WHERE p.`status` = 'EXECUTED';

-- ---------------------------------------------------------------------
-- 3. 巡检记录 plan_id 唯一索引（一条计划只对应一条记录）
--    执行前必须先检查是否存在同一 plan_id 的多条记录；存在则需人工处理后才可建索引。
--    临时巡检 plan_id 为 NULL，MySQL 唯一索引允许多个 NULL，不受影响。
-- ---------------------------------------------------------------------
-- 预检查：返回重复的 plan_id 与条数，结果应为空
SELECT `plan_id`, COUNT(*) AS cnt
FROM `inspection_record`
WHERE `plan_id` IS NOT NULL
GROUP BY `plan_id`
HAVING COUNT(*) > 1;

-- 预检查：返回计划为 EXECUTED 但关联记录状态不一致的清单（用于人工核对迁移结果）
SELECT p.`id` AS plan_id, p.`status` AS plan_status, r.`id` AS record_id, r.`result`,
       f.`id` AS rectification_id, f.`status` AS rectification_status
FROM `inspection_plan` p
LEFT JOIN `inspection_record` r ON r.`plan_id` = p.`id`
LEFT JOIN `rectification` f ON f.`source_type` = 'INSPECTION' AND f.`source_id` = r.`id`
WHERE p.`status` = 'EXECUTED';

-- 确认无重复后执行：
ALTER TABLE `inspection_record`
  ADD UNIQUE KEY `uk_record_plan` (`plan_id`);

-- ---------------------------------------------------------------------
-- 4. 注释同步（仅注释）
-- ---------------------------------------------------------------------
ALTER TABLE `inspection_plan`
  MODIFY COLUMN `status` varchar(20) NOT NULL DEFAULT 'WAIT_EXEC'
  COMMENT '状态：WAIT_EXEC-待执行 RECTIFYING-整改中 CLOSED-已闭环（一条计划只对应一条巡检记录，已取消 EXECUTED）';

ALTER TABLE `audit_log`
  MODIFY COLUMN `operator_role` varchar(20) NOT NULL DEFAULT 'ADMIN'
  COMMENT '操作人角色：ADMIN/USER/MERCHANT/SYSTEM/ANONYMOUS（登录失败时为 ANONYMOUS）',
  MODIFY COLUMN `module` varchar(30) NOT NULL
  COMMENT '所属模块：AUTH-登录登出 ADMIN_ACCOUNT-管理员账号 MERCHANT_AUDIT-商家审核 MERCHANT_PROFILE-商家档案 ANNOUNCEMENT_TASK-公告任务 INSPECTION-巡检 COMPLAINT-投诉处理 USER-用户管理 AUDIT_LOG-审计日志 FILE-文件访问',
  MODIFY COLUMN `action` varchar(50) NOT NULL
  COMMENT '操作类型：CREATE/UPDATE/DELETE/PUBLISH/WITHDRAW/AUDIT/STOP/RESUME/EXPORT/VIEW/HANDLE/LOGIN/LOGOUT/CHANGE_PASSWORD/RESET_PASSWORD';

ALTER TABLE `upload_file`
  MODIFY COLUMN `biz_type` varchar(30) NOT NULL
  COMMENT '业务类型：PRODUCT_IMAGE-菜品图 AVATAR-头像 ANNOUNCEMENT_IMAGE-公告图片 QUALIFICATION-资质材料 COMPLAINT-投诉凭证 RECTIFICATION-整改材料 TASK-任务材料 INSPECTION-巡检照片';
