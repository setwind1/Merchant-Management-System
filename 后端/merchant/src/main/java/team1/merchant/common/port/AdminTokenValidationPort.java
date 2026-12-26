package team1.merchant.common.port;

/**
 * 管理端令牌有效性端口（hexagonal port）。
 *
 * <p>管理端 JWT 解析时校验当前管理员状态与 {@code token_version}：管理员不存在、逻辑删除、
 * 已停用或版本不一致时，旧令牌直接失效。表归 admin 模块所有，auth 不能直接依赖
 * {@code AdminMapper}，因此把依赖反转成 common 里的接口，由 admin 模块提供实现。</p>
 *
 * <p>注意：本端口的默认兜底实现是“全部拒绝”，不是“放行”；缺少实现时不能让管理端令牌通过。</p>
 */
public interface AdminTokenValidationPort {

    /**
     * @param adminId      管理员 ID
     * @param tokenVersion 令牌签发时的版本声明
     * @return 当前管理员仍为 ENABLED、未逻辑删除且版本一致时返回 {@code true}
     */
    boolean isTokenValid(Long adminId, long tokenVersion);
}
