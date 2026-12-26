-- =====================================================================
-- 管理端后端缺口补齐 · 增量迁移脚本
-- 适用：已执行 merchant_mgmt_schema.sql 的已有数据库
-- 说明：新库直接执行主建表脚本即可，无需再跑本脚本；主脚本已包含以下变更。
-- 数据库：MySQL 8.0+
--
-- 安全模式兼容（sql_safe_updates=1 / MySQL Workbench Safe Updates / 部分客户端默认开启）：
--   1. 数据迁移 UPDATE 使用单表 + 相关 EXISTS 子查询，WHERE 直接限定主键范围
--      （p.id > 0，雪花 ID 恒为正）与 status，不依赖多表 JOIN 的列与列比较；
--   2. 建列与建唯一索引都是可重复执行的：已存在则跳过，有重复 plan_id 时跳过索引并打印提示；
--   3. 不关闭 sql_safe_updates，不要求 SUPER/SYSTEM_VARIABLES_ADMIN 权限；
--   4. 预检查查询保留在文件末尾，只读，可在执行前单独运行。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. admin.token_version：令牌版本，停用/改密/重置密码时 +1，旧令牌立即失效
--    注意：增加后旧管理员令牌缺少 tv 声明，全部失效，需重新登录
--    可重复执行：列已存在时跳过。
-- ---------------------------------------------------------------------
SET @col_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'admin' AND COLUMN_NAME = 'token_version'
);
SET @sql_add_col := IF(@col_exists = 0,
    'ALTER TABLE `admin` ADD COLUMN `token_version` INT NOT NULL DEFAULT 1 COMMENT ''令牌版本：改密/停用/重置密码时+1，旧令牌立即失效'' AFTER `deleted`',
    'SELECT ''admin.token_version 已存在，跳过'' AS info');
PREPARE stmt FROM @sql_add_col;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------
-- 2. 巡检计划状态收敛：一条计划只对应一条巡检记录，取消 EXECUTED 状态
--    历史 EXECUTED 数据迁移规则：
--      - 已有记录且记录为 FAIL：整改任务存在且未闭环 => RECTIFYING，否则 CLOSED
--      - 已有记录且记录为 PASS：CLOSED
--      - 无记录：WAIT_EXEC
--    安全模式兼容：sql_safe_updates=1 下，UPDATE 的 WHERE 必须使用 KEY 列。
--    之前“UPDATE p JOIN (...先算目标状态...) t ON t.id=p.id WHERE p.id=t.id”
--    的写法依赖列与列比较，在空表/数据分布不同时优化器可能不认为命中了索引，
--    仍会报 1175；因此这里改成单表 UPDATE + 相关 EXISTS 子查询，
--    WHERE 直接写主键范围 p.id > 0（雪花 ID 恒为正）与 status。
--    已在本机 MySQL 8.0.37、sql_safe_updates=1 下用空表与有数据两种场景验证通过。
--    可重复执行：非 EXECUTED 计划不会被改动。
-- ---------------------------------------------------------------------
START TRANSACTION;

UPDATE `inspection_plan` p
SET p.`status` = CASE
    WHEN NOT EXISTS (
        SELECT 1 FROM `inspection_record` r WHERE r.`plan_id` = p.`id`
    ) THEN 'WAIT_EXEC'
    WHEN EXISTS (
        SELECT 1 FROM `inspection_record` r
        WHERE r.`plan_id` = p.`id` AND r.`result` = 'FAIL'
    ) AND EXISTS (
        SELECT 1 FROM `inspection_record` r
        JOIN `rectification` f ON f.`source_type` = 'INSPECTION' AND f.`source_id` = r.`id`
        WHERE r.`plan_id` = p.`id` AND r.`result` = 'FAIL' AND f.`status` <> 'CLOSED'
    ) THEN 'RECTIFYING'
    ELSE 'CLOSED'
END
WHERE p.`id` > 0 AND p.`status` = 'EXECUTED';

COMMIT;

-- ---------------------------------------------------------------------
-- 3. 巡检记录 plan_id 唯一索引（一条计划只对应一条记录）
--    临时巡检 plan_id 为 NULL，MySQL 唯一索引允许多个 NULL，不受影响。
--    先查重复，只有不存在重复且索引缺失时才建唯一索引；有重复则跳过并打印提示，
--    由人工按“预检查 1”处理后再重跑本脚本。脚本不会因重复数据中断。
-- ---------------------------------------------------------------------
SET @dup_plan_count := (
    SELECT COUNT(*) FROM (
        SELECT `plan_id`
        FROM `inspection_record`
        WHERE `plan_id` IS NOT NULL
        GROUP BY `plan_id`
        HAVING COUNT(*) > 1
    ) dup
);
SET @uk_exists := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'inspection_record' AND INDEX_NAME = 'uk_record_plan'
);
SET @sql_add_uk := CASE
    WHEN @uk_exists > 0 THEN 'SELECT ''inspection_record.uk_record_plan 已存在，跳过'' AS info'
    WHEN @dup_plan_count > 0 THEN 'SELECT ''存在同一 plan_id 的多条巡检记录，已跳过唯一索引；请先运行预检查 1 定位并人工处理，再重跑本脚本'' AS info'
    ELSE 'ALTER TABLE `inspection_record` ADD UNIQUE KEY `uk_record_plan` (`plan_id`)'
END;
PREPARE stmt FROM @sql_add_uk;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------
-- 4. 注释同步（仅注释，幂等；不改列类型与默认值以外的数据）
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

-- =====================================================================
-- 预检查（只读，可选；执行迁移前后都可运行）
-- =====================================================================

-- 预检查 1：返回同一 plan_id 的重复记录，结果应为空；不为空需先人工处理再建唯一索引
SELECT `plan_id`, COUNT(*) AS cnt
FROM `inspection_record`
WHERE `plan_id` IS NOT NULL
GROUP BY `plan_id`
HAVING COUNT(*) > 1;

-- 预检查 2：迁移后仍为 EXECUTED 的计划清单，结果应为空
SELECT p.`id` AS plan_id, p.`status` AS plan_status
FROM `inspection_plan` p
WHERE p.`status` = 'EXECUTED';

-- 预检查 3：计划与关联记录/整改的状态一致性清单，用于人工核对迁移结果
SELECT p.`id` AS plan_id, p.`status` AS plan_status, r.`id` AS record_id, r.`result`,
       f.`id` AS rectification_id, f.`status` AS rectification_status
FROM `inspection_plan` p
LEFT JOIN `inspection_record` r ON r.`plan_id` = p.`id`
LEFT JOIN `rectification` f ON f.`source_type` = 'INSPECTION' AND f.`source_id` = r.`id`
ORDER BY p.`id`;
