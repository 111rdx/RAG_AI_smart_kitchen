package com.ruoyi.service;

import com.ruoyi.domain.vo.BlacklistUserResponse;

import java.util.List;

public interface IUserPrivacyService
{
    void block(Long userId, Long blockedUserId);
    void unblock(Long userId, Long blockedUserId);
    List<BlacklistUserResponse> listBlockedUsers(Long userId);
    boolean hasBlockedRelationship(Long firstUserId, Long secondUserId);
}
