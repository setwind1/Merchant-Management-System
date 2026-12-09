package team1.merchant.common.security;

/**
 * 当前登录身份的线程上下文。
 *
 * <p>写入方是 auth 模块的 JWT 过滤器（每个请求进入时 set、结束时 clear），
 * 读取方是 Service 层归属校验与 common 的审计切面。用 ThreadLocal 而不是
 * Spring Security 的 SecurityContext，是为了让业务代码只依赖 common，
 * 不直接耦合 Security 的 API。</p>
 */
public final class CurrentUserHolder {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private CurrentUserHolder() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    /**
     * @return 当前身份；未登录时返回 {@code null}
     */
    public static LoginUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
