package team1.merchant.common.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 客户端 IP 工具：审计日志记录操作人 IP 用（见 5.8.2）。
 *
 * <p>部署在 Nginx 之后，真实 IP 在 {@code X-Forwarded-For} 的第一段。</p>
 */
public final class IpUtils {

    private static final String UNKNOWN = "unknown";
    private static final String LOCALHOST_V6 = "0:0:0:0:0:0:0:1";
    private static final String LOCALHOST_V4 = "127.0.0.1";
    /** dashboard audit_log.ip 是 varchar(45)，IPv6 最长 45 字符。 */
    private static final int MAX_IP_LENGTH = 45;

    private IpUtils() {
    }

    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (isValid(ip)) {
            // 可能有多级代理，取第一段
            int comma = ip.indexOf(',');
            return normalize(comma > 0 ? ip.substring(0, comma) : ip);
        }
        ip = request.getHeader("X-Real-IP");
        if (isValid(ip)) {
            return normalize(ip);
        }
        ip = request.getHeader("Proxy-Client-IP");
        if (isValid(ip)) {
            return normalize(ip);
        }
        ip = request.getHeader("WL-Proxy-Client-IP");
        if (isValid(ip)) {
            return normalize(ip);
        }
        return normalize(request.getRemoteAddr());
    }

    /**
     * 取当前请求的客户端 IP；不在请求线程中（定时任务、MQ 消费者）时返回 {@code null}。
     */
    public static String currentIp() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return getClientIp(servletAttributes.getRequest());
        }
        return null;
    }

    private static boolean isValid(String ip) {
        return ip != null && !ip.isBlank() && !UNKNOWN.equalsIgnoreCase(ip);
    }

    private static String normalize(String ip) {
        if (ip == null) {
            return null;
        }
        String trimmed = ip.trim();
        if (LOCALHOST_V6.equals(trimmed)) {
            trimmed = LOCALHOST_V4;
        }
        return trimmed.length() > MAX_IP_LENGTH ? trimmed.substring(0, MAX_IP_LENGTH) : trimmed;
    }
}
