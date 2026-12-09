package team1.merchant.infra.file;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件元数据实体，对应 {@code upload_file}（见建表脚本 43 号表）。
 *
 * <p>公开文件存可访问 URL，私有文件 {@code fileUrl} 为空、只存相对路径，
 * 访问时由后端鉴权后签发临时地址（D-09）。</p>
 */
@Data
@TableName("upload_file")
public class UploadFile {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务类型：PRODUCT_IMAGE / AVATAR / QUALIFICATION / COMPLAINT / RECTIFICATION / TASK。 */
    private String bizType;

    /** 关联业务对象 ID，上传后未绑定时为空。 */
    private Long bizId;

    /** 原始文件名。 */
    private String fileName;

    /** 相对上传根目录的路径，例如 public/PRODUCT_IMAGE/2026/12/09/uuid.jpg。 */
    private String filePath;

    /** 公开文件访问 URL；私有文件为空。 */
    private String fileUrl;

    /** 文件大小（字节）。 */
    private Long fileSize;

    /** MIME 类型。 */
    private String mimeType;

    /** 是否公开：1-公开（Nginx 直出） 0-私有（后端鉴权）。 */
    @TableField("is_public")
    private Integer isPublic;

    /** 上传方：USER / MERCHANT / ADMIN。 */
    private String uploaderType;

    /** 上传人 ID。 */
    private Long uploaderId;

    /** 上传时间（由数据库默认值填充）。 */
    private LocalDateTime createTime;
}
