package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AnnouncementResponse
{
    private Long announcementId;
    private Long authorId;
    private String authorName;
    private String title;
    private String content;
    private String pinned;
    private Long readCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
