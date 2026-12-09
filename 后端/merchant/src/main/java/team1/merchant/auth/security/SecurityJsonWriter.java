package team1.merchant.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import team1.merchant.common.api.Result;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 过滤器链里的统一 JSON 输出。
 *
 * <p>认证/授权失败发生在进入 Controller 之前，{@code @RestControllerAdvice} 捕获不到，
 * 所以入口点与拒绝处理器必须自己写响应体；格式与全局异常处理器保持一致
 * （{@code {code, message, data, traceId}}），前端不需要分辨错误来自哪一层。</p>
 */
final class SecurityJsonWriter {

    private SecurityJsonWriter() {
    }

    static void write(ObjectMapper objectMapper, HttpServletResponse response,
                      HttpStatus status, Result<?> body) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
