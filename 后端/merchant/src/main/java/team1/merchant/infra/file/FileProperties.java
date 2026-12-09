package team1.merchant.infra.file;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 文件存储配置（见技术设计 7.9、4.9）。
 *
 * <p>上传目录必须在 JAR 之外，重新部署才不会覆盖用户上传的图片；{@code public}
 * 与 {@code private} 两个子目录分离，Nginx 只映射 public。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "file")
public class FileProperties {

    /** 上传根目录（JAR 之外）。 */
    private String uploadRoot = "./data/upload";

    /** 公开文件访问前缀，Nginx 直接映射到 uploadRoot/public。 */
    private String publicPrefix = "/upload/public";

    /** 私有文件访问前缀（仅供后端签发临时地址时拼接，Nginx 不配置映射）。 */
    private String privatePrefix = "/upload/private";

    /** 单文件大小上限，字节，默认 5 MB。 */
    private long maxSize = 5 * 1024 * 1024L;

    /** 允许的扩展名（小写，不含点）。 */
    private Set<String> allowedExtensions = new LinkedHashSet<>(
            java.util.List.of("jpg", "jpeg", "png", "webp", "gif", "pdf"));

    /** 图片统一压缩后的长边像素，默认 1280。 */
    private int imageMaxEdge = 1280;

    /** 图片压缩质量，0～1，默认 0.8。 */
    private double imageQuality = 0.8D;

    /** 超过该大小才压缩，避免小图被重编码反而变大。 */
    private long compressThreshold = 200 * 1024L;
}
