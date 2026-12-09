package team1.merchant.infra.file;

/**
 * 上传结果。
 *
 * @param fileId       上传记录 ID，供业务表保存（私有文件只存这个，不存路径）
 * @param relativePath 相对上传根目录的路径，后端鉴权下载时使用
 * @param url          公开文件的访问 URL；私有文件为 {@code null}
 * @param mimeType     MIME 类型
 * @param size         文件大小（字节，压缩后的实际大小）
 * @param publicFile   是否公开文件
 */
public record StoredFile(Long fileId, String relativePath, String url,
                         String mimeType, long size, boolean publicFile) {
}
