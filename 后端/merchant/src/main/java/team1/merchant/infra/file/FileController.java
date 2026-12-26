package team1.merchant.infra.file;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import team1.merchant.common.api.Result;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;

import java.nio.file.Path;
import java.util.Objects;

/**
 * 文件上传与访问接口（7.9、11.4）。
 *
 * <p>公开文件（菜品图、头像）返回可访问 URL，由 Nginx 直出；私有文件（资质、投诉凭证、
 * 整改材料）只返回 fileId，下载时经本接口校验上传人或管理员身份，不暴露静态路径。</p>
 */
@Tag(name = "文件")
@RestController
@RequestMapping("/api/app/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;

    @Operation(summary = "上传文件", description = "bizType=PRODUCT_IMAGE/AVATAR/ANNOUNCEMENT_IMAGE/QUALIFICATION/COMPLAINT/RECTIFICATION/TASK/INSPECTION")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<StoredFile> upload(@RequestParam("file") MultipartFile file,
                                     @RequestParam("bizType") String bizType,
                                     @RequestParam(required = false) Boolean publicFile) {
        FileBizType type = FileBizType.parse(bizType);
        if (Boolean.TRUE.equals(publicFile) && !type.isPublicByDefault()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该业务类型的文件只能为私有文件");
        }
        return Result.ok(fileStorageService.store(file, type, publicFile));
    }

    @Operation(summary = "下载/预览文件", description = "公开文件任何人可读；私有文件仅上传人本人或管理员可读")
    @GetMapping("/{fileId}/content")
    public ResponseEntity<Resource> content(@PathVariable Long fileId) {
        UploadFile file = fileStorageService.get(fileId);
        checkAccess(file);
        Path path = fileStorageService.load(file.getFilePath());
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (file.getMimeType() != null) {
            try {
                mediaType = MediaType.parseMediaType(file.getMimeType());
            } catch (Exception ignored) {
                // 无法识别的 MIME 一律按二进制流返回
            }
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + safeName(file.getFileName()) + "\"")
                .body(new FileSystemResource(path));
    }

    private void checkAccess(UploadFile file) {
        if (Integer.valueOf(1).equals(file.getIsPublic())) {
            return;
        }
        LoginUser loginUser = CurrentUser.getOrNull();
        if (loginUser == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (loginUser.isAdmin()) {
            return;
        }
        if (!Objects.equals(file.getUploaderId(), loginUser.operatorId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该文件");
        }
    }

    private String safeName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "file";
        }
        return fileName.replace("\"", "").replace("\r", "").replace("\n", "");
    }
}
