package team1.merchant.infra.cache;

/**
 * Redis 键规划（见《后端总体设计文档》10.1）。
 *
 * <p>键名统一“业务:对象:标识”的冒号格式，禁止裸键，否则多环境共用实例时必然冲突。
 * 所有键必须从这里生成，不允许在业务代码里拼字符串。</p>
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** 令牌黑名单：注销、封禁、改密后强制失效，TTL 与令牌一致（7 天）。 */
    public static String authBlack(String jti) {
        return "auth:black:" + jti;
    }

    /**
     * 账号级阻断标记：封禁或注销后写入，令牌未过期也直接拒绝。
     *
     * <p>注销单个 jti 覆盖不了该账号已签发的全部令牌，所以另设账号级标记；
     * 由管理端在封禁/注销时写入（admin 模块），JWT 过滤器每个请求检查一次。</p>
     */
    public static String authBlockedAccount(Long accountId) {
        return "auth:blocked:" + accountId;
    }

    /** 短信验证码，TTL 5 分钟。 */
    public static String smsCode(String phone) {
        return "sms:code:" + phone;
    }

    /** 管理端图形验证码，TTL 2 分钟。 */
    public static String captcha(String captchaId) {
        return "captcha:" + captchaId;
    }

    /**
     * 短信频控计数，三个粒度：1m / 1h / 1d。
     */
    public static String smsLimit(String scene, String phone, String window) {
        return "sms:limit:" + scene + ":" + phone + ":" + window;
    }

    /** 下单幂等占位，TTL 10 分钟（BR-20）。 */
    public static String orderIdem(Long accountId, String requestId) {
        return "order:idem:" + accountId + ":" + requestId;
    }

    /** 队列快照缓存，TTL 30 秒（6.4）。 */
    public static String merchantQueue(Long merchantId) {
        return "merchant:queue:" + merchantId;
    }

    /** 菜单（含售空与缺料推导结果）缓存，TTL 60 秒（6.6）。 */
    public static String merchantMenu(Long merchantId) {
        return "merchant:menu:" + merchantId;
    }

    /** 接口限流计数，TTL 1 分钟（11.6）。 */
    public static String rateLimit(String scene, String key) {
        return "rate:" + scene + ":" + key;
    }

    /** WebSocket 在线状态，心跳续期 5 分钟。 */
    public static String wsOnline(Long merchantId) {
        return "ws:online:" + merchantId;
    }

    /** MQ 消费去重，TTL 24 小时（9.2）。 */
    public static String mqDedup(String eventType, Object bizId) {
        return "mq:dedup:" + eventType + ":" + bizId;
    }

    /** 资质到期提醒去重：同一商家、同一资质、同一提醒日只发一次（4.11）。 */
    public static String qualificationExpire(Long merchantId, String qualType, java.time.LocalDate remindDate) {
        return "notify:qual-expire:" + merchantId + ":" + qualType + ":" + remindDate;
    }
}
