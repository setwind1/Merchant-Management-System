-- =====================================================================
-- 商户管理系统 · MySQL 8.0 建表脚本（仅 DDL，不含初始化数据）
-- ---------------------------------------------------------------------
-- 依据文档：
--   《商户管理系统功能规格说明书》V1.3
--   《商户管理系统技术设计说明书》V1.1
-- 数据库：MySQL 8.0  /  InnoDB  /  utf8mb4  /  utf8mb4_0900_ai_ci
-- ---------------------------------------------------------------------
-- 本次版本说明（2026-12-26）：同步管理端后端缺口补齐
--   - admin.token_version 令牌版本列
--   - inspection_plan 取消 EXECUTED；inspection_record.plan_id 唯一索引 uk_record_plan
--   - audit_log 注释：operator_role 增加 ANONYMOUS、module 增加 ADMIN_ACCOUNT、action 增加相关值
--   - upload_file.biz_type 注释增加 ANNOUNCEMENT_IMAGE、INSPECTION
--   - 字典种子见 sql/seed_sys_dict.sql；入驻资料项由后端 ApplicationItemInitializer 启动补齐
--   - 已有数据库升级请执行 sql/migration_admin_gap_fix.sql（内含数据预检查）
-- ---------------------------------------------------------------------
-- 全局约定（对应技术设计说明书 5.2 ~ 5.5）
--   1. 主键 bigint 雪花 ID，由应用生成，不使用自增；返回前端统一转字符串。
--   2. 金额 decimal(10,2)，禁止 float / double。
--   3. 时间 datetime(3) 毫秒精度，应用层统一 Asia/Shanghai。
--   4. 状态 varchar 存英文大写枚举名，注释给出中文对照，不用数字编码。
--   5. 逻辑删除 deleted 只加在需要软删的主数据表；“明细 / 流水 / 留痕”表
--      只追加不修改，不带 deleted。乐观锁 version 加在所有需要条件更新的表
--      上，与 deleted 不强制成对（如 order_shortage、task_receiver）。
--   6. 不建外键约束，表间关系由服务层保证，只建索引（5.4）。
--   7. 手机号：用户手机号按“密文列 + 哈希列”存储（技术设计 4.4.3），
--      account.phone_cipher 存 AES-256-GCM 密文、phone_hash 存 SHA-256 并
--      建唯一索引，查询前先算哈希。身份证号同样加密（id_card_cipher）。
--      商家对外联系电话 merchant_profile.contact_phone 为明文：它属于公开的
--      经营信息、需在用户端一键拨号，不在 6.4“手机号脱敏”的范围内。
--      投诉表 complaint.contact_phone 为用户主动填写、仅管理员可见的联系
--      方式，不是账号手机号，同样按明文存储。
--   8. 字段类型统一口径（避免同类信息多种存法）：
--      a) 结构化快照、参数、ID 或名称列表一律用 json 类型（snapshot、
--         before_snapshot / after_snapshot、params、scope_value、images、
--         file_ids、photo_ids、attachments），不用 varchar 拼 JSON；
--      b) 公开图片（菜品主图、商家头像、用户头像）直接存可访问 URL；
--         私有文件（资质、投诉凭证、整改材料、巡检照片）只存
--         upload_file.id（单个用 *_file_id，多个用 *_ids），由后端签发
--         临时地址，不存公开路径；
--      c) 枚举与状态一律 varchar，不用 tinyint 编码，便于直接查库排查。
--   9. 状态唯一来源：订单状态以 orders.status 为准，order_shortage.status
--      只表示缺料流程自身的结论，两者由同一个服务方法在同一事务内同步写入。
--      订单明细的金额、件数、制作时长聚合只统计 order_item.status = 'NORMAL'
--      的行；缺料减项或换菜后作废的行保留用于追溯，不参与任何统计。
--      改单（减项 / 换菜）时必须在同一事务内按 status = 'NORMAL' 的明细重算
--      orders.total_amount 与 orders.item_count，否则订单详情页会出现“明细
--      合计与应付金额对不上”。product.sales_count 只在订单完成时累加，
--      改单不追溯扣减（销量是“完成”口径）。
--  10. 营业日 biz_date 取“商家营业日”而非自然日：以该商家当日开始营业时间
--      为界，跨零点营业（如 22:00—次日 02:00）时次日凌晨的订单仍计入前一
--      营业日，保证取餐号与营业统计在同一营业日内连续。
--  11. 以下对象刻意不落库，由 Redis / 本地存储 / 实时聚合承担：
--      - 排队计数与预计等待：按订单状态实时聚合（BR-11），不设计数器表
--      - 购物车：小程序本地暂存 24 小时（3.4.1）
--      - 短信验证码、令牌黑名单、下单幂等键、队列与菜单缓存、接口限流、
--        在线状态：Redis（技术设计 5.6）
--      - 商品自动售空：由必选组缺料实时推导（7.5），仅 sold_out_date
--        记录商家手动售空
--  12. 命名：全小写下划线，无表前缀；索引前缀 uk_ / idx_。
-- =====================================================================

SET NAMES utf8mb4;
SET time_zone = '+08:00';

CREATE DATABASE IF NOT EXISTS `merchant_mgmt`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `merchant_mgmt`;


-- =====================================================================
-- 一、账号与档案（14 张表：账号 / 用户档案 / 商家档案 / 资质 / 入驻资料项 /
--     入驻申请与逐项审核 / 变更留痕 / 营业时段 / 小程序码 / 取餐号 / 管理员）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. account 账号
--    账号层：openid 唯一标识，管手机号、账号状态与身份切换（2.1、7.1.2）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `account`;
CREATE TABLE `account` (
  `id`             bigint       NOT NULL                COMMENT '主键，雪花ID',
  `openid`         varchar(64)  NOT NULL                COMMENT '微信openid，账号唯一标识（仅内部使用，不对外展示）',
  `unionid`        varchar(64)  DEFAULT NULL            COMMENT '微信unionid，仅内部匹配使用',
  `phone_cipher`   varchar(512) DEFAULT NULL            COMMENT '手机号密文（AES-256-GCM，Base64）',
  `phone_hash`     char(64)     DEFAULT NULL            COMMENT '手机号SHA-256哈希，唯一索引与精确查询用',
  `phone_bind_time` datetime(3) DEFAULT NULL            COMMENT '手机号绑定时间',
  `status`         varchar(20)  NOT NULL DEFAULT 'NORMAL' COMMENT '账号状态：NORMAL-正常 BANNED-封禁 CLOSED-已注销',
  `status_reason`  varchar(255) DEFAULT NULL            COMMENT '状态原因（封禁原因对用户可见）',
  `status_time`    datetime(3)  DEFAULT NULL            COMMENT '状态变更时间',
  `last_role`      varchar(20)  DEFAULT NULL            COMMENT '上次使用的身份：USER-用户 MERCHANT-商家',
  `last_login_time` datetime(3) DEFAULT NULL            COMMENT '最近登录时间',
  `deleted`        tinyint      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0-正常 1-已删除',
  `version`        int          NOT NULL DEFAULT 1      COMMENT '乐观锁版本号',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '注册时间',
  `update_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_openid` (`openid`),
  UNIQUE KEY `uk_account_phone_hash` (`phone_hash`),
  KEY `idx_account_status` (`status`),
  KEY `idx_account_last_login` (`last_login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='账号：微信唯一账号，承载手机号、账号状态与身份切换';

-- ---------------------------------------------------------------------
-- 2. user_profile 用户档案
--    档案层之一：昵称、头像、性别、常用备注（3.1.2 表9）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `user_profile`;
CREATE TABLE `user_profile` (
  `id`            bigint       NOT NULL                COMMENT '主键，雪花ID',
  `account_id`    bigint       NOT NULL                COMMENT '所属账号ID，一个账号一份用户档案',
  `nickname`      varchar(64)  NOT NULL                COMMENT '昵称，缺省为“微信用户+随机四位”',
  `avatar`        varchar(500) DEFAULT NULL            COMMENT '头像URL，缺省为系统默认头像',
  `gender`        varchar(10)  NOT NULL DEFAULT 'UNKNOWN' COMMENT '性别：UNKNOWN-保密 MALE-男 FEMALE-女',
  `common_remark` varchar(255) DEFAULT NULL            COMMENT '常用备注（忌口、少辣等），不自动带入订单',
  `deleted`       tinyint      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0-正常 1-已删除',
  `version`       int          NOT NULL DEFAULT 1      COMMENT '乐观锁版本号',
  `create_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_profile_account` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户档案：昵称、头像、性别、常用备注';

-- ---------------------------------------------------------------------
-- 3. merchant_profile 商家档案
--    档案层之二：摊位信息、六态状态机、位置、接单与语音设置
--    状态取值对应功能规格表13 与 2.4.1 商家状态机
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_profile`;
CREATE TABLE `merchant_profile` (
  `id`            bigint       NOT NULL                COMMENT '主键，雪花ID',
  `account_id`    bigint       NOT NULL                COMMENT '所属账号ID，一个账号只对应一个商家档案',
  `shop_name`     varchar(64)  NOT NULL                COMMENT '摊车名称',
  `avatar`        varchar(500) DEFAULT NULL            COMMENT '商家头像URL（3.2.2 列表卡片、3.2.5 详情页头部展示）',
  `category_code` varchar(32)  DEFAULT NULL            COMMENT '主营品类，引用sys_dict(dict_type=MERCHANT_CATEGORY)',
  `area_code`     varchar(32)  DEFAULT NULL            COMMENT '经营区域，引用sys_dict(dict_type=BUSINESS_AREA)',
  `intro`         varchar(500) DEFAULT NULL            COMMENT '商家简介（出摊规律、特色菜品、摊位标识说明）',
  `operator_name` varchar(32)  NOT NULL                COMMENT '经营者姓名',
  `id_card_cipher` varchar(512) NOT NULL               COMMENT '经营者身份证号密文（AES-256-GCM，Base64）',
  `contact_phone` varchar(20)  NOT NULL                COMMENT '联系电话（对外展示，可一键拨号，同时用于身份核验）',
  `location_lng`  decimal(10,6) DEFAULT NULL           COMMENT '摊位经度',
  `location_lat`  decimal(10,6) DEFAULT NULL           COMMENT '摊位纬度',
  `location_address` varchar(255) DEFAULT NULL         COMMENT '摊位地址文本',
  `stall_mark`    varchar(100) DEFAULT NULL            COMMENT '摊位明显标识（如 红色遮阳棚，近地铁口）',
  `location_update_time` datetime(3) DEFAULT NULL      COMMENT '位置最后更新时间（超2小时标注，超6小时置底，BR-25）',
  `status`        varchar(20)  NOT NULL DEFAULT 'WAIT_AUDIT' COMMENT '商家状态：WAIT_AUDIT-待审核 REJECTED-已驳回 RESTING-休息中 OPEN-营业中 PAUSED-暂停接单 DISABLED-被停用',
  `status_reason` varchar(255) DEFAULT NULL            COMMENT '状态原因（停用原因，商家登录后可见）',
  `status_time`   datetime(3)  DEFAULT NULL            COMMENT '状态变更时间',
  `audit_pass_time` datetime(3) DEFAULT NULL           COMMENT '审核通过时间',
  `open_business_time` datetime(3) DEFAULT NULL        COMMENT '最近一次开始营业时间（当日出摊凭证）',
  `parallel_count` tinyint     NOT NULL DEFAULT 1      COMMENT '同时制作订单数P，预计等待计算用（默认1）',
  `buffer_minutes` tinyint     NOT NULL DEFAULT 3      COMMENT '缓冲时间B，单位分钟，预计等待计算用（默认3）',
  `voice_enabled` tinyint      NOT NULL DEFAULT 1      COMMENT '语音播报开关：1-开启 0-关闭（独立于接单状态，BR-28）',
  `quiet_start`   time         DEFAULT NULL            COMMENT '静音时段开始（可跨零点，如22:00:00）',
  `quiet_end`     time         DEFAULT NULL            COMMENT '静音时段结束（可跨零点，如08:00:00）',
  `deleted`       tinyint      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0-正常 1-已删除',
  `version`       int          NOT NULL DEFAULT 1      COMMENT '乐观锁版本号',
  `create_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '注册时间',
  `update_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_merchant_account` (`account_id`),
  KEY `idx_merchant_status` (`status`),
  KEY `idx_merchant_category` (`category_code`),
  KEY `idx_merchant_area` (`area_code`),
  KEY `idx_merchant_loc_time` (`location_update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商家档案：摊位信息、六态状态、位置、接单与语音设置';

-- ---------------------------------------------------------------------
-- 4. merchant_qualification 商家资质
--    表12 资质材料：身份证、健康证、食品经营许可证/小摊贩备案卡
--    到期前30天提醒（4.11），故单独存有效期，与入驻申请快照解耦
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_qualification`;
CREATE TABLE `merchant_qualification` (
  `id`          bigint       NOT NULL                  COMMENT '主键，雪花ID',
  `merchant_id` bigint       NOT NULL                  COMMENT '商家ID',
  `qual_type`   varchar(30)  NOT NULL                  COMMENT '资质类型：ID_CARD_FRONT-身份证正面 ID_CARD_BACK-身份证反面 HEALTH_CERT-健康证 FOOD_LICENSE-食品经营许可证 SMALL_STALL_FILING-小摊贩备案卡',
  `file_id`     bigint       DEFAULT NULL              COMMENT '资质照片，关联upload_file.id（私有文件；不存公开路径，访问时由后端签发临时地址）',
  `cert_no`     varchar(64)  DEFAULT NULL              COMMENT '证件编号',
  `expire_date` date         DEFAULT NULL              COMMENT '有效期至（健康证、许可证必填，到期前30天提醒）',
  `status`      varchar(20)  NOT NULL DEFAULT 'VALID'  COMMENT '资质状态：VALID-有效 EXPIRED-已过期',
  `deleted`     tinyint      NOT NULL DEFAULT 0        COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int          NOT NULL DEFAULT 1        COMMENT '乐观锁版本号',
  `create_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_qual_merchant` (`merchant_id`, `qual_type`),
  KEY `idx_qual_expire` (`expire_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商家资质：身份证、健康证、许可证及有效期';

-- ---------------------------------------------------------------------
-- 5. application_item 入驻资料项定义
--    4.1.2 “入驻资料按管理端配置的资料项填写”，故资料项本身可配置
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `application_item`;
CREATE TABLE `application_item` (
  `id`          bigint       NOT NULL                  COMMENT '主键，雪花ID',
  `item_group`  varchar(20)  NOT NULL                  COMMENT '资料组：SUBJECT-主体信息 BUSINESS-经营信息 QUALIFICATION-资质材料 LOCATION-位置信息',
  `item_code`   varchar(50)  NOT NULL                  COMMENT '资料项编码，程序内唯一标识',
  `item_name`   varchar(50)  NOT NULL                  COMMENT '资料项名称',
  `value_type`  varchar(20)  NOT NULL                  COMMENT '值类型：TEXT-文本 DATE-日期 FILE-图片/文件 PHONE-手机号 ID_CARD-身份证号',
  `required`    tinyint      NOT NULL DEFAULT 1        COMMENT '是否必填：1-是 0-否',
  `max_length`  int          DEFAULT NULL              COMMENT '文本最大长度',
  `sort_no`     int          NOT NULL DEFAULT 0        COMMENT '组内排序',
  `enabled`     tinyint      NOT NULL DEFAULT 1        COMMENT '是否启用：1-启用 0-停用',
  `deleted`     tinyint      NOT NULL DEFAULT 0        COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int          NOT NULL DEFAULT 1        COMMENT '乐观锁版本号',
  `create_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_code` (`item_code`),
  KEY `idx_item_group` (`item_group`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='入驻资料项定义：渲染入驻表单与作为逐项审核的项清单；本期只读配置，由开发维护，管理端不提供维护界面';

-- ---------------------------------------------------------------------
-- 6. merchant_application 入驻申请版本
--    每次提交形成独立版本（2.3.1、4.1.4、5.2.3），快照 JSON 保证可追溯
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_application`;
CREATE TABLE `merchant_application` (
  `id`             bigint        NOT NULL              COMMENT '主键，雪花ID',
  `merchant_id`    bigint        NOT NULL              COMMENT '商家ID',
  `submit_version` int           NOT NULL              COMMENT '提交版本号，从1开始递增',
  `snapshot`       json          NOT NULL              COMMENT '本次提交的整份入驻资料快照（按资料组组织的键值）',
  `status`         varchar(20)   NOT NULL DEFAULT 'WAIT_AUDIT' COMMENT '本次提交的审核状态：WAIT_AUDIT-待审核 APPROVED-已通过 REJECTED-已驳回',
  `submit_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '提交时间',
  `audit_time`     datetime(3)   DEFAULT NULL          COMMENT '审核时间',
  `auditor_id`     bigint        DEFAULT NULL          COMMENT '审核人，关联admin.id',
  `audit_opinion`  varchar(1000) DEFAULT NULL          COMMENT '总体审核意见',
  `create_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_application_ver` (`merchant_id`, `submit_version`),
  KEY `idx_application_status` (`status`, `submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='入驻申请版本：每次提交一份快照，永久保留';

-- ---------------------------------------------------------------------
-- 7. application_audit_item 逐项审核结论
--    5.2.2 每个资料项单独给出通过/不通过，不通过必须填意见
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `application_audit_item`;
CREATE TABLE `application_audit_item` (
  `id`             bigint       NOT NULL               COMMENT '主键，雪花ID',
  `application_id` bigint       NOT NULL               COMMENT '申请版本ID',
  `merchant_id`    bigint       NOT NULL               COMMENT '商家ID（冗余，便于按商家查询）',
  `item_id`        bigint       DEFAULT NULL           COMMENT '资料项ID，关联application_item.id',
  `item_group`     varchar(20)  NOT NULL               COMMENT '资料组（快照）：SUBJECT/BUSINESS/QUALIFICATION/LOCATION',
  `item_code`      varchar(50)  NOT NULL               COMMENT '资料项编码（快照）',
  `item_name`      varchar(50)  NOT NULL               COMMENT '资料项名称（快照）',
  `result`         varchar(10)  NOT NULL               COMMENT '审核结论：PASS-通过 REJECT-不通过',
  `opinion`        varchar(500) DEFAULT NULL           COMMENT '审核意见（不通过时必填，直接展示给商家）',
  `sort_no`        int          NOT NULL DEFAULT 0     COMMENT '展示顺序',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_item_app` (`application_id`, `sort_no`),
  KEY `idx_audit_item_merchant` (`merchant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='逐项审核结论：每个资料项的通过/不通过与意见，永久保留';

-- ---------------------------------------------------------------------
-- 8. merchant_change_log 商家信息变更记录
--    4.11 记录变更项、原值、新值、时间、操作账号，即时生效不审核
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_change_log`;
CREATE TABLE `merchant_change_log` (
  `id`                  bigint       NOT NULL          COMMENT '主键，雪花ID',
  `merchant_id`         bigint       NOT NULL          COMMENT '商家ID',
  `change_field`        varchar(50)  NOT NULL          COMMENT '变更字段名',
  `field_label`         varchar(50)  DEFAULT NULL      COMMENT '变更项中文名',
  `old_value`           varchar(1000) DEFAULT NULL     COMMENT '原值',
  `new_value`           varchar(1000) DEFAULT NULL     COMMENT '新值',
  `operator_account_id` bigint       DEFAULT NULL      COMMENT '操作账号ID',
  `operator_role`       varchar(20)  NOT NULL DEFAULT 'MERCHANT' COMMENT '操作身份：MERCHANT-商家 ADMIN-管理员',
  `change_time`         datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',
  `create_time`         datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_change_merchant` (`merchant_id`, `change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商家信息变更记录：字段级留痕，只追加';

-- ---------------------------------------------------------------------
-- 9. merchant_location_log 定位变更记录
--    4.3.3 记录变更时间与新老坐标；管理端修正位置也要留痕
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_location_log`;
CREATE TABLE `merchant_location_log` (
  `id`                  bigint       NOT NULL          COMMENT '主键，雪花ID',
  `merchant_id`         bigint       NOT NULL          COMMENT '商家ID',
  `old_lng`             decimal(10,6) DEFAULT NULL     COMMENT '原经度',
  `old_lat`             decimal(10,6) DEFAULT NULL     COMMENT '原纬度',
  `old_address`         varchar(255) DEFAULT NULL      COMMENT '原地址文本',
  `new_lng`             decimal(10,6) DEFAULT NULL     COMMENT '新经度',
  `new_lat`             decimal(10,6) DEFAULT NULL     COMMENT '新纬度',
  `new_address`         varchar(255) DEFAULT NULL      COMMENT '新地址文本',
  `source`              varchar(20)  NOT NULL DEFAULT 'SELF' COMMENT '变更来源：SELF-商家自主更新 ADMIN-管理员修正',
  `reason`              varchar(255) DEFAULT NULL      COMMENT '管理员修正原因（source=ADMIN时必填）',
  `operator_account_id` bigint       DEFAULT NULL      COMMENT '操作账号ID',
  `change_time`         datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',
  `create_time`         datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_loclog_merchant` (`merchant_id`, `change_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商家定位变更记录：新老坐标与变更时间，只追加';

-- ---------------------------------------------------------------------
-- 10. merchant_business_hours 营业时段
--     4.3.2 按周设置，一天可多时段；start_time > end_time 表示跨零点
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_business_hours`;
CREATE TABLE `merchant_business_hours` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `merchant_id` bigint      NOT NULL                   COMMENT '商家ID',
  `weekday`     tinyint     NOT NULL                   COMMENT '星期：1-周一 2-周二 3-周三 4-周四 5-周五 6-周六 7-周日',
  `start_time`  time        NOT NULL                   COMMENT '开始时间',
  `end_time`    time        NOT NULL                   COMMENT '结束时间（小于开始时间表示跨零点）',
  `enabled`     tinyint     NOT NULL DEFAULT 1         COMMENT '是否启用：1-启用 0-停用',
  `deleted`     tinyint     NOT NULL DEFAULT 0         COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int         NOT NULL DEFAULT 1         COMMENT '乐观锁版本号',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_hours_merchant` (`merchant_id`, `weekday`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='营业时段：按周多时段，非营业时段系统自动置休息中（BR-40）';

-- ---------------------------------------------------------------------
-- 11. merchant_qrcode 摊位小程序码
--     4.7 有效期分当日/7天/长期，重新生成后旧码立即失效（BR-27）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_qrcode`;
CREATE TABLE `merchant_qrcode` (
  `id`                bigint       NOT NULL            COMMENT '主键，雪花ID',
  `merchant_id`       bigint       NOT NULL            COMMENT '商家ID',
  `scene_code`        varchar(32)  NOT NULL            COMMENT '小程序码scene参数：商家短ID + 码版本（或随机后缀），总长≤32；扫码后用它反查本表，校验status与expire_time后才放行',
  `expire_type`       varchar(20)  NOT NULL            COMMENT '有效期类型：DAY-当日 SEVEN_DAYS-7天 LONG_TERM-长期',
  `expire_time`       datetime(3)  DEFAULT NULL        COMMENT '失效时间（长期码为空）',
  `status`            varchar(20)  NOT NULL DEFAULT 'VALID' COMMENT '状态：VALID-有效 INVALID-已失效',
  `invalid_time`      datetime(3)  DEFAULT NULL        COMMENT '失效时间',
  `image_url`         varchar(500) DEFAULT NULL        COMMENT '小程序码图片路径',
  `sign`              varchar(128) NOT NULL            COMMENT '签名，防止码被篡改或伪造',
  `creator_account_id` bigint      DEFAULT NULL        COMMENT '生成人账号ID',
  `deleted`           tinyint      NOT NULL DEFAULT 0  COMMENT '逻辑删除：0-正常 1-已删除',
  `version`           int          NOT NULL DEFAULT 1  COMMENT '乐观锁版本号',
  `create_time`       datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`       datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_qrcode_scene` (`scene_code`),
  KEY `idx_qrcode_merchant` (`merchant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='摊位小程序码：scene=商家短ID+码版本，扫码校验status与expire_time，旧码作废靠scene互不相同';

-- ---------------------------------------------------------------------
-- 12. merchant_daily_seq 取餐号发号器
--     取餐号按商家每日从 001 重新编号（3.4.4、1.3 术语），示例 A012
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_daily_seq`;
CREATE TABLE `merchant_daily_seq` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `merchant_id` bigint      NOT NULL                   COMMENT '商家ID',
  `biz_date`    date        NOT NULL                   COMMENT '营业日期',
  `prefix`      varchar(2)  NOT NULL DEFAULT 'A'       COMMENT '取餐号前缀',
  `current_seq` int         NOT NULL DEFAULT 0         COMMENT '当前已分配序号，取餐号 = prefix + 3位序号',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seq_merchant_date` (`merchant_id`, `biz_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='取餐号发号器：商家每日序号，保证同商家同日取餐号唯一';

-- ---------------------------------------------------------------------
-- 13. admin 管理员
--     5.1 不开放注册，系统初始化内置；密码BCrypt；5次失败锁定10分钟
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `admin`;
CREATE TABLE `admin` (
  `id`               bigint      NOT NULL              COMMENT '主键，雪花ID',
  `username`         varchar(50) NOT NULL              COMMENT '登录账号',
  `password_hash`    varchar(100) NOT NULL             COMMENT '密码哈希（BCrypt加盐，不存明文）',
  `real_name`        varchar(32) DEFAULT NULL          COMMENT '姓名',
  `is_super`         tinyint     NOT NULL DEFAULT 0    COMMENT '是否超级管理员：1-是（可新增管理员并分配权限）',
  `status`           varchar(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED-启用 DISABLED-停用',
  `login_fail_count` tinyint     NOT NULL DEFAULT 0    COMMENT '连续登录失败次数，达5次锁定',
  `lock_until`       datetime(3) DEFAULT NULL          COMMENT '锁定截止时间（锁定10分钟）',
  `last_login_time`  datetime(3) DEFAULT NULL          COMMENT '最近登录时间',
  `last_login_ip`    varchar(45) DEFAULT NULL          COMMENT '最近登录IP',
  `deleted`          tinyint     NOT NULL DEFAULT 0    COMMENT '逻辑删除：0-正常 1-已删除',
  `token_version`    int         NOT NULL DEFAULT 1    COMMENT '令牌版本：改密/停用/重置密码时+1，旧令牌立即失效',
  `version`          int         NOT NULL DEFAULT 1    COMMENT '乐观锁版本号',
  `create_time`      datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`      datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='管理员：账号+密码（BCrypt）+模块权限，不开放注册';

-- ---------------------------------------------------------------------
-- 14. admin_module_permission 管理员模块权限
--     5.1 按模块分配：商家审核/商家档案/公告任务/巡检/投诉/用户/审计
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `admin_module_permission`;
CREATE TABLE `admin_module_permission` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `admin_id`    bigint      NOT NULL                   COMMENT '管理员ID',
  `module`      varchar(30) NOT NULL                   COMMENT '模块：MERCHANT_AUDIT-商家审核 MERCHANT_PROFILE-商家档案 ANNOUNCEMENT_TASK-公告任务 INSPECTION-巡检 COMPLAINT-投诉处理 USER-用户管理 AUDIT_LOG-审计日志',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_module` (`admin_id`, `module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='管理员模块权限：粗粒度模块授权';


-- =====================================================================
-- 二、商品与菜单（分类 / 商品 / 选项组 / 选项）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 15. product_category 商品分类
--     4.4.1 可增删改排序，删除前须先移出商品；建议不超过10个
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `merchant_id` bigint      NOT NULL                   COMMENT '商家ID',
  `name`        varchar(30) NOT NULL                   COMMENT '分类名称',
  `sort_no`     int         NOT NULL DEFAULT 0         COMMENT '展示顺序',
  `deleted`     tinyint     NOT NULL DEFAULT 0         COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int         NOT NULL DEFAULT 1         COMMENT '乐观锁版本号',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_category_merchant` (`merchant_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商品分类：菜单左侧导航';

-- ---------------------------------------------------------------------
-- 16. product 商品
--     表14 字段；自动售空不落库，由必选组缺料实时推导（7.5）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `product`;
CREATE TABLE `product` (
  `id`             bigint       NOT NULL               COMMENT '主键，雪花ID',
  `merchant_id`    bigint       NOT NULL               COMMENT '商家ID',
  `category_id`    bigint       NOT NULL               COMMENT '所属分类ID',
  `name`           varchar(64)  NOT NULL               COMMENT '商品名称（建议不超过12字）',
  `image_url`      varchar(500) DEFAULT NULL           COMMENT '主图，用于列表与详情',
  `sales_count`    int          NOT NULL DEFAULT 0     COMMENT '累计销量（3.3.1 商品卡片展示）：订单完成时在同一事务内累加，不在菜单接口实时聚合',
  `description`    varchar(500) DEFAULT NULL           COMMENT '描述（配料、分量、口感）',
  `base_price`     decimal(10,2) NOT NULL              COMMENT '基础价格（不含任何选项加价）',
  `make_minutes`   smallint     NOT NULL DEFAULT 5     COMMENT '制作时长，单位分钟，默认5，用于预计等待',
  `sort_no`        int          NOT NULL DEFAULT 0     COMMENT '分类内展示顺序',
  `on_shelf`       tinyint      NOT NULL DEFAULT 1     COMMENT '上架状态：1-上架 0-下架（有历史订单只能下架，不可物理删除）',
  `sold_out_date`  date         DEFAULT NULL           COMMENT '手动“今日售空”的业务日期，NULL表示未售空；营业日切换后失效（不是次日零点，见后端总体设计 6.6）',
  `deleted`        tinyint      NOT NULL DEFAULT 0     COMMENT '逻辑删除：0-正常 1-已删除',
  `version`        int          NOT NULL DEFAULT 1     COMMENT '乐观锁版本号',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_product_merchant_cat` (`merchant_id`, `category_id`, `sort_no`),
  KEY `idx_product_merchant_shelf` (`merchant_id`, `on_shelf`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商品：基础价、制作时长、上下架、手动售空（自动售空实时推导不落库）';

-- ---------------------------------------------------------------------
-- 17. option_group 选项组
--     表15；类型单选/多选，必选组默认选中第一项
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `option_group`;
CREATE TABLE `option_group` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `product_id`  bigint      NOT NULL                   COMMENT '所属商品ID',
  `merchant_id` bigint      NOT NULL                   COMMENT '商家ID（冗余，便于数据隔离）',
  `name`        varchar(30) NOT NULL                   COMMENT '选项组名称（如 辣度、配菜、加料）',
  `group_type`  varchar(10) NOT NULL                   COMMENT '组类型：SINGLE-单选 MULTI-多选',
  `required`    tinyint     NOT NULL DEFAULT 1         COMMENT '是否必选：1-必选 0-可选',
  `min_select`  tinyint     NOT NULL DEFAULT 0         COMMENT '最少选几项（仅多选组使用）',
  `max_select`  tinyint     NOT NULL DEFAULT 0         COMMENT '最多选几项（仅多选组使用，0表示不限）',
  `sort_no`     int         NOT NULL DEFAULT 0         COMMENT '组内展示顺序',
  `deleted`     tinyint     NOT NULL DEFAULT 0         COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int         NOT NULL DEFAULT 1         COMMENT '乐观锁版本号',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_group_product` (`product_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='选项组：单选/多选、是否必选、最少最多选几项';

-- ---------------------------------------------------------------------
-- 18. product_option 选项
--     表15；加价可为0不可为负；缺料按天有效（4.5.1）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `product_option`;
CREATE TABLE `product_option` (
  `id`            bigint        NOT NULL               COMMENT '主键，雪花ID',
  `group_id`      bigint        NOT NULL               COMMENT '所属选项组ID',
  `product_id`    bigint        NOT NULL               COMMENT '所属商品ID（冗余，便于整菜售空推导）',
  `merchant_id`   bigint        NOT NULL               COMMENT '商家ID（冗余，便于数据隔离）',
  `name`          varchar(30)   NOT NULL               COMMENT '选项名称（如 微辣、空心菜、加煎蛋）',
  `add_price`     decimal(10,2) NOT NULL DEFAULT 0.00  COMMENT '加价金额，可为0，不可为负',
  `shortage_date` date          DEFAULT NULL           COMMENT '“今日缺料”的业务日期，NULL表示不缺料；营业日切换后失效（不是次日零点，见后端总体设计 6.6）',
  `sort_no`       int           NOT NULL DEFAULT 0     COMMENT '组内展示顺序',
  `status`        varchar(20)   NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED-启用 DISABLED-停用（被历史订单引用的选项只停用不删除）',
  `deleted`       tinyint       NOT NULL DEFAULT 0     COMMENT '逻辑删除：0-正常 1-已删除',
  `version`       int           NOT NULL DEFAULT 1     COMMENT '乐观锁版本号',
  `create_time`   datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`   datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_option_group` (`group_id`, `sort_no`),
  KEY `idx_option_product_shortage` (`product_id`, `shortage_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='选项：加价与当日缺料标记（缺料次日零点自动失效）';


-- =====================================================================
-- 三、订单（主表 / 明细 / 明细选项 / 缺料 / 变更 / 操作日志）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 19. orders 订单
--     表6 状态机；5.5 用该表做条件更新示例；BR-05/08/15/20/21
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `orders`;
CREATE TABLE `orders` (
  `id`                   bigint        NOT NULL        COMMENT '主键，雪花ID',
  `order_no`             varchar(32)   NOT NULL        COMMENT '订单号，后端生成，全局唯一',
  `merchant_id`          bigint        NOT NULL        COMMENT '商家ID',
  `account_id`           bigint        NOT NULL        COMMENT '下单账号ID',
  `user_profile_id`      bigint        DEFAULT NULL    COMMENT '下单用户档案ID',
  `user_nickname`        varchar(64)   DEFAULT NULL    COMMENT '下单时昵称快照，商家端展示用',
  `contact_phone_cipher` varchar(512)  DEFAULT NULL    COMMENT '下单时手机号密文快照，商家联系用户用',
  `biz_date`             date          NOT NULL        COMMENT '营业日（以商家当日开始营业时间为界，不是自然日）：取餐号与营业统计的划分依据，见头注10',
  `pickup_no`            varchar(8)    NOT NULL        COMMENT '取餐号，按商家每日从A001开始',
  `order_type`           varchar(10)   NOT NULL DEFAULT 'ONLINE' COMMENT '订单类型：ONLINE-线上单 INSTORE-到店单（扫码单）',
  `status`               varchar(20)   NOT NULL DEFAULT 'PENDING' COMMENT '订单状态：PENDING-待确认 MAKING-制作中 SHORTAGE_WAIT-缺料待确认 WAIT_PICKUP-待取餐 COMPLETED-已完成 CANCELLED-已取消（订单状态的唯一来源，见头注9）',
  `total_amount`         decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '应付金额（仅记录，系统不发起收款，BR-21）',
  `item_count`           int           NOT NULL DEFAULT 0 COMMENT '商品件数合计',
  `remark`               varchar(100)  DEFAULT NULL    COMMENT '订单备注（限50字，忌口/少辣/打包）',
  `request_id`           varchar(64)   NOT NULL        COMMENT '下单幂等令牌，客户端生成（BR-20）',
  `accept_time`          datetime(3)   DEFAULT NULL    COMMENT '商家接单时间',
  `make_done_time`       datetime(3)   DEFAULT NULL    COMMENT '制作完成时间',
  `pickup_time`          datetime(3)   DEFAULT NULL    COMMENT '确认取餐时间，即完成时间，营业统计归档依据（BR-23）',
  `cancel_time`          datetime(3)   DEFAULT NULL    COMMENT '取消时间',
  `cancel_side`          varchar(20)   DEFAULT NULL    COMMENT '取消发起方：USER-用户 MERCHANT-商家 SYSTEM-系统',
  `cancel_type`          varchar(30)   DEFAULT NULL    COMMENT '取消类型：USER_CANCEL-待确认用户取消 MERCHANT_REJECT-商家拒单 TIMEOUT_UNACCEPTED-超时未接单 MERCHANT_AGREE-取消申请通过 SHORTAGE_USER_CANCEL-缺料用户取消 SHORTAGE_TIMEOUT-缺料超时未响应',
  `cancel_reason`        varchar(255)  DEFAULT NULL    COMMENT '取消原因（拒单原因等）',
  `cancel_apply_status`  varchar(20)   NOT NULL DEFAULT 'NONE' COMMENT '取消申请状态：NONE-无申请 PENDING-待商家处理 AGREED-已同意 REFUSED-已拒绝（3.6.3、4.6.5）',
  `cancel_apply_reason`  varchar(255)  DEFAULT NULL    COMMENT '用户申请取消的原因',
  `cancel_apply_time`    datetime(3)   DEFAULT NULL    COMMENT '取消申请时间',
  `cancel_refuse_reason` varchar(255)  DEFAULT NULL    COMMENT '商家拒绝取消的原因（用户可见）',
  `timeout_unaccepted`   tinyint       NOT NULL DEFAULT 0 COMMENT '是否超时未接单：1-是（计入商家超时未处理统计）',
  `timeout_not_picked`   tinyint       NOT NULL DEFAULT 0 COMMENT '是否超时未取：1-是（待取餐超2小时自动完成，BR-15）',
  `deleted`              tinyint       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-已删除',
  `version`              int           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号，状态变更用条件更新（5.5）',
  `create_time`          datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '下单时间',
  `update_time`          datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_orders_no` (`order_no`),
  UNIQUE KEY `uk_orders_request` (`account_id`, `request_id`),
  KEY `idx_orders_merchant_status` (`merchant_id`, `status`, `create_time`),
  KEY `idx_orders_account` (`account_id`, `status`, `create_time`),
  UNIQUE KEY `uk_orders_pickup` (`merchant_id`, `biz_date`, `pickup_no`),
  KEY `idx_orders_status_time` (`status`, `create_time`),
  KEY `idx_orders_cancel_apply` (`merchant_id`, `cancel_apply_status`),
  KEY `idx_orders_merchant_finish` (`merchant_id`, `pickup_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订单主表：状态机、取餐号、应付金额、时间戳、幂等令牌';

-- ---------------------------------------------------------------------
-- 20. order_item 订单明细
--     4.4.2 商品可能改名改价，明细全部存快照
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item` (
  `id`            bigint        NOT NULL               COMMENT '主键，雪花ID',
  `order_id`      bigint        NOT NULL               COMMENT '订单ID',
  `merchant_id`   bigint        NOT NULL               COMMENT '商家ID（冗余）',
  `product_id`    bigint        NOT NULL               COMMENT '商品ID',
  `product_name`  varchar(64)   NOT NULL               COMMENT '商品名称快照',
  `base_price`    decimal(10,2) NOT NULL               COMMENT '基础价快照',
  `option_amount` decimal(10,2) NOT NULL DEFAULT 0.00  COMMENT '所选选项加价合计快照',
  `unit_amount`   decimal(10,2) NOT NULL               COMMENT '单价 = 基础价 + 选项加价合计',
  `quantity`      int           NOT NULL DEFAULT 1     COMMENT '数量',
  `item_amount`   decimal(10,2) NOT NULL               COMMENT '小计 = 单价 × 数量',
  `make_minutes`  smallint      NOT NULL DEFAULT 5     COMMENT '制作时长快照（分钟），队列聚合用',
  `remark`        varchar(100)  DEFAULT NULL           COMMENT '单项备注',
  `status`        varchar(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '明细状态：NORMAL-有效 REPLACED-缺料换菜后作废 REMOVED-缺料减项后作废（4.6.4 更换其他商品、BR-10 改单留痕）',
  `create_time`   datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (`order_id`, `status`),
  KEY `idx_item_product` (`product_id`, `order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订单明细：商品与价格快照，按制作时长参与队列计算；金额与件数只统计 status=NORMAL 的行';

-- ---------------------------------------------------------------------
-- 21. order_item_option 订单明细选项
--     记录所选选项与加价；缺料改单后标 REMOVED / REPLACED
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_item_option`;
CREATE TABLE `order_item_option` (
  `id`             bigint        NOT NULL              COMMENT '主键，雪花ID',
  `order_id`       bigint        NOT NULL              COMMENT '订单ID（冗余，便于整单查询）',
  `order_item_id`  bigint        NOT NULL              COMMENT '订单明细ID',
  `group_id`       bigint        DEFAULT NULL          COMMENT '选项组ID',
  `group_name`     varchar(30)   NOT NULL              COMMENT '选项组名称快照',
  `group_type`     varchar(10)   DEFAULT NULL          COMMENT '组类型快照：SINGLE/MULTI',
  `option_id`      bigint        DEFAULT NULL          COMMENT '选项ID',
  `option_name`    varchar(30)   NOT NULL              COMMENT '选项名称快照',
  `add_price`      decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '加价金额快照',
  `status`         varchar(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL-正常 REMOVED-缺料减项 REPLACED-缺料替换',
  `create_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_option_item` (`order_item_id`),
  KEY `idx_item_option_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订单明细选项：所选规格与加价快照，含缺料处理结果';

-- ---------------------------------------------------------------------
-- 22. order_shortage 缺料申请
--     4.6.4 商家勾选缺料选项并选择处理方式；BR-09 用户5分钟未响应整单取消
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_shortage`;
CREATE TABLE `order_shortage` (
  `id`                 bigint        NOT NULL          COMMENT '主键，雪花ID',
  `order_id`           bigint        NOT NULL          COMMENT '订单ID',
  `merchant_id`        bigint        NOT NULL          COMMENT '商家ID（冗余）',
  `handle_type`        varchar(20)   NOT NULL          COMMENT '商家处理方式：REPLACE-提供替换项 REMOVE-直接减项 SUGGEST_CANCEL-建议取消',
  `status`             varchar(20)   NOT NULL DEFAULT 'WAIT_USER' COMMENT '状态：WAIT_USER-缺料待确认 ACCEPTED-用户已确认 CANCELLED-用户选择取消 TIMEOUT-超时自动取消（只表示缺料流程结论，订单状态仍以 orders.status 为准，见头注9）',
  `initiator_account_id` bigint      DEFAULT NULL      COMMENT '发起人账号ID（商家账号）',
  `expire_time`        datetime(3)   NOT NULL          COMMENT '用户响应截止时间（发起时间+5分钟）',
  `user_choice`        varchar(20)   DEFAULT NULL      COMMENT '用户选择：ACCEPT-同意替换或减项 CANCEL-整单取消 CHANGE_PRODUCT-更换其他商品',
  `user_choice_time`   datetime(3)   DEFAULT NULL      COMMENT '用户响应时间',
  `before_amount`      decimal(10,2) DEFAULT NULL      COMMENT '改单前应付金额',
  `after_amount`       decimal(10,2) DEFAULT NULL      COMMENT '改单后应付金额（按新明细重算）',
  `finish_time`        datetime(3)   DEFAULT NULL      COMMENT '流程结束时间',
  `remark`             varchar(255)  DEFAULT NULL      COMMENT '说明',
  `version`            int           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号：用户确认与5分钟超时任务会并发修改本行，更新一律带版本条件',
  `create_time`        datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发起时间',
  PRIMARY KEY (`id`),
  KEY `idx_shortage_order` (`order_id`),
  KEY `idx_shortage_status_expire` (`status`, `expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='缺料申请：订单级处理方式与用户选择，5分钟超时取消';

-- ---------------------------------------------------------------------
-- 23. order_shortage_item 缺料明细
--     记录被标记缺料的选项、替换目标或减项结果
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_shortage_item`;
CREATE TABLE `order_shortage_item` (
  `id`                  bigint        NOT NULL         COMMENT '主键，雪花ID',
  `shortage_id`         bigint        NOT NULL         COMMENT '缺料申请ID',
  `order_id`            bigint        NOT NULL         COMMENT '订单ID（冗余）',
  `order_item_id`       bigint        NOT NULL         COMMENT '订单明细ID',
  `order_option_id`     bigint        DEFAULT NULL     COMMENT '订单明细选项ID（被标记缺料的那一项）',
  `option_id`           bigint        DEFAULT NULL     COMMENT '缺料选项ID',
  `option_name`         varchar(30)   NOT NULL         COMMENT '缺料选项名称快照',
  `group_id`            bigint        DEFAULT NULL     COMMENT '选项组ID',
  `group_name`          varchar(30)   DEFAULT NULL     COMMENT '选项组名称快照',
  `handle_type`         varchar(20)   NOT NULL         COMMENT '明细处理方式：REPLACE-替换 REMOVE-减项',
  `replace_option_id`   bigint        DEFAULT NULL     COMMENT '替换后的选项ID',
  `replace_option_name` varchar(30)   DEFAULT NULL     COMMENT '替换后的选项名称快照',
  `replace_add_price`   decimal(10,2) DEFAULT NULL     COMMENT '替换选项的加价快照',
  `create_time`         datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_shortage_item_shortage` (`shortage_id`),
  KEY `idx_shortage_item_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='缺料明细：逐项记录缺料选项与替换/减项结果';

-- ---------------------------------------------------------------------
-- 24. order_change_record 订单变更记录
--     BR-10 缺料改单须经用户确认，改单前后明细与金额留痕
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_change_record`;
CREATE TABLE `order_change_record` (
  `id`              bigint        NOT NULL             COMMENT '主键，雪花ID',
  `order_id`        bigint        NOT NULL             COMMENT '订单ID',
  `merchant_id`     bigint        NOT NULL             COMMENT '商家ID（冗余）',
  `shortage_id`     bigint        DEFAULT NULL         COMMENT '关联缺料申请ID',
  `change_type`     varchar(30)   NOT NULL             COMMENT '变更类型：SHORTAGE_ACCEPT-缺料改单 SHORTAGE_CANCEL-缺料取消 CHANGE_PRODUCT-更换商品',
  `reason`          varchar(255)  DEFAULT NULL         COMMENT '变更原因',
  `before_snapshot` json          DEFAULT NULL         COMMENT '变更前明细与金额快照',
  `after_snapshot`  json          DEFAULT NULL         COMMENT '变更后明细与金额快照',
  `before_amount`   decimal(10,2) DEFAULT NULL         COMMENT '变更前应付金额',
  `after_amount`    decimal(10,2) DEFAULT NULL         COMMENT '变更后应付金额',
  `operator_type`   varchar(20)   NOT NULL             COMMENT '操作方：USER-用户 MERCHANT-商家 SYSTEM-系统',
  `operator_id`     bigint        DEFAULT NULL         COMMENT '操作人ID',
  `create_time`     datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',
  PRIMARY KEY (`id`),
  KEY `idx_change_order` (`order_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订单变更记录：缺料改单前后明细对比，只追加';

-- ---------------------------------------------------------------------
-- 25. order_operation_log 订单操作日志
--     4.6.6 订单详情展示操作日志，便于纠纷回溯
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `order_operation_log`;
CREATE TABLE `order_operation_log` (
  `id`            bigint       NOT NULL                COMMENT '主键，雪花ID',
  `order_id`      bigint       NOT NULL                COMMENT '订单ID',
  `merchant_id`   bigint       NOT NULL                COMMENT '商家ID（冗余）',
  `operator_type` varchar(20)  NOT NULL                COMMENT '操作方：USER-用户 MERCHANT-商家 SYSTEM-系统 ADMIN-管理员',
  `operator_id`   bigint       DEFAULT NULL            COMMENT '操作人ID',
  `action`        varchar(40)  NOT NULL                COMMENT '动作：CREATE-下单 ACCEPT-接单 REJECT-拒单 MAKE_DONE-制作完成 PICKUP-确认取餐 CANCEL_APPLY-申请取消 CANCEL_AGREE-同意取消 CANCEL_REFUSE-拒绝取消 USER_CANCEL-用户取消 SHORTAGE_INIT-发起缺料 SHORTAGE_CONFIRM-用户确认缺料 SHORTAGE_CANCEL-缺料取消 TIMEOUT_CANCEL-超时取消 AUTO_COMPLETE-超时自动完成',
  `from_status`   varchar(20)  DEFAULT NULL            COMMENT '变更前状态',
  `to_status`     varchar(20)  DEFAULT NULL            COMMENT '变更后状态',
  `remark`        varchar(255) DEFAULT NULL            COMMENT '备注（拒绝原因等）',
  `ip`            varchar(45)  DEFAULT NULL            COMMENT '操作IP',
  `create_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_oplog_order` (`order_id`, `create_time`),
  KEY `idx_oplog_merchant` (`merchant_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订单操作日志：状态流转流水，只追加不修改';


-- =====================================================================
-- 四、内容与通知（公告 / 任务 / 站内消息 / 订阅消息发送记录）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 26. announcement 公告
--     4.8.1、5.4.1 单向通知，只需阅读；支持定时发布、撤回、回执
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `announcement`;
CREATE TABLE `announcement` (
  `id`           bigint        NOT NULL                COMMENT '主键，雪花ID',
  `title`        varchar(100)  NOT NULL                COMMENT '标题',
  `content`      mediumtext    NOT NULL                COMMENT '正文，富文本（图片以URL内嵌）',
  `scope_type`   varchar(20)   NOT NULL                COMMENT '接收范围类型：ALL-全部商家 MERCHANT-指定商家 CATEGORY-指定品类',
  `scope_value`  json          DEFAULT NULL            COMMENT '范围值：MERCHANT存商家ID数组、CATEGORY存品类编码数组（json）',
  `need_receipt` tinyint       NOT NULL DEFAULT 1      COMMENT '是否需要已读回执：1-需要 0-不需要',
  `publish_type` varchar(20)   NOT NULL DEFAULT 'NOW'  COMMENT '发布时间类型：NOW-立即 SCHEDULED-定时',
  `publish_time` datetime(3)   DEFAULT NULL            COMMENT '发布时间（定时发布时为计划时间）',
  `expire_time`  datetime(3)   DEFAULT NULL            COMMENT '有效期截止时间',
  `status`       varchar(20)   NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT-草稿 SCHEDULED-待发布 PUBLISHED-已发布 WITHDRAWN-已撤回',
  `publisher_id` bigint        NOT NULL                COMMENT '发布人，关联admin.id',
  `withdraw_time` datetime(3)  DEFAULT NULL            COMMENT '撤回时间',
  `deleted`      tinyint       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0-正常 1-已删除',
  `version`      int           NOT NULL DEFAULT 1      COMMENT '乐观锁版本号',
  `create_time`  datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`  datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_announcement_status` (`status`, `publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='公告：单向通知，支持范围、定时发布、回执与撤回';

-- ---------------------------------------------------------------------
-- 27. announcement_receiver 公告接收明细
--     发布时展开，逐商家记录已读时间，用于未读名单统计
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `announcement_receiver`;
CREATE TABLE `announcement_receiver` (
  `id`              bigint      NOT NULL               COMMENT '主键，雪花ID',
  `announcement_id` bigint      NOT NULL               COMMENT '公告ID',
  `merchant_id`     bigint      NOT NULL               COMMENT '商家ID',
  `read_time`       datetime(3) DEFAULT NULL           COMMENT '已读时间，NULL表示未读',
  `create_time`     datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（下发时间）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_receiver_ann` (`announcement_id`, `merchant_id`),
  KEY `idx_receiver_merchant` (`merchant_id`, `read_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='公告接收明细：发布时展开，逐商家记录已读回执';

-- ---------------------------------------------------------------------
-- 28. task 任务
--     4.8.2、5.4.2 在公告基础上增加截止时间与提交要求
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `task`;
CREATE TABLE `task` (
  `id`            bigint       NOT NULL                COMMENT '主键，雪花ID',
  `title`         varchar(100) NOT NULL                COMMENT '标题',
  `requirement`   text         NOT NULL                COMMENT '要求说明',
  `material_type` varchar(50)  NOT NULL DEFAULT 'TEXT' COMMENT '需提交材料类型，多个用逗号分隔：TEXT-文字 IMAGE-图片 FILE-文件',
  `scope_type`    varchar(20)  NOT NULL                COMMENT '接收范围类型：ALL-全部商家 MERCHANT-指定商家 CATEGORY-指定品类',
  `scope_value`   json          DEFAULT NULL           COMMENT '范围值（json 数组，结构与 announcement.scope_value 一致）',
  `deadline`      datetime(3)  NOT NULL                COMMENT '截止时间',
  `status`        varchar(20)  NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT-草稿 PUBLISHED-已发布 CLOSED-已关闭',
  `publish_time`  datetime(3)  DEFAULT NULL            COMMENT '发布时间',
  `publisher_id`  bigint       NOT NULL                COMMENT '发布人，关联admin.id',
  `deleted`       tinyint      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0-正常 1-已删除',
  `version`       int          NOT NULL DEFAULT 1      COMMENT '乐观锁版本号',
  `create_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_task_status` (`status`, `deadline`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='任务：需在截止时间前提交材料或回执';

-- ---------------------------------------------------------------------
-- 29. task_receiver 任务接收明细
--     发布时展开，逐商家记录提交状态与逾期标记（BR-29）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `task_receiver`;
CREATE TABLE `task_receiver` (
  `id`             bigint       NOT NULL               COMMENT '主键，雪花ID',
  `task_id`        bigint       NOT NULL               COMMENT '任务ID',
  `merchant_id`    bigint       NOT NULL               COMMENT '商家ID',
  `status`         varchar(20)  NOT NULL DEFAULT 'WAIT_SUBMIT' COMMENT '状态：WAIT_SUBMIT-待提交 SUBMITTED-已提交 APPROVED-已通过 REJECTED-已驳回',
  `submit_count`   int          NOT NULL DEFAULT 0     COMMENT '提交次数',
  `last_submit_time` datetime(3) DEFAULT NULL          COMMENT '最后一次提交时间',
  `overdue`        tinyint      NOT NULL DEFAULT 0     COMMENT '是否逾期：1-是（超过截止时间未提交）',
  `overdue_time`   datetime(3)  DEFAULT NULL           COMMENT '逾期标记时间',
  `reviewer_id`    bigint       DEFAULT NULL           COMMENT '最近一次审核人，关联admin.id',
  `review_time`    datetime(3)  DEFAULT NULL           COMMENT '最近一次审核时间（审核意见见 task_submission，本表不重复存）',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '下发时间',
  `version`        int          NOT NULL DEFAULT 1     COMMENT '乐观锁版本号：商家提交与管理员驳回可能并发，更新一律带版本条件',
  `update_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_receiver` (`task_id`, `merchant_id`),
  KEY `idx_task_receiver_merchant` (`merchant_id`, `status`),
  KEY `idx_task_receiver_status` (`status`, `overdue`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='任务接收明细：逐商家的提交状态、逾期标记与最近审核人；审核意见以最新一条 task_submission 为准';

-- ---------------------------------------------------------------------
-- 30. task_submission 任务提交记录
--     可多次提交，以最后一次为准；被驳回后可重新提交
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `task_submission`;
CREATE TABLE `task_submission` (
  `id`             bigint       NOT NULL               COMMENT '主键，雪花ID',
  `task_id`        bigint       NOT NULL               COMMENT '任务ID（冗余）',
  `receiver_id`    bigint       NOT NULL               COMMENT '任务接收明细ID',
  `merchant_id`    bigint       NOT NULL               COMMENT '商家ID（冗余）',
  `submit_no`      int          NOT NULL DEFAULT 1     COMMENT '第几次提交',
  `content`        text         DEFAULT NULL           COMMENT '文字材料',
  `file_ids`       json          DEFAULT NULL          COMMENT '图片/文件ID数组（upload_file.id）',
  `submit_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '提交时间',
  `review_result`  varchar(10)  DEFAULT NULL           COMMENT '审核结论：PASS-通过 REJECT-驳回，NULL表示待审核',
  `reviewer_id`    bigint       DEFAULT NULL           COMMENT '审核人，关联admin.id',
  `review_opinion` varchar(500) DEFAULT NULL           COMMENT '审核意见',
  `review_time`    datetime(3)  DEFAULT NULL           COMMENT '审核时间',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_submission_receiver` (`receiver_id`, `submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='任务提交记录：每次提交一条，可多次提交';

-- ---------------------------------------------------------------------
-- 31. message 站内消息
--     3.9、6.1 站内消息是必达通道，所有关键通知必须留痕（BR-39）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `message`;
CREATE TABLE `message` (
  `id`          bigint       NOT NULL                  COMMENT '主键，雪花ID',
  `account_id`  bigint       NOT NULL                  COMMENT '接收账号ID',
  `role`        varchar(20)  NOT NULL                  COMMENT '接收身份：USER-用户 MERCHANT-商家',
  `msg_type`    varchar(30)  NOT NULL                  COMMENT '消息类型：ORDER_STATUS-订单状态 SHORTAGE-缺料待确认 AUDIT_RESULT-审核结果 ANNOUNCEMENT-公告 TASK-任务 TASK_OVERDUE-任务逾期 INSPECTION-巡检提醒 COMPLAINT-投诉进展 ACCOUNT_STATUS-账号状态',
  `title`       varchar(100) NOT NULL                  COMMENT '标题',
  `content`     varchar(1000) DEFAULT NULL             COMMENT '内容摘要',
  `biz_type`    varchar(30)  DEFAULT NULL              COMMENT '关联对象类型：ORDER/MERCHANT/ANNOUNCEMENT/TASK/COMPLAINT/INSPECTION',
  `biz_id`      bigint       DEFAULT NULL              COMMENT '关联对象ID',
  `read_flag`   tinyint      NOT NULL DEFAULT 0        COMMENT '是否已读：0-未读 1-已读',
  `read_time`   datetime(3)  DEFAULT NULL              COMMENT '已读时间',
  `create_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_message_account` (`account_id`, `role`, `read_flag`, `create_time`),
  KEY `idx_message_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='站内消息：必达通道，含已读状态与未读角标';

-- ---------------------------------------------------------------------
-- 32. notify_send_log 订阅消息发送记录
--     7.8 失败记录原因与重试次数，超过3次标记失败
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `notify_send_log`;
CREATE TABLE `notify_send_log` (
  `id`              bigint       NOT NULL              COMMENT '主键，雪花ID',
  `account_id`      bigint       NOT NULL              COMMENT '接收账号ID',
  `openid`          varchar(64)  DEFAULT NULL          COMMENT '接收人openid',
  `template_type`   varchar(30)  NOT NULL              COMMENT '模板类型：ORDER_ACCEPT-接单 ORDER_DONE-制作完成 ORDER_PICKUP-取餐完成 ORDER_CANCEL-订单取消 SHORTAGE-缺料待确认 COMPLAINT_RESULT-投诉结果',
  `template_id`     varchar(64)  DEFAULT NULL          COMMENT '微信模板ID（模板ID与跳转路径可配置，换模板不改代码）',
  `page_path`       varchar(255) DEFAULT NULL          COMMENT '点击跳转路径',
  `params`          json         DEFAULT NULL          COMMENT '模板参数',
  `biz_type`        varchar(30)  DEFAULT NULL          COMMENT '业务对象类型',
  `biz_id`          bigint       DEFAULT NULL          COMMENT '业务对象ID，用于消费去重',
  `status`          varchar(20)  NOT NULL DEFAULT 'WAIT' COMMENT '状态：WAIT-待发送 SENT-已发送 FAILED-发送失败',
  `fail_reason`     varchar(255) DEFAULT NULL          COMMENT '失败原因',
  `retry_count`     tinyint      NOT NULL DEFAULT 0    COMMENT '重试次数，超过3次标记失败',
  `next_retry_time` datetime(3)  DEFAULT NULL          COMMENT '下次重试时间',
  `send_time`       datetime(3)  DEFAULT NULL          COMMENT '发送成功时间',
  `create_time`     datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notify_status` (`status`, `next_retry_time`),
  KEY `idx_notify_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订阅消息发送记录：仅增强通道，失败可重试，不影响主流程';


-- =====================================================================
-- 五、投诉与巡检（投诉 / 处理流水 / 巡检模板 / 巡检计划 / 巡检记录 / 整改）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 33. complaint 投诉
--     3.8、5.6；表17 时限、表18 处理措施；BR-36/37/38
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `complaint`;
CREATE TABLE `complaint` (
  `id`                    bigint        NOT NULL       COMMENT '主键，雪花ID',
  `complaint_no`          varchar(32)   NOT NULL       COMMENT '投诉编号，生成后展示给用户',
  `account_id`            bigint        NOT NULL       COMMENT '投诉人账号ID',
  `merchant_id`           bigint        DEFAULT NULL   COMMENT '关联商家ID（意见反馈入口可为空）',
  `order_id`              bigint        DEFAULT NULL   COMMENT '关联订单ID（可选）',
  `source`                varchar(20)   NOT NULL DEFAULT 'ORDER' COMMENT '提交入口：ORDER-订单详情 MERCHANT-商家详情举报 FEEDBACK-意见反馈',
  `type`                  varchar(20)   NOT NULL       COMMENT '投诉类型：FOOD_QUALITY-餐品质量 MISSING_ITEM-缺料漏菜 SERVICE-商家服务 FAKE_LOCATION-虚假位置 HYGIENE-卫生问题 OTHER-其他',
  `content`               varchar(2000) NOT NULL       COMMENT '问题描述（10~500字）',
  `images`                json          DEFAULT NULL   COMMENT '图片ID数组（upload_file.id），最多3张',
  `contact_phone`         varchar(20)   DEFAULT NULL   COMMENT '联系方式（用户主动填写、仅管理员可见，明文存储，见头注7）',
  `status`                varchar(20)   NOT NULL DEFAULT 'WAIT_ACCEPT' COMMENT '状态：WAIT_ACCEPT-待受理 PROCESSING-处理中 WAIT_CONFIRM-待用户确认 CLOSED-已关闭',
  `accept_deadline`       datetime(3)   NOT NULL       COMMENT '受理时限（按类型计算，超时标红）',
  `handle_deadline`       datetime(3)   NOT NULL       COMMENT '处理时限（按类型计算，超时标记并置顶）',
  `accept_time`           datetime(3)   DEFAULT NULL   COMMENT '受理时间',
  `acceptor_id`           bigint        DEFAULT NULL   COMMENT '受理人，关联admin.id',
  `merchant_reply_deadline` datetime(3) DEFAULT NULL   COMMENT '要求商家说明的回复截止时间（24小时）',
  `merchant_reply_time`   datetime(3)   DEFAULT NULL   COMMENT '商家回复时间',
  `responsibility`        varchar(20)   DEFAULT NULL   COMMENT '责任认定：MERCHANT-商家责任 USER-用户责任 BOTH-双方责任 UNKNOWN-无法认定',
  `measure`               varchar(20)   DEFAULT NULL   COMMENT '处理措施：NONE-无责 WARNING-警告 RECTIFY-整改 DISABLE-停用',
  `handle_opinion`        varchar(1000) DEFAULT NULL   COMMENT '处理说明（对用户可见，不含内部沟通细节）',
  `handle_time`           datetime(3)   DEFAULT NULL   COMMENT '处理完成时间',
  `handler_id`            bigint        DEFAULT NULL   COMMENT '处理人，关联admin.id',
  `upgraded`              tinyint       NOT NULL DEFAULT 0 COMMENT '是否升级处理：1-是（用户重开后由管理员升级）',
  `reopen_count`          tinyint       NOT NULL DEFAULT 0 COMMENT '用户重开次数，最多1次（BR-37）',
  `appeal_count`          tinyint       NOT NULL DEFAULT 0 COMMENT '商家申诉次数，最多1次（BR-38）',
  `appeal_deadline`       datetime(3)   DEFAULT NULL   COMMENT '申诉截止时间（处理结果后7天）',
  `user_confirm_time`     datetime(3)   DEFAULT NULL   COMMENT '用户确认解决时间',
  `close_time`            datetime(3)   DEFAULT NULL   COMMENT '关闭时间',
  `close_type`            varchar(20)   DEFAULT NULL   COMMENT '关闭方式：USER_CONFIRM-用户确认 AUTO_CLOSE-7天自动关闭 USER_WITHDRAW-用户撤回 ADMIN_CLOSE-管理员关闭',
  `deleted`               tinyint       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-已删除',
  `version`               int           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `create_time`           datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '提交时间',
  `update_time`           datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_complaint_no` (`complaint_no`),
  KEY `idx_complaint_status` (`status`, `accept_deadline`),
  KEY `idx_complaint_merchant` (`merchant_id`, `create_time`),
  KEY `idx_complaint_account` (`account_id`, `create_time`),
  KEY `idx_complaint_deadline` (`status`, `handle_deadline`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='投诉：类型/时限/责任认定/处理措施/重开与申诉次数';

-- ---------------------------------------------------------------------
-- 34. complaint_process 投诉处理流水
--     5.6.2~5.6.6 受理、要求说明、商家回复、处理、反馈、重开、申诉、复核
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `complaint_process`;
CREATE TABLE `complaint_process` (
  `id`            bigint        NOT NULL               COMMENT '主键，雪花ID',
  `complaint_id`  bigint        NOT NULL               COMMENT '投诉ID',
  `action`        varchar(30)   NOT NULL               COMMENT '动作：ACCEPT-受理 ASK_MERCHANT-要求说明 MERCHANT_REPLY-商家回复 HANDLE-处理 RESULT-结果反馈 USER_CONFIRM-用户确认 USER_REOPEN-用户重开 USER_WITHDRAW-用户撤回 MERCHANT_APPEAL-商家申诉 APPEAL_REVIEW-申诉复核',
  `operator_type` varchar(20)   NOT NULL               COMMENT '操作方：ADMIN-管理员 MERCHANT-商家 USER-用户 SYSTEM-系统',
  `operator_id`   bigint        DEFAULT NULL           COMMENT '操作人ID',
  `content`       varchar(2000) DEFAULT NULL           COMMENT '处理内容/说明/申诉理由',
  `attachments`   json          DEFAULT NULL           COMMENT '附件ID数组（upload_file.id）',
  `from_status`   varchar(20)   DEFAULT NULL           COMMENT '变更前状态',
  `to_status`     varchar(20)   DEFAULT NULL           COMMENT '变更后状态',
  `reply_deadline` datetime(3)  DEFAULT NULL           COMMENT '本次要求回复的截止时间',
  `create_time`   datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_process_complaint` (`complaint_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='投诉处理流水：每次处理、回复、申诉与复核一条，只追加';

-- ---------------------------------------------------------------------
-- 35. inspection_template 巡检项模板
--     5.5.1 模板包含证照公示、卫生状况、操作规范、价格公示、摊位标识等条目
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `inspection_template`;
CREATE TABLE `inspection_template` (
  `id`          bigint       NOT NULL                  COMMENT '主键，雪花ID',
  `name`        varchar(50)  NOT NULL                  COMMENT '模板名称',
  `remark`      varchar(255) DEFAULT NULL              COMMENT '说明',
  `status`      varchar(20)  NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED-启用 DISABLED-停用',
  `creator_id`  bigint       DEFAULT NULL              COMMENT '创建人，关联admin.id',
  `deleted`     tinyint      NOT NULL DEFAULT 0        COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int          NOT NULL DEFAULT 1        COMMENT '乐观锁版本号',
  `create_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_template_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='巡检项模板：可增删条目，按周批量生成计划时复用';

-- ---------------------------------------------------------------------
-- 36. inspection_template_item 模板巡检项
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `inspection_template_item`;
CREATE TABLE `inspection_template_item` (
  `id`          bigint       NOT NULL                  COMMENT '主键，雪花ID',
  `template_id` bigint       NOT NULL                  COMMENT '模板ID',
  `item_name`   varchar(50)  NOT NULL                  COMMENT '巡检项名称',
  `standard`    varchar(255) DEFAULT NULL              COMMENT '检查标准描述',
  `sort_no`     int          NOT NULL DEFAULT 0        COMMENT '展示顺序',
  `deleted`     tinyint      NOT NULL DEFAULT 0        COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int          NOT NULL DEFAULT 1        COMMENT '乐观锁版本号',
  `create_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_template_item` (`template_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='模板巡检项：证照公示、卫生状况、操作规范、价格公示、摊位标识等';

-- ---------------------------------------------------------------------
-- 37. inspection_plan 巡检计划
--     5.5.1 按日期制定，选商家、模板与负责人；巡检前1天通知商家
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `inspection_plan`;
CREATE TABLE `inspection_plan` (
  `id`           bigint      NOT NULL                  COMMENT '主键，雪花ID',
  `plan_date`    date        NOT NULL                  COMMENT '巡检日期',
  `merchant_id`  bigint      NOT NULL                  COMMENT '商家ID',
  `template_id`  bigint      DEFAULT NULL              COMMENT '巡检项模板ID',
  `inspector_id` bigint      DEFAULT NULL              COMMENT '负责人，关联admin.id',
  `status`       varchar(20) NOT NULL DEFAULT 'WAIT_EXEC' COMMENT '状态：WAIT_EXEC-待执行 RECTIFYING-整改中 CLOSED-已闭环（一条计划只对应一条巡检记录，已取消 EXECUTED）',
  `notified`     tinyint     NOT NULL DEFAULT 0        COMMENT '是否已发送巡检前1天提醒：1-是 0-否',
  `version`      int         NOT NULL DEFAULT 1        COMMENT '乐观锁版本号',
  `create_time`  datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`  datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plan_date_merchant` (`plan_date`, `merchant_id`),
  KEY `idx_plan_date` (`plan_date`, `status`),
  KEY `idx_plan_merchant` (`merchant_id`, `plan_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='巡检计划：同一日期同一商家只能有一条计划（按周批量生成可幂等重跑）；不做逻辑删除，误建直接物理删除且须无巡检记录';

-- ---------------------------------------------------------------------
-- 38. inspection_record 巡检记录
--     5.5.3 逐项结论、问题描述、现场照片、总体结论与评分
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `inspection_record`;
CREATE TABLE `inspection_record` (
  `id`           bigint       NOT NULL                 COMMENT '主键，雪花ID',
  `plan_id`      bigint       DEFAULT NULL             COMMENT '巡检计划ID（现场临时巡检可为空）',
  `merchant_id`  bigint       NOT NULL                 COMMENT '商家ID',
  `inspector_id` bigint       DEFAULT NULL             COMMENT '巡检人，关联admin.id',
  `inspect_time` datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '巡检时间',
  `result`       varchar(20)  NOT NULL                 COMMENT '总体结论：PASS-通过 FAIL-存在不通过项',
  `score`        decimal(4,1) DEFAULT NULL             COMMENT '评分，0~100',
  `remark`       varchar(500) DEFAULT NULL             COMMENT '总体说明',
  `create_time`  datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_record_plan` (`plan_id`),
  KEY `idx_record_merchant` (`merchant_id`, `inspect_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='巡检记录：与商家、日期绑定，可在商家档案中查询；一条计划只对应一条记录（plan_id 唯一，NULL 允许多个临时巡检）';

-- ---------------------------------------------------------------------
-- 39. inspection_record_item 巡检记录明细
--     5.5.3 逐项给出通过、不通过或不适用，问题描述与照片
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `inspection_record_item`;
CREATE TABLE `inspection_record_item` (
  `id`               bigint       NOT NULL            COMMENT '主键，雪花ID',
  `record_id`        bigint       NOT NULL            COMMENT '巡检记录ID',
  `template_item_id` bigint       DEFAULT NULL        COMMENT '模板巡检项ID',
  `item_name`        varchar(50)  NOT NULL            COMMENT '巡检项名称快照',
  `result`           varchar(10)  NOT NULL            COMMENT '结论：PASS-通过 FAIL-不通过 NA-不适用',
  `problem_desc`     varchar(500) DEFAULT NULL        COMMENT '问题描述（不通过时填写）',
  `photo_ids`        json          DEFAULT NULL       COMMENT '现场照片ID数组（upload_file.id）',
  `sort_no`          int          NOT NULL DEFAULT 0  COMMENT '展示顺序',
  `create_time`      datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_record_item` (`record_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='巡检记录明细：逐项结论、问题描述与照片';

-- ---------------------------------------------------------------------
-- 40. rectification 整改任务
--     5.5.4 巡检不通过自动生成；5.6.4 投诉措施为“整改”时也生成
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rectification`;
CREATE TABLE `rectification` (
  `id`             bigint        NOT NULL              COMMENT '主键，雪花ID',
  `merchant_id`    bigint        NOT NULL              COMMENT '商家ID',
  `source_type`    varchar(20)   NOT NULL              COMMENT '来源类型：INSPECTION-巡检不通过 COMPLAINT-投诉处理措施 WARNING-警告累计三次',
  `source_id`      bigint        DEFAULT NULL          COMMENT '来源对象ID（巡检记录或投诉ID）',
  `problem_desc`   varchar(2000) NOT NULL              COMMENT '问题清单',
  `requirement`    varchar(1000) DEFAULT NULL          COMMENT '整改要求',
  `deadline`       datetime(3)   NOT NULL              COMMENT '整改截止时间',
  `status`         varchar(20)   NOT NULL DEFAULT 'WAIT_SUBMIT' COMMENT '状态：WAIT_SUBMIT-整改中 WAIT_REVIEW-待复核 CLOSED-已闭环',
  `submit_count`   int           NOT NULL DEFAULT 0    COMMENT '提交次数',
  `reject_count`   int           NOT NULL DEFAULT 0    COMMENT '被退回次数',
  `last_submit_time` datetime(3) DEFAULT NULL          COMMENT '最后提交时间',
  `reviewer_id`    bigint        DEFAULT NULL          COMMENT '最近一次复核人，关联admin.id',
  `review_time`    datetime(3)   DEFAULT NULL          COMMENT '最近一次复核时间（复核意见见 rectification_submission，本表不重复存）',
  `deleted`        tinyint       NOT NULL DEFAULT 0    COMMENT '逻辑删除：0-正常 1-已删除',
  `version`        int           NOT NULL DEFAULT 1    COMMENT '乐观锁版本号',
  `create_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`    datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_rect_merchant` (`merchant_id`, `status`),
  KEY `idx_rect_source` (`source_type`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='整改任务：问题清单、整改要求、截止时间与复核闭环；复核结论以最新一条 rectification_submission 为准';

-- ---------------------------------------------------------------------
-- 41. rectification_submission 整改提交记录
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rectification_submission`;
CREATE TABLE `rectification_submission` (
  `id`               bigint        NOT NULL            COMMENT '主键，雪花ID',
  `rectification_id` bigint        NOT NULL            COMMENT '整改任务ID',
  `merchant_id`      bigint        NOT NULL            COMMENT '商家ID（冗余）',
  `submit_no`        int           NOT NULL DEFAULT 1  COMMENT '第几次提交',
  `content`          varchar(1000) DEFAULT NULL        COMMENT '整改说明',
  `file_ids`         json          DEFAULT NULL        COMMENT '整改材料ID数组（upload_file.id）',
  `submit_time`      datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '提交时间',
  `review_result`    varchar(10)   DEFAULT NULL        COMMENT '复核结论：PASS-通过 REJECT-退回，NULL表示待复核',
  `reviewer_id`      bigint        DEFAULT NULL        COMMENT '复核人，关联admin.id',
  `review_opinion`   varchar(500)  DEFAULT NULL        COMMENT '复核意见',
  `review_time`      datetime(3)   DEFAULT NULL        COMMENT '复核时间',
  `create_time`      datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_rect_sub` (`rectification_id`, `submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='整改提交记录：整改说明与材料，逐次留痕';


-- =====================================================================
-- 六、公共与统计（营业日汇总 / 文件 / 审计日志 / 字典 / 订阅消息授权次数）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 42. merchant_daily_stats 商家营业日汇总
--     表16 统计口径；7.7 每日凌晨汇总前一日；7.10 历史读汇总表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `merchant_daily_stats`;
CREATE TABLE `merchant_daily_stats` (
  `id`               bigint        NOT NULL            COMMENT '主键，雪花ID',
  `merchant_id`      bigint        NOT NULL            COMMENT '商家ID',
  `stat_date`        date          NOT NULL            COMMENT '统计日期（按订单完成时间归档，BR-23）',
  `order_count`      int           NOT NULL DEFAULT 0  COMMENT '已完成订单数（含线上单与到店单，排除取消、拒单与超时未取，BR-22）',
  `cancel_count`     int           NOT NULL DEFAULT 0  COMMENT '取消单数（取消+拒单）：完成率=完成数/(完成数+取消数)，避免回查 orders 明细',
  `amount`           decimal(12,2) NOT NULL DEFAULT 0.00 COMMENT '营业额=已完成订单应付金额合计（不代表实际收款）',
  `avg_order_amount` decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '客单价=营业额/订单数',
  `shortage_count`   int           NOT NULL DEFAULT 0  COMMENT '发起缺料流程的订单次数',
  `avg_make_seconds` int           NOT NULL DEFAULT 0  COMMENT '平均制作时长（接单到制作完成）',
  `avg_wait_seconds` int           NOT NULL DEFAULT 0  COMMENT '平均等待时长（下单到完成）',
  `create_time`      datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`      datetime(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stats_merchant_date` (`merchant_id`, `stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='商家营业日汇总：订单数与金额只统计已完成订单；cancel_count 单独记取消单数用于完成率';

-- ---------------------------------------------------------------------
-- 43. upload_file 文件
--     7.9 按业务类型分目录、UUID重命名；公开文件Nginx直出，私有文件鉴权下载
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `upload_file`;
CREATE TABLE `upload_file` (
  `id`            bigint       NOT NULL                COMMENT '主键，雪花ID',
  `biz_type`      varchar(30)  NOT NULL                COMMENT '业务类型：PRODUCT_IMAGE-菜品图 AVATAR-头像 ANNOUNCEMENT_IMAGE-公告图片 QUALIFICATION-资质材料 COMPLAINT-投诉凭证 RECTIFICATION-整改材料 TASK-任务材料 INSPECTION-巡检照片',
  `biz_id`        bigint       DEFAULT NULL            COMMENT '关联业务对象ID，上传后未绑定时为空',
  `file_name`     varchar(255) DEFAULT NULL            COMMENT '原始文件名',
  `file_path`     varchar(500) NOT NULL                COMMENT '相对路径（位于JAR之外的上传目录）',
  `file_url`      varchar(500) DEFAULT NULL            COMMENT '公开文件访问URL，私有文件为空',
  `file_size`     bigint       NOT NULL DEFAULT 0      COMMENT '文件大小（字节）',
  `mime_type`     varchar(100) DEFAULT NULL            COMMENT 'MIME类型',
  `is_public`     tinyint      NOT NULL DEFAULT 0      COMMENT '是否公开：1-公开（Nginx直出） 0-私有（后端鉴权+临时地址）',
  `uploader_type` varchar(20)  DEFAULT NULL            COMMENT '上传方：USER/MERCHANT/ADMIN',
  `uploader_id`   bigint       DEFAULT NULL            COMMENT '上传人ID',
  `create_time`   datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '上传时间',
  PRIMARY KEY (`id`),
  KEY `idx_file_biz` (`biz_type`, `biz_id`),
  KEY `idx_file_uploader` (`uploader_type`, `uploader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件：公开与私有区分，私有文件只能经后端鉴权访问';

-- ---------------------------------------------------------------------
-- 44. audit_log 审计日志
--     5.8 字段与范围；BR-33 只读、保留不少于6个月；不提供更新与删除
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `audit_log`;
CREATE TABLE `audit_log` (
  `id`             bigint       NOT NULL               COMMENT '主键，雪花ID',
  `operator_id`    bigint       DEFAULT NULL           COMMENT '操作人ID',
  `operator_name`  varchar(50)  DEFAULT NULL           COMMENT '操作人名称快照',
  `operator_role`  varchar(20)  NOT NULL DEFAULT 'ADMIN' COMMENT '操作人角色：ADMIN/USER/MERCHANT/SYSTEM/ANONYMOUS（登录失败时为 ANONYMOUS）',
  `ip`             varchar(45)  DEFAULT NULL           COMMENT '操作IP',
  `module`         varchar(30)  NOT NULL               COMMENT '所属模块：AUTH-登录登出 ADMIN_ACCOUNT-管理员账号 MERCHANT_AUDIT-商家审核 MERCHANT_PROFILE-商家档案 ANNOUNCEMENT_TASK-公告任务 INSPECTION-巡检 COMPLAINT-投诉处理 USER-用户管理 AUDIT_LOG-审计日志 FILE-文件访问',
  `action`         varchar(50)  NOT NULL               COMMENT '操作类型：CREATE/UPDATE/DELETE/PUBLISH/WITHDRAW/AUDIT/STOP/RESUME/EXPORT/VIEW/HANDLE/LOGIN/LOGOUT/CHANGE_PASSWORD/RESET_PASSWORD',
  `object_type`    varchar(30)  DEFAULT NULL           COMMENT '对象类型：MERCHANT/COMPLAINT/ANNOUNCEMENT/TASK/INSPECTION/USER/PHONE/ORDER',
  `object_id`      bigint       DEFAULT NULL           COMMENT '对象ID',
  `before_snapshot` json        DEFAULT NULL           COMMENT '变更前关键字段摘要',
  `after_snapshot` json         DEFAULT NULL           COMMENT '变更后关键字段摘要',
  `reason`         varchar(255) DEFAULT NULL           COMMENT '操作理由（停用商家、查看完整手机号、导出数据等敏感操作必填）',
  `result`         varchar(10)  NOT NULL DEFAULT 'SUCCESS' COMMENT '操作结果：SUCCESS-成功 FAIL-失败',
  `fail_reason`    varchar(255) DEFAULT NULL           COMMENT '失败原因',
  `create_time`    datetime(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_time` (`create_time`),
  KEY `idx_audit_operator` (`operator_id`, `create_time`),
  KEY `idx_audit_object` (`module`, `object_type`, `object_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='审计日志：只追加不修改，界面与数据库均不提供更新删除入口';

-- ---------------------------------------------------------------------
-- 45. sys_dict 通用字典
--     主营品类与经营区域：用户端筛选、公告任务按品类下发、管理端筛选都需要
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_dict`;
CREATE TABLE `sys_dict` (
  `id`          bigint      NOT NULL                   COMMENT '主键，雪花ID',
  `dict_type`   varchar(30) NOT NULL                   COMMENT '字典类型：MERCHANT_CATEGORY-主营品类 BUSINESS_AREA-经营区域',
  `dict_code`   varchar(32) NOT NULL                   COMMENT '字典编码（长度与 merchant_profile.category_code / area_code 对齐）',
  `dict_label`  varchar(50) NOT NULL                   COMMENT '字典名称（展示用）',
  `parent_code` varchar(30) DEFAULT NULL               COMMENT '上级编码，区域可按行政区/商圈分层',
  `sort_no`     int         NOT NULL DEFAULT 0         COMMENT '排序',
  `status`      varchar(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED-启用 DISABLED-停用',
  `deleted`     tinyint     NOT NULL DEFAULT 0         COMMENT '逻辑删除：0-正常 1-已删除',
  `version`     int         NOT NULL DEFAULT 1         COMMENT '乐观锁版本号',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type_code` (`dict_type`, `dict_code`),
  KEY `idx_dict_type` (`dict_type`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='通用字典：主营品类与经营区域，供筛选与按范围下发使用；本期只读，由开发维护';

-- ---------------------------------------------------------------------
-- 46. notify_subscribe_quota 订阅消息授权次数
--     技术设计 7.8：“发送前检查剩余次数”。微信不提供剩余次数查询接口，
--     只能本地记账：前端每次 requestSubscribeMessage 成功回调上报 +1，
--     发送成功 -1，返回用户拒收/未授权则置 0。
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `notify_subscribe_quota`;
CREATE TABLE `notify_subscribe_quota` (
  `id`              bigint      NOT NULL               COMMENT '主键，雪花ID',
  `account_id`      bigint      NOT NULL               COMMENT '账号ID',
  `template_type`   varchar(30) NOT NULL               COMMENT '模板类型，取值与notify_send_log.template_type一致',
  `remain_count`    int         NOT NULL DEFAULT 0     COMMENT '剩余可发送次数：授权+1，发送成功-1，用户拒收置0；扣减必须用 update ... set remain_count = remain_count - 1 where ... and remain_count > 0 原子完成，禁止先查后扣',
  `last_grant_time` datetime(3) DEFAULT NULL           COMMENT '最近一次授权时间',
  `create_time`     datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `update_time`     datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quota_account_type` (`account_id`, `template_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='订阅消息授权次数：本地记账，发送前扣减，解决微信无法查询剩余次数的问题';

-- =====================================================================
-- 脚本结束：共 46 张表
-- =====================================================================
