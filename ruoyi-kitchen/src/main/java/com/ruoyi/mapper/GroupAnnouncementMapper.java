package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.GroupAnnouncement;
import com.ruoyi.domain.vo.AnnouncementResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GroupAnnouncementMapper extends BaseMapper<GroupAnnouncement>
{
    List<AnnouncementResponse> selectAnnouncements(Long conversationId);

    int insertReadIgnore(Long announcementId, Long userId);
}
