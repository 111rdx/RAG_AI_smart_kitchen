package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_group_announcement")
public class GroupAnnouncement
{
    @TableId(value = "announcement_id", type = IdType.AUTO)
    private Long announcementId;
    private Long conversationId;
    private Long authorId;
    private String title;
    private String content;
    private String pinned;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
