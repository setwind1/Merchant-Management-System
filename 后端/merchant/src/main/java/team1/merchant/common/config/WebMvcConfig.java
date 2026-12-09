package team1.merchant.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import team1.merchant.common.constant.CommonConstants;

import java.util.List;

/**
 * 跨域配置。
 *
 * <p>只在 Spring Security 的 CORS 过滤器里生效（{@code SecurityConfig} 引用本 Bean）。
 * 不再同时用 MVC 的 {@code addCorsMappings}：两套都开会让响应里出现重复的
 * {@code Access-Control-Allow-Origin}，浏览器会直接判定跨域失败。</p>
 *
 * <p>生产环境管理端与接口同域（Nginx 反代），本配置只服务于 Vue 3 开发服务器联调。</p>
 */
@Configuration
public class WebMvcConfig {

    private static final long MAX_AGE_SECONDS = 3600L;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        // 前端需要读 traceId，才能把页面报错与后端日志对上
        configuration.setExposedHeaders(List.of(CommonConstants.TRACE_ID_HEADER));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(MAX_AGE_SECONDS);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
