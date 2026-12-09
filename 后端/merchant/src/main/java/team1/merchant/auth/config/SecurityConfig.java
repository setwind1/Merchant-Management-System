package team1.merchant.auth.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;
import team1.merchant.auth.security.AuthPaths;
import team1.merchant.auth.security.JsonAccessDeniedHandler;
import team1.merchant.auth.security.JsonAuthenticationEntryPoint;
import team1.merchant.auth.security.JwtAuthenticationFilter;

/**
 * 鉴权配置：三条业务过滤器链 + 白名单链 + 入驻链 + 兜底链（见 5.4）。
 *
 * <pre>
 * 顺序  匹配路径                    允许角色        说明
 *  1   /api/auth/login 等白名单      匿名           登录、验证码、商家浏览、接口文档、错误页
 *  2   /api/auth/**                 已登录          切换身份、注销、绑定手机号
 *  3   /api/app/files/**            已登录          文件上传与鉴权下载（用户与商家共用）
 *  4   /api/app/merchant/apply/**   已登录          入驻申请（账号此时通常还没有商家档案）
 *  5   /api/app/user/**             USER           用户端
 *  6   /api/app/merchant/**         MERCHANT       商家端（claims 必带 merchantId）
 *  7   /api/admin/**                ADMIN          管理端（模块权限另由 admin 模块校验）
 *  8   /**                          拒绝           未声明路径一律不允许
 * </pre>
 *
 * <p>三条业务身份链互相独立，不复用同一个 {@code SecurityFilterChain}：路径前缀即角色边界，
 * 前端改参数无法越界。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String ROLE_USER = "USER";
    private static final String ROLE_MERCHANT = "MERCHANT";
    private static final String ROLE_ADMIN = "ADMIN";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JsonAuthenticationEntryPoint authenticationEntryPoint;
    private final JsonAccessDeniedHandler accessDeniedHandler;
    private final CorsConfigurationSource corsConfigurationSource;

    /**
     * 白名单链：必须匿名可访问的入口。
     */
    @Bean
    @Order(1)
    public SecurityFilterChain whitelistFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.WHITELIST);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    /**
     * 认证相关但需要登录的接口：切换身份、注销、绑定手机号。
     */
    @Bean
    @Order(2)
    public SecurityFilterChain authFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.AUTH);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
        return http.build();
    }

    /**
     * 文件上传与访问链：只要求已登录，不区分角色。
     *
     * <p>入驻申请使用 USER 令牌上传资质文件，所以不能挂在商家链下。</p>
     */
    @Bean
    @Order(3)
    public SecurityFilterChain fileFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.FILES);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
        return http.build();
    }

    /**
     * 入驻申请链：只要求已登录，不要求 MERCHANT 角色。
     *
     * <p>原因：账号在提交入驻资料之前还没有商家档案，签不出 MERCHANT 令牌；
     * 如果这段也要求商家角色，就会出现“没有商家档案 → 不能提交入驻 → 永远没有商家档案”的死锁。</p>
     */
    @Bean
    @Order(4)
    public SecurityFilterChain merchantApplyFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.MERCHANT_APPLY, AuthPaths.MERCHANT_APPLY_SUB);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
        return http.build();
    }

    /**
     * 用户身份链。
     */
    @Bean
    @Order(5)
    public SecurityFilterChain appUserFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.APP_USER);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().hasRole(ROLE_USER));
        return http.build();
    }

    /**
     * 商家身份链：角色匹配即可进入，具体数据归属由 Service 第一行按 merchantId 校验（5.5）。
     */
    @Bean
    @Order(6)
    public SecurityFilterChain appMerchantFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.APP_MERCHANT);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().hasRole(ROLE_MERCHANT));
        return http.build();
    }

    /**
     * 管理端链：模块权限（@RequireModule）在 admin 模块的拦截器里做，见 5.5。
     */
    @Bean
    @Order(7)
    public SecurityFilterChain adminFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(AuthPaths.ADMIN);
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().hasRole(ROLE_ADMIN));
        return http.build();
    }

    /**
     * 兜底链：没有声明过的路径一律拒绝，避免“新加接口忘了配权限”变成默认放开。
     */
    @Bean
    @Order(8)
    public SecurityFilterChain fallbackFilterChain(HttpSecurity http) throws Exception {
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        return http.build();
    }

    /**
     * JwtAuthenticationFilter 是 {@code @Component}，Boot 会把它自动注册成 Servlet 过滤器；
     * 这里显式禁用自动注册，只在各条 SecurityFilterChain 内部生效——否则同一个过滤器会
     * 在 Security 链之外先跑一次，SecurityContext 会被随后的 SecurityContextHolderFilter 覆盖。
     */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration() {
        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(jwtAuthenticationFilter);
        registration.setEnabled(false);
        return registration;
    }

    /**
     * 各链共用的基础配置：无状态、关 CSRF、关表单登录、统一 401/403 输出。
     */
    private void applyCommon(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
    }
}
