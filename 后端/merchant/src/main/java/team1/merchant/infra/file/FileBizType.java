package team1.merchant.infra.file;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 文件业务类型，对应 {@code upload_file.biz_type}（见建表脚本 43 号表注释）。
 *
 * <p>用枚举而不是自由字符串，一是目录名受控，二是能据此判断默认公开性：
 * 菜品图与头像是公开文件（Nginx 直出），其余是私有文件（只能经后端鉴权）。</p>
 */
public enum FileBizType {

    /** 菜品主图，公开。 */
    PRODUCT_IMAGE(true),

    /** 头像（用户/商家），公开。 */
    AVATAR(true),

    /** 公告正文图片，公开，由 Nginx 直出（公告为单向公开通知，不含敏感资料）。 */
    ANNOUNCEMENT_IMAGE(true),

    /** 资质材料（身份证、健康证、许可证），私有。 */
    QUALIFICATION(false),

    /** 投诉凭证，私有。 */
    COMPLAINT(false),

    /** 整改材料，私有。 */
    RECTIFICATION(false),

    /** 任务提交材料，私有。 */
    TASK(false),

    /** 巡检现场照片，私有。 */
    INSPECTION(false);

    private final boolean publicByDefault;

    FileBizType(boolean publicByDefault) {
        this.publicByDefault = publicByDefault;
    }

    public boolean isPublicByDefault() {
        return publicByDefault;
    }

    public static FileBizType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少文件业务类型");
        }
        try {
            return FileBizType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不支持的文件业务类型: " + value);
        }
    }
}
