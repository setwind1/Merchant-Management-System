package team1.merchant.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import team1.merchant.common.constant.CommonConstants;

import java.io.IOException;
import java.util.UUID;

/**
 * traceId 过滤器：为每个请求生成（或沿用上游传入的）traceId，写入 MDC 与响应头。
 *
 * <p>响应体里的 traceId 由 {@code Result} 构造时从 MDC 读取，因此本过滤器必须
 * 在业务处理之前执行；{@code @Order(HIGHEST_PRECEDENCE)} 保证它排在
 * Spring Security 过滤器链之前，认证失败时响应里同样带 traceId。</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    private static final int MAX_TRACE_ID_LENGTH = 64;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = resolveTraceId(request);
        MDC.put(CommonConstants.TRACE_ID, traceId);
        // 先写响应头，业务异常由全局处理器兜底时也能带上
        response.setHeader(CommonConstants.TRACE_ID_HEADER, traceId);

        long start = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long cost = System.currentTimeMillis() - start;
            if (log.isDebugEnabled()) {
                log.debug("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(),
                        response.getStatus(), cost);
            }
            MDC.remove(CommonConstants.TRACE_ID);
        }
    }

    private String resolveTraceId(HttpServletRequest request) {
        String traceId = request.getHeader(CommonConstants.TRACE_ID_HEADER);
        if (traceId == null || traceId.isBlank() || traceId.length() > MAX_TRACE_ID_LENGTH) {
            // 12 位十六进制，与接口文档示例 7f3c2a9e4b1d 同口径
            return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        }
        return traceId.trim();
    }
}
