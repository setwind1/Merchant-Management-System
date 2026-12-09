package team1.merchant.infra.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import team1.merchant.common.properties.FeatureProperties;

import java.time.Duration;
import java.util.Collection;

/**
 * Redis 访问封装，所有业务模块只通过它读写缓存。
 *
 * <p>两件事在这里做掉，业务代码不用重复写：</p>
 * <ol>
 *   <li><b>降级</b>：{@code feature.redis.enabled=false} 或 Redis 抛异常时，读返回 null、
 *       写静默失败、{@code setIfAbsent} 返回 true（让请求继续走数据库唯一索引），
 *       业务主流程不中断（10.3）；</li>
 *   <li><b>类型转换</b>：值以 JSON 存储，取值时按调用方给的类型反序列化，
 *       不依赖 Jackson 的多态类型信息（避免反序列化成 LinkedHashMap 或安全风险）。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    private final FeatureProperties featureProperties;

    /**
     * Redis 是否可用（开关打开）。业务在需要“严格幂等/严格限流”时可以据此选择策略。
     */
    public boolean isEnabled() {
        return featureProperties.getRedis().isEnabled();
    }

    public void set(String key, Object value) {
        if (!isEnabled()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, value);
        } catch (Exception e) {
            log.warn("Redis 写入失败，已忽略 key={}", key, e);
        }
    }

    public void set(String key, Object value, Duration ttl) {
        if (!isEnabled()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, value, ttl);
        } catch (Exception e) {
            log.warn("Redis 写入失败，已忽略 key={}", key, e);
        }
    }

    /**
     * 取缓存并转成指定类型，未命中或 Redis 不可用时返回 {@code null}。
     */
    public <T> T get(String key, Class<T> type) {
        if (!isEnabled()) {
            return null;
        }
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value == null) {
                return null;
            }
            if (type.isInstance(value)) {
                return type.cast(value);
            }
            return objectMapper.convertValue(value, type);
        } catch (Exception e) {
            log.warn("Redis 读取失败，按未命中处理 key={}", key, e);
            return null;
        }
    }

    /**
     * 取字符串值（验证码、幂等键等纯文本场景）。
     */
    public String getString(String key) {
        return get(key, String.class);
    }

    /**
     * SET NX + 过期时间。Redis 不可用时返回 {@code true}，把防重交给数据库唯一索引（D-06）。
     */
    public boolean setIfAbsent(String key, Object value, Duration ttl) {
        if (!isEnabled()) {
            log.warn("Redis 未启用，幂等/去重降级为数据库唯一索引 key={}", key);
            return true;
        }
        try {
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, value, ttl);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            log.warn("Redis SETNX 失败，按可用处理（交由数据库兜底） key={}", key, e);
            return true;
        }
    }

    public boolean delete(String key) {
        if (!isEnabled()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.delete(key));
        } catch (Exception e) {
            log.warn("Redis 删除失败，已忽略 key={}", key, e);
            return false;
        }
    }

    public long delete(Collection<String> keys) {
        if (!isEnabled() || keys == null || keys.isEmpty()) {
            return 0L;
        }
        try {
            Long count = redisTemplate.delete(keys);
            return count == null ? 0L : count;
        } catch (Exception e) {
            log.warn("Redis 批量删除失败，已忽略 keys={}", keys, e);
            return 0L;
        }
    }

    public boolean hasKey(String key) {
        if (!isEnabled()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("Redis 判断键是否存在失败，按不存在处理 key={}", key, e);
            return false;
        }
    }

    /**
     * 自增计数（限流、频控），返回自增后的值；Redis 不可用时返回 0，调用方应视为“未计数”并放行。
     */
    public long increment(String key, long delta, Duration ttl) {
        if (!isEnabled()) {
            return 0L;
        }
        try {
            Long value = redisTemplate.opsForValue().increment(key, delta);
            // 第一次自增时补上过期时间，避免计数键永久驻留
            if (value != null && value == delta) {
                redisTemplate.expire(key, ttl);
            }
            return value == null ? 0L : value;
        } catch (Exception e) {
            log.warn("Redis 自增失败，按未计数处理 key={}", key, e);
            return 0L;
        }
    }

    public boolean expire(String key, Duration ttl) {
        if (!isEnabled()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.expire(key, ttl));
        } catch (Exception e) {
            log.warn("Redis 设置过期时间失败，已忽略 key={}", key, e);
            return false;
        }
    }

    /**
     * 剩余有效期（秒），-1 表示永不过期，-2 表示键不存在，Redis 不可用时返回 -2。
     */
    public long getExpireSeconds(String key) {
        if (!isEnabled()) {
            return -2L;
        }
        try {
            Long expire = redisTemplate.getExpire(key);
            return expire == null ? -2L : expire;
        } catch (Exception e) {
            log.warn("Redis 查询过期时间失败 key={}", key, e);
            return -2L;
        }
    }
}
