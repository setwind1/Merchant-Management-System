package team1.merchant.infra.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步线程池。
 *
 * <p>两类任务用途不同，必须分池，否则审计日志写库会把事件推送堵住：</p>
 * <ul>
 *   <li>{@code taskExecutor}：通用异步任务（事务提交后的事件处理、推送），
 *       满了由调用线程兜底执行，宁可慢一点也不能丢；</li>
 *   <li>{@code auditExecutor}：审计日志异步写，量小、可接受丢失，
 *       独立线程池避免与业务任务互相影响。</li>
 * </ul>
 *
 * <p>单机 2C4G 的规模，线程数给到 4 足够；线程名前缀便于在日志里区分。</p>
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    private static final int CORE_POOL_SIZE = 2;
    private static final int MAX_POOL_SIZE = 4;
    private static final int QUEUE_CAPACITY = 500;
    private static final int AWAIT_TERMINATION_SECONDS = 10;

    @Bean(name = "taskExecutor")
    @Primary
    public Executor taskExecutor() {
        return buildExecutor("task-", QUEUE_CAPACITY);
    }

    @Bean(name = "auditExecutor")
    public Executor auditExecutor() {
        return buildExecutor("audit-", QUEUE_CAPACITY);
    }

    private Executor buildExecutor(String threadNamePrefix, int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);
        executor.initialize();
        return executor;
    }
}
