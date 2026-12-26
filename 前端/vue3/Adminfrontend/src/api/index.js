/**
 * 管理端 /api/admin 接口汇总入口。
 * 页面按业务域从各自的模块文件导入；这里只做统一出口。
 */
export { fetchCaptcha, loginAdmin, logoutAdmin, changeAdminPassword } from './auth'
export {
  fetchAdmins,
  fetchAdminModuleKeys,
  fetchAdminDetail,
  createAdmin,
  updateAdmin,
  enableAdmin,
  disableAdmin,
  resetAdminPassword,
} from './adminAccount'
export { fetchDicts } from './dict'
export { uploadFile, fetchFileBlob } from './file'
export {
  fetchPendingApplications,
  fetchApplicationDetail,
  fetchApplicationHistory,
  auditApplication,
  fetchMerchants,
  fetchMerchantDetail,
  disableMerchant,
  enableMerchant,
  updateMerchantLocation,
} from './merchant'
export {
  fetchAnnouncements,
  fetchAnnouncementDetail,
  publishAnnouncement,
  withdrawAnnouncement,
  fetchAnnouncementReceivers,
  fetchTasks,
  fetchTaskDetail,
  publishTask,
  closeTask,
  remindTask,
  fetchTaskReceivers,
  fetchTaskReceiverDetail,
  reviewTaskSubmission,
} from './content'
export {
  fetchComplaints,
  fetchComplaintStats,
  fetchComplaintDetail,
  fetchComplaintOrder,
  acceptComplaint,
  handleComplaint,
  reviewComplaintAppeal,
} from './complaint'
export {
  fetchUsers,
  fetchUserDetail,
  viewUserPhone,
  banUser,
  unbanUser,
  changeUserPhone,
  closeUser,
  exportUsers,
} from './user'
export { fetchAuditLogs, exportAuditLogs } from './auditLog'
export {
  fetchInspectionTemplates,
  fetchInspectionTemplateItems,
  createInspectionTemplate,
  updateInspectionTemplate,
  fetchInspectionPlans,
  generateInspectionPlans,
  submitInspectionRecord,
  fetchInspectionRecords,
  fetchInspectionRecordDetail,
  fetchRectifications,
  fetchRectificationDetail,
  reviewRectification,
} from './inspection'
