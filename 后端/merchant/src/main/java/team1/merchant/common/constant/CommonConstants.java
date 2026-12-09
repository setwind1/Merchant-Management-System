package team1.merchant.common.constant;

/**
 * 全局常量：请求头、MDC 键、分页默认值。
 *
 * <p>路径前缀（{@code /api/app/user/**} 等）与角色绑定，放在 auth 模块的
 * {@code SecurityPaths} 里，不在这里。</p>
 */
public final class CommonConstants {

    private CommonConstants() {
    }

    /** MDC 中的 traceId 键，日志 pattern 与响应体共用。 */
    public static final String TRACE_ID = "traceId";

    /** 响应头与请求头中的 traceId 名称。 */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 令牌请求头。 */
    public static final String TOKEN_HEADER = "Authorization";

    /** 令牌前缀。 */
    public static final String TOKEN_PREFIX = "Bearer ";

    /** 预留的接口版本请求头（本期不启用，见 8.1）。 */
    public static final String API_VERSION_HEADER = "X-Api-Version";

    /** 统一接口前缀。 */
    public static final String API_PREFIX = "/api";

    /** 默认页码（从 1 开始）。 */
    public static final int DEFAULT_PAGE = 1;

    /** 默认每页条数。 */
    public static final int DEFAULT_PAGE_SIZE = 10;

    /** 每页条数上限（见 8.5）。 */
    public static final int MAX_PAGE_SIZE = 100;
}
