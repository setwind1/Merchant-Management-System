package team1.merchant.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>三个内置插件：</p>
 * <ul>
 *   <li>分页：统一 {@code page/size}，默认上限与 8.5 保持一致（100）；</li>
 *   <li>乐观锁：{@code @Version} 字段的条件更新，对应 7.3 的并发手段；</li>
 *   <li>防全表更新/删除：没有 where 条件的 update/delete 直接拦截，避免误操作。</li>
 * </ul>
 *
 * <p>逻辑删除不在这里配：{@code deleted} 已在 application.yml 的 global-config 中声明。</p>
 */
@Configuration
@MapperScan(basePackages = "team1.merchant", annotationClass = Mapper.class)
public class MybatisPlusConfig {

    private static final long MAX_PAGE_SIZE = 100L;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(MAX_PAGE_SIZE);
        // 页码超过总页数时不回到第一页，保持“空列表”语义，避免前端翻页跳变
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);

        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());
        return interceptor;
    }
}
