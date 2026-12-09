package team1.merchant.auth.security;

/**
 * 鉴权路径常量（见《后端总体设计文档》5.4）。
 *
 * <p>白名单只放“必须匿名”的入口：登录、验证码、字典/健康检查、接口文档与错误页。
 * <b>不把整个 {@code /api/auth/**} 放成匿名</b>——切换身份、注销、绑定手机号都要知道
 * “当前是谁”，放开会直接破坏数据隔离。</p>
 */
public final class AuthPaths {

    private AuthPaths() {
    }

    /** 登录与身份相关的接口（除白名单外都要求已登录）。 */
    public static final String AUTH = "/api/auth/**";

    /** 用户身份接口。 */
    public static final String APP_USER = "/api/app/user/**";

    /** 商家身份接口。 */
    public static final String APP_MERCHANT = "/api/app/merchant/**";

    /**
     * 入驻申请接口：尚未通过审核的账号只有 USER 身份，因此这一段不能要求 MERCHANT 角色，
     * 只要求“已登录”（详见 SecurityConfig 的入驻链）。
     */
    public static final String MERCHANT_APPLY = "/api/app/merchant/apply";
    public static final String MERCHANT_APPLY_SUB = "/api/app/merchant/apply/**";

    /** 管理端接口。 */
    public static final String ADMIN = "/api/admin/**";

    /**
     * 文件上传与访问：小程序端与商家端共用，只要求已登录（不区分角色）。
     * 入驻申请使用 USER 令牌上传资质，所以不能挂在商家链下。
     */
    public static final String FILES = "/api/app/files/**";

    /** 白名单：匿名可访问。 */
    public static final String[] WHITELIST = {
            "/api/auth/login",
            "/api/auth/sms/code",
            "/api/app/common/**",
            // 3.1.1：未登录也能浏览商家与菜单，因此商家发现类接口匿名放行（只读）
            "/api/app/user/merchants",
            "/api/app/user/merchants/**",
            // 5.1：管理端登录页需要先拿验证码、再登录，这两个入口必须匿名
            "/api/admin/auth/captcha",
            "/api/admin/auth/login",
            "/actuator/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/error",
            "/favicon.ico"
    };
}
