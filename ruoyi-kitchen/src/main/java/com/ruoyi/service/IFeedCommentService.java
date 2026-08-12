package com.ruoyi.service;

import com.ruoyi.domain.dto.FeedCommentRequest;
import com.ruoyi.domain.vo.FeedCommentResponse;

import java.util.List;

public interface IFeedCommentService
{
    List<FeedCommentResponse> listComments(Long feedId, Long userId);

    Long createComment(Long feedId, Long userId, FeedCommentRequest request);

    void deleteComment(Long feedId, Long commentId, Long userId);

    void likeComment(Long feedId, Long commentId, Long userId);

    void unlikeComment(Long feedId, Long commentId, Long userId);
}
