package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.GroupAnnouncement;
import com.ruoyi.domain.vo.AnnouncementResponse;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface GroupAnnouncementMapper extends BaseMapper<GroupAnnouncement>
{
    List<AnnouncementResponse> selectAnnouncements(Long conversationId);

    int insertReadIgnore(Long announcementId, Long userId);
}
