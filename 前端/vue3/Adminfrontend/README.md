# 商户管理系统 · 管理端前端

管理端 PC Web 后台（Vue 3 + Vite + Element Plus），对接 `http://127.0.0.1:8080` 的管理端接口。
开发规范与页面设计以仓库根目录的《管理端前端开发文档.md》为准。

## 当前进度

已完成“底座”与全部业务页面（只读 + 写操作）：

- 工程配置：Vite 代理 `/api`、环境变量、`@` 路径别名、Element Plus 中文包；
- 请求层（`src/api/request.js`）：统一响应解包、业务错误处理、401 事件、Blob 响应处理；
- 登录态（`src/utils/session.js`、`src/stores/auth.js`）：localStorage 会话、模块权限、修改密码、退出登录；
- 路由与权限守卫（`src/router/`）：`modules` 模块权限、超级管理员页面、403/404；
- 布局（`src/layouts/AdminLayout.vue`）：侧边菜单（按权限过滤，「公告与任务」「巡检管理」为分组菜单）、顶栏、修改密码、退出；
- 登录页、首页工作台（含按权限展示的待办数量与快捷入口）；
- 通用组件：`PageHeader`、`EmptyState`、`ErrorState`、`AppPagination`、`StatusTag`、`DictSelect`、`PrivateImage`、`FileUploader`、`OrderDetailPanel`、`MerchantSelect`、`ScopeSelector`、`ReviewDialog`、`ReasonConfirmDialog`、`ChangePasswordDialog`；
- 工具与组合式函数：`format`、`date`、`params`、`redirect`、`validators`、`snapshot`、`clipboard`、`download`、`usePagedList`、`useAccessibleMenu`、`usePrivateFile`、`useFileUpload`，以及枚举与标签映射（`src/constants/enums.js`）。

### 业务页面

| 模块 | 路由 | 能力 |
|---|---|---|
| 商家审核 | `/merchant-audit`、`/merchant-audit/:applicationId` | 待审核列表（48 小时超时标红）、按版本快照逐项审核、驳回意见自动汇总、历史版本 |
| 商家档案 | `/merchants`、`/merchants/:id` | 列表筛选、详情（资质/审核历史/变更记录）、停用、恢复、位置修正 |
| 公告 | `/content/announcements`、`/new`、`/:id` | 列表、发布（立即/定时、接收范围、已读回执）、详情、已读名单、撤回 |
| 任务 | `/content/tasks`、`/new`、`/:taskId`、`/:taskId/receivers`、`/:receiverId` | 下发、列表、详情统计、接收情况、提交审核、催办、关闭 |
| 巡检 | `/inspection/templates`、`/plans`、`/records`、`/records/new`、`/records/:id`、`/rectifications`、`/rectifications/:id` | 模板增改（整组替换巡检项）、按周生成计划、录入记录（含私有照片上传）、记录查询、整改复核 |
| 投诉 | `/complaints`、`/complaints/:id` | 列表（计数/紧急排序）、受理、提交处理结果（含联动提示）、申诉复核、关联订单 |
| 用户 | `/users` | 列表、查看手机号（理由）、修改手机号、封禁/解封/注销（理由）、导出 CSV |
| 审计日志 | `/audit-logs` | 只读查询、快照抽屉（双层掩码）、导出 CSV（理由） |
| 管理员账号 | `/admins` | 仅超级管理员：列表、新增、修改模块权限、启用/停用、重置密码（理由） |

写操作遵守文档约定：敏感操作统一走理由确认弹窗；错误码 `30008/30009/50002/60005/40008/20008` 等状态冲突时提示刷新；不提供后端没有的入口（如巡检模板删除、用户明文手机号缓存）。

## 运行

```bash
npm install
npm run dev      # 默认 http://localhost:5173，/api 代理到 http://127.0.0.1:8080
npm run build    # 产物在 dist/
```

后端管理端默认账号：`admin` / `admin123456`（开发环境默认值，见后端 `application.yml`）。

## 依赖说明

沿用脚手架生成的 Vue Router 5、Pinia 4、Vite 8 版本线；Element Plus、图标、Axios、dayjs 使用精确版本：

| 依赖 | 版本 |
|---|---|
| element-plus | 2.14.10 |
| @element-plus/icons-vue | 2.3.2 |
| axios | 1.23.0 |
| dayjs | 1.11.23 |

与《管理端前端开发文档.md》基线的差异：Vue Router 为脚手架自带的 5.x（文档基线为 4.6.5），用法（`createRouter`、`beforeEach` 等）保持一致。
