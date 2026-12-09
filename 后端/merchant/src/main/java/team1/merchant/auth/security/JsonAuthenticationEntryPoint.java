package team1.merchant.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import team1.merchant.common.api.Result;
import team1.merchant.common.error.ErrorCode;

import java.io.IOException;

/**
 * 未认证入口（401）：返回 10002，与登录页“令牌失效请重新登录”的文案对应。
 */
@Component
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        SecurityJsonWriter.write(objectMapper, response, HttpStatus.UNAUTHORIZED,
                Result.<Void>fail(ErrorCode.UNAUTHORIZED));
    }
}
