package team1.merchant.account.service;

import team1.merchant.account.dto.UpdateProfileRequest;
import team1.merchant.account.entity.UserProfile;

import java.util.Collection;
import java.util.Map;

/**
 * 用户档案服务（表 9：昵称、头像、性别、常用备注）。
 */
public interface UserProfileService {

    /**
     * 取用户档案，不存在抛 20001。
     */
    UserProfile get(Long accountId);

    /**
     * 取用户档案，不存在则补建（首次登录建号时调用）。
     */
    UserProfile getOrCreate(Long accountId);

    /**
     * 更新资料：只更新请求里出现的字段。
     */
    void update(Long accountId, UpdateProfileRequest request);

    /**
     * 批量取昵称（管理端列表补展示名用），不存在的账号不在结果中。
     */
    Map<Long, String> nicknames(Collection<Long> accountIds);
}
