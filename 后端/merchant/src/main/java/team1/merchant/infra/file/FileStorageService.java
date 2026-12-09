package team1.merchant.infra.file;

import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

/**
 * 文件存储服务（infra 模块对外唯一入口）。
 *
 * <p>职责：校验（扩展名 + 真实文件头 + 大小）→ 重命名 UUID → 按业务类型与日期分目录
 * → 图片压缩 → 落 upload_file → 返回可用的 fileId。公开与私有的差别只在
 * “是否生成 URL”，私有文件永远不暴露静态路径（见 7.9、11.4）。</p>
 */
public interface FileStorageService {

    /**
     * 保存上传文件。
     *
     * @param file       上传文件
     * @param bizType    业务类型，决定目录与默认公开性
     * @param publicFile 是否公开；传 {@code null} 时取业务类型的默认值
     * @return 上传结果
     */
    StoredFile store(MultipartFile file, FileBizType bizType, Boolean publicFile);

    /**
     * 定位已上传文件（私有文件鉴权通过后由 Controller 读流返回）。
     *
     * @param relativePath upload_file.file_path
     * @throws team1.merchant.common.exception.BizException 路径非法或文件不存在
     */
    Path load(String relativePath);

    /**
     * 按 ID 取文件元数据。
     */
    UploadFile get(Long fileId);

    /**
     * 把文件绑定到具体业务对象（例如入驻资料提交后回填 bizId）。
     */
    void bindBiz(Long fileId, Long bizId);

    /**
     * 删除文件与元数据（仅限上传后未被业务引用的场景，业务表引用的文件不应删除）。
     */
    void delete(Long fileId);
}
