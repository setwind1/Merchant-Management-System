package team1.merchant.infra.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 定时任务总开关。
 *
 * <p>具体任务放在各自业务模块的 {@code task} 包下（order 超时扫描、notify 重试、stats 日汇总），
 * 不放在 infra：infra 不允许反向依赖业务模块（4.2）。</p>
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
