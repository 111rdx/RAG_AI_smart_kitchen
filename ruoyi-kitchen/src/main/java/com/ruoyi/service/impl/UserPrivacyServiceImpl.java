package com.ruoyi.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.vo.BlacklistUserResponse;
import com.ruoyi.mapper.UserBlacklistMapper;
import com.ruoyi.service.IUserPrivacyService;
import com.ruoyi.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserPrivacyServiceImpl implements IUserPrivacyService
{
    private final UserBlacklistMapper blacklistMapper;
    private final SysUserMapper userMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void block(Long userId, Long blockedUserId)
    {
        if (userId.equals(blockedUserId)) throw new ServiceException("不能拉黑自己");
        if (userMapper.selectUserById(blockedUserId) == null) throw new ServiceException("用户不存在");
        blacklistMapper.insertIgnore(userId, blockedUserId);
    }

    @Override
    public void unblock(Long userId, Long blockedUserId)
    {
        blacklistMapper.deleteByPair(userId, blockedUserId);
    }

    @Override
    public List<BlacklistUserResponse> listBlockedUsers(Long userId)
    {
        return blacklistMapper.selectBlockedUsers(userId);
    }

    @Override
    public boolean hasBlockedRelationship(Long firstUserId, Long secondUserId)
    {
        return firstUserId != null && secondUserId != null && blacklistMapper.existsBlockedRelationship(firstUserId, secondUserId);
    }
}
