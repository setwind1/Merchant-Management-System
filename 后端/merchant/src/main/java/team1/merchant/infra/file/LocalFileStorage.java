package team1.merchant.infra.file;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUserHolder;
import team1.merchant.common.security.LoginUser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/**
 * 本地磁盘文件存储（技术设计 4.9 的优选方案）。
 *
 * <p>目录结构：</p>
 * <pre>
 * {uploadRoot}/
 *   public/{BIZ_TYPE}/{yyyy}/{MM}/{dd}/{uuid}.{ext}   ← Nginx 直出，URL 入库
 *   private/{BIZ_TYPE}/{yyyy}/{MM}/{dd}/{uuid}.{ext}  ← 不配置静态映射，前端只能拿 fileId
 * </pre>
 *
 * <p>安全要点：扩展名白名单 + 真实文件头校验 + UUID 重命名 + 路径必须落在
 * uploadRoot 内（防目录穿越）。上传目录不可写时拒绝启动（13.2 自检）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalFileStorage implements FileStorageService {

    private static final String PUBLIC_DIR = "public";
    private static final String PRIVATE_DIR = "private";
    private static final DateTimeFormatter DATE_DIR_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final Set<String> COMPRESSIBLE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final int MAX_FILE_NAME_LENGTH = 255;
    private static final int MAX_PATH_LENGTH = 500;
    private static final int MAGIC_MIN_LENGTH = 12;

    private final FileProperties fileProperties;
    private final UploadFileMapper uploadFileMapper;

    /** 上传根目录的绝对路径，启动时解析一次。 */
    private Path root;

    @PostConstruct
    public void init() {
        this.root = Paths.get(fileProperties.getUploadRoot()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root.resolve(PUBLIC_DIR));
            Files.createDirectories(root.resolve(PRIVATE_DIR));
            if (!Files.isWritable(root)) {
                throw new IOException("目录不可写: " + root);
            }
            log.info("文件上传根目录就绪: {}（public/private 已分离）", root);
        } catch (IOException e) {
            // 13.2 启动自检：上传目录不可用直接拒绝启动，避免带病上线
            throw new IllegalStateException("文件上传目录不可用，拒绝启动: " + root, e);
        }
    }

    @Override
    public StoredFile store(MultipartFile file, FileBizType bizType, Boolean publicFile) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        if (bizType == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少文件业务类型");
        }
        // 私有业务类型禁止通过 publicFile=true 覆盖成公开文件：资质/投诉/整改/任务/巡检材料一旦公开，
        // 知道 URL 即可下载。公开/私有只由业务类型的默认属性决定，显式传 false 也不改变私有默认值。
        if (Boolean.TRUE.equals(publicFile) && !bizType.isPublicByDefault()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该业务类型的文件只能为私有文件");
        }
        boolean isPublic = publicFile != null ? publicFile : bizType.isPublicByDefault();

        String originalName = normalizeFileName(file.getOriginalFilename());
        String extension = resolveExtension(originalName);
        validateExtension(extension);
        validateSize(file.getSize());

        byte[] bytes = readBytes(file);
        validateMagic(bytes, extension);

        String relativePath = buildRelativePath(isPublic, bizType, extension);
        Path target = resolveUnderRoot(relativePath);
        try {
            Files.createDirectories(target.getParent());
            writeFile(bytes, extension, target);
        } catch (IOException e) {
            log.error("文件写入失败 path={}", relativePath, e);
            throw new BizException(ErrorCode.SYSTEM_BUSY, "文件保存失败，请稍后重试");
        }

        long size = target.toFile().length();
        UploadFile record = buildRecord(originalName, relativePath, isPublic, bizType, file.getContentType(), size);
        uploadFileMapper.insert(record);

        return new StoredFile(record.getId(), relativePath, record.getFileUrl(),
                record.getMimeType(), size, isPublic);
    }

    @Override
    public Path load(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件路径不能为空");
        }
        Path path = resolveUnderRoot(relativePath);
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        return path;
    }

    @Override
    public UploadFile get(Long fileId) {
        if (fileId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件 ID 不能为空");
        }
        UploadFile file = uploadFileMapper.selectById(fileId);
        if (file == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        return file;
    }

    @Override
    public void bindBiz(Long fileId, Long bizId) {
        get(fileId);
        UploadFile update = new UploadFile();
        update.setId(fileId);
        update.setBizId(bizId);
        uploadFileMapper.updateById(update);
    }

    @Override
    public void delete(Long fileId) {
        UploadFile file = get(fileId);
        try {
            Files.deleteIfExists(resolveUnderRoot(file.getFilePath()));
        } catch (IOException e) {
            // 磁盘文件删不掉不影响元数据清理，记日志由运维按目录清理
            log.warn("删除磁盘文件失败 fileId={} path={}", fileId, file.getFilePath(), e);
        }
        uploadFileMapper.deleteById(fileId);
    }

    // ===================== 校验 =====================

    private void validateExtension(String extension) {
        if (!fileProperties.getAllowedExtensions().contains(extension)) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "不支持的扩展名: " + extension);
        }
    }

    private void validateSize(long size) {
        if (size <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        if (size > fileProperties.getMaxSize()) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED,
                    "文件大小超出限制（最大 " + (fileProperties.getMaxSize() / 1024 / 1024) + "MB）");
        }
    }

    /**
     * 真实文件头校验：改扩展名不能绕过（11.4）。
     */
    private void validateMagic(byte[] bytes, String extension) {
        if (bytes.length < MAGIC_MIN_LENGTH) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "文件内容为空或损坏");
        }
        boolean matched = switch (extension) {
            case "jpg", "jpeg" -> (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
            case "png" -> (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
            case "gif" -> bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F';
            case "webp" -> bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            case "pdf" -> bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
            default -> false;
        };
        if (!matched) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "文件内容与扩展名不匹配");
        }
    }

    // ===================== 路径与写入 =====================

    private String buildRelativePath(boolean isPublic, FileBizType bizType, String extension) {
        String bucket = isPublic ? PUBLIC_DIR : PRIVATE_DIR;
        String datePath = LocalDate.now().format(DATE_DIR_FORMATTER);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        String relativePath = bucket + "/" + bizType.name() + "/" + datePath + "/" + fileName;
        if (relativePath.length() > MAX_PATH_LENGTH) {
            throw new BizException(ErrorCode.SYSTEM_BUSY, "文件路径过长");
        }
        return relativePath;
    }

    /**
     * 解析路径并确保仍在上传根目录内，防止 {@code ../} 穿越。
     */
    private Path resolveUnderRoot(String relativePath) {
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            throw new BizException(ErrorCode.FORBIDDEN, "非法的文件路径");
        }
        return target;
    }

    private void writeFile(byte[] bytes, String extension, Path target) throws IOException {
        long threshold = fileProperties.getCompressThreshold();
        if (!COMPRESSIBLE_EXTENSIONS.contains(extension) || bytes.length <= threshold) {
            Files.write(target, bytes);
            return;
        }
        int maxEdge = fileProperties.getImageMaxEdge();
        try (ByteArrayInputStream in = new ByteArrayInputStream(bytes)) {
            if ("png".equals(extension)) {
                // PNG 走无损压缩，outputQuality 对它无意义
                Thumbnails.of(in).size(maxEdge, maxEdge).toFile(target.toFile());
            } else {
                Thumbnails.of(in).size(maxEdge, maxEdge)
                        .outputQuality(fileProperties.getImageQuality())
                        .toFile(target.toFile());
            }
        } catch (Exception e) {
            // 压缩失败不能挡住上传：按原图保存，体积由大小上限兜底
            log.warn("图片压缩失败，按原图保存 path={}", target, e);
            Files.write(target, bytes);
        }
    }

    private UploadFile buildRecord(String originalName, String relativePath, boolean isPublic,
                                   FileBizType bizType, String contentType, long size) {
        UploadFile record = new UploadFile();
        record.setBizType(bizType.name());
        record.setFileName(originalName.length() > MAX_FILE_NAME_LENGTH
                ? originalName.substring(0, MAX_FILE_NAME_LENGTH) : originalName);
        record.setFilePath(relativePath);
        record.setFileUrl(isPublic ? toPublicUrl(relativePath) : null);
        record.setFileSize(size);
        record.setMimeType(contentType);
        record.setIsPublic(isPublic ? 1 : 0);

        LoginUser loginUser = CurrentUserHolder.get();
        if (loginUser != null) {
            record.setUploaderType(loginUser.role() == null ? null : loginUser.role().name());
            record.setUploaderId(loginUser.operatorId());
        }
        return record;
    }

    private String toPublicUrl(String relativePath) {
        String prefix = fileProperties.getPublicPrefix();
        String suffix = relativePath.substring(PUBLIC_DIR.length());
        return prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) + suffix : prefix + suffix;
    }

    // ===================== 文件与文件名 =====================

    private String normalizeFileName(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            return "file";
        }
        String name = originalFilename.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        return name.isBlank() ? "file" : name;
    }

    private String resolveExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "文件缺少扩展名");
        }
        return fileName.substring(dot + 1).toLowerCase();
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            log.error("读取上传文件失败名={}", file.getOriginalFilename(), e);
            throw new BizException(ErrorCode.SYSTEM_BUSY, "读取上传文件失败");
        }
    }
}
