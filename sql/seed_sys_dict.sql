-- =====================================================================
-- 通用字典种子数据（幂等，可重复执行）
-- 说明：sys_dict 由开发/数据库维护，管理端只提供只读接口；
--       重库或初始化时执行本脚本，避免品类/区域下拉为空。
-- 执行方式：在已建表的数据库中执行；已存在的 (dict_type, dict_code) 不会被覆盖。
-- =====================================================================

INSERT INTO `sys_dict` (`id`, `dict_type`, `dict_code`, `dict_label`, `parent_code`, `sort_no`, `status`, `deleted`, `version`)
VALUES
  -- 经营区域（BUSINESS_AREA）
  (9100000000000000001, 'BUSINESS_AREA', 'EAST',       '东区',   NULL, 0, 'ENABLED', 0, 1),
  (9100000000000000002, 'BUSINESS_AREA', 'SOUTH',      '南区',   NULL, 1, 'ENABLED', 0, 1),
  (9100000000000000003, 'BUSINESS_AREA', 'WEST',       '西区',   NULL, 2, 'ENABLED', 0, 1),
  (9100000000000000004, 'BUSINESS_AREA', 'NORTH',      '北区',   NULL, 3, 'ENABLED', 0, 1),
  (9100000000000000005, 'BUSINESS_AREA', 'AREA_OTHER', '其他',   NULL, 4, 'ENABLED', 0, 1),
  -- 主营品类（MERCHANT_CATEGORY）
  (9100000000000000011, 'MERCHANT_CATEGORY', 'FAST_FOOD', '快餐', NULL, 0, 'ENABLED', 0, 1),
  (9100000000000000012, 'MERCHANT_CATEGORY', 'NOODLE',    '面食', NULL, 1, 'ENABLED', 0, 1),
  (9100000000000000013, 'MERCHANT_CATEGORY', 'BARBECUE',  '烧烤', NULL, 2, 'ENABLED', 0, 1),
  (9100000000000000014, 'MERCHANT_CATEGORY', 'SNACK',     '小吃', NULL, 3, 'ENABLED', 0, 1),
  (9100000000000000015, 'MERCHANT_CATEGORY', 'DRINK',     '饮品', NULL, 4, 'ENABLED', 0, 1),
  (9100000000000000016, 'MERCHANT_CATEGORY', 'DESSERT',   '甜品', NULL, 5, 'ENABLED', 0, 1),
  (9100000000000000017, 'MERCHANT_CATEGORY', 'OTHER',     '其他', NULL, 6, 'ENABLED', 0, 1)
ON DUPLICATE KEY UPDATE
  `deleted` = 0,
  `status` = VALUES(`status`),
  `dict_label` = VALUES(`dict_label`),
  `sort_no` = VALUES(`sort_no`);
