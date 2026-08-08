package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** 动态评论及其直属回复。 */
@Getter
@Setter
public class FeedCommentResponse
{
    private Long commentId;
    private Long parentCommentId;
    private Long userId;
    private String userName;
    private String userAvatar;
    private Long replyUserId;
    private String replyUserName;
    private String content;
    private Integer likeCount;
    private Boolean liked;
    private LocalDateTime createTime;
    private List<FeedCommentResponse> replies = new ArrayList<>();
}
