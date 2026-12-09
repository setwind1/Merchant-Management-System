package team1.merchant.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 事务配置。
 *
 * <p>这里只做一件事：把事务拦截器的 order 调到 cglib 代理的最外层之外一层，
 * 使 {@link team1.merchant.common.audit.AuditLogAspect}（order =
 * {@code LOWEST_PRECEDENCE}）运行在事务内部。</p>
 *
 * <p>为什么必须这样：敏感操作的审计要求“写失败则业务回滚”（BR-32），
 * 如果切面在事务外面，审计 insert 会自己开事务并先提交，回滚就回不掉。</p>
 *
 * <p>{@code proxyTargetClass = true} 与 Spring Boot 默认一致；若用 JDK 代理，
 * 没有接口的 Service 不会被代理，事务会静默失效。</p>
 */
@Configuration
@EnableTransactionManagement(order = Ordered.LOWEST_PRECEDENCE - 100, proxyTargetClass = true)
public class TransactionConfig {
}
