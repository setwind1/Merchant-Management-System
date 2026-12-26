package team1.merchant.admin.service;

import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 管理员密码强度规则（本人改密、新增管理员、重置密码统一使用）。
 *
 * <p>约束：8–64 位 ASCII 可见字符（不含空格），至少包含一个字母和一个数字。
 * 限制在 BCrypt 的 72 字节有效输入范围内，避免超长密码被静默截断。</p>
 */
public final class AdminPasswordPolicy {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 64;

    private AdminPasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码长度需为 8–64 位");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (c < 0x21 || c > 0x7E) {
                throw new BizException(ErrorCode.PARAM_INVALID, "密码只能包含 ASCII 可见字符，不能有空格");
            }
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码必须同时包含字母和数字");
        }
    }
}
