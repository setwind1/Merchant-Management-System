package team1.merchant.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import team1.merchant.auth.token.JwtTokenService;
import team1.merchant.common.constant.CommonConstants;
import team1.merchant.common.security.CurrentUserHolder;
import team1.merchant.common.security.LoginUser;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器：解析令牌，写入 Spring Security 上下文与 {@link CurrentUserHolder}。
 *
 * <p>本过滤器不负责拒绝请求——无效令牌只是“不设置认证”，由过滤器链的授权规则
 * 与 {@link JsonAuthenticationEntryPoint} 统一返回 401。这样白名单接口带一个
 * 过期令牌也不会被拦住。</p>
 *
 * <p>请求结束时清理 {@link CurrentUserHolder}，避免线程池复用导致身份串号。</p>
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String token = resolveToken(request);
            if (StringUtils.hasText(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
                LoginUser loginUser = jwtTokenService.parse(token);
                if (loginUser != null) {
                    CurrentUserHolder.set(loginUser);
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + loginUser.role().name()));
                    var authentication = new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            CurrentUserHolder.clear();
        }
    }

    /**
     * 从 {@code Authorization} 头取令牌，兼容省略 {@code Bearer } 前缀的调试请求
     * （微信小程序端的 uni.request 封装默认带前缀）。
     */
    public static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(CommonConstants.TOKEN_HEADER);
        if (!StringUtils.hasText(header)) {
            return null;
        }
        String trimmed = header.trim();
        if (trimmed.startsWith(CommonConstants.TOKEN_PREFIX)) {
            String token = trimmed.substring(CommonConstants.TOKEN_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return trimmed;
    }
}
