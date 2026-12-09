package team1.merchant.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import team1.merchant.common.api.Result;
import team1.merchant.common.error.ErrorCode;

import java.io.IOException;

/**
 * 已登录但越权（403）：返回 10003。
 *
 * <p>管理端的模块权限不足走 70001，由 admin 模块的拦截器负责（5.5）。</p>
 */
@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        SecurityJsonWriter.write(objectMapper, response, HttpStatus.FORBIDDEN,
                Result.<Void>fail(ErrorCode.FORBIDDEN));
    }
}
