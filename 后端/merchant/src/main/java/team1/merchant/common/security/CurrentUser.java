package team1.merchant.common.security;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 当前身份的静态读取入口，业务代码统一用这里取 accountId / merchantId。
 *
 * <p>{@code merchantId} 只能来自令牌，不能来自请求参数——这是“禁止改参数访问
 * 他人数据”的落点（见 5.5、6.2）。</p>
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    /**
     * 取当前身份，未登录直接抛 10002。
     */
    public static LoginUser require() {
        LoginUser loginUser = CurrentUserHolder.get();
        if (loginUser == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return loginUser;
    }

    /**
     * 取当前身份，未登录返回 {@code null}（用于可匿名场景）。
     */
    public static LoginUser getOrNull() {
        return CurrentUserHolder.get();
    }

    public static boolean isLogin() {
        return CurrentUserHolder.get() != null;
    }

    public static Role role() {
        return require().role();
    }

    /**
     * 当前账号 ID（用户/商家身份），未登录抛 10002。
     */
    public static Long accountId() {
        LoginUser loginUser = require();
        if (loginUser.accountId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return loginUser.accountId();
    }

    /**
     * 当前商家 ID，未登录抛 10002，令牌里没有商家档案抛 10003。
     */
    public static Long merchantId() {
        LoginUser loginUser = require();
        if (loginUser.merchantId() == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "当前身份不是商家身份");
        }
        return loginUser.merchantId();
    }

    /**
     * 当前管理员 ID，未登录或非管理端抛 10003。
     */
    public static Long adminId() {
        LoginUser loginUser = require();
        if (loginUser.adminId() == null) {
            throw new BizException(ErrorCode.MODULE_PERMISSION_DENIED);
        }
        return loginUser.adminId();
    }
}
