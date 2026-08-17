package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.entity.Feed;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.domain.vo.FeedTopicResponse;
import com.ruoyi.domain.vo.RecommendationCandidateRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Collection;

@Mapper
public interface FeedMapper extends BaseMapper<Feed>
{
    List<FeedRecord> selectPublicList(@Param("query") FeedQuery query);

    List<FeedRecord> selectFollowingList(@Param("userId") Long userId, @Param("query") FeedQuery query);

    List<FeedRecord> selectFavoritePublicList(@Param("userId") Long userId, @Param("query") FeedQuery query);

    List<FeedRecord> selectLikedPublicList(@Param("userId") Long userId, @Param("query") FeedQuery query);

    FeedRecord selectPublicById(Long feedId);

    List<FeedRecord> selectPublicByIds(@Param("userId") Long userId, @Param("feedIds") Collection<Long> feedIds);

    List<RecommendationCandidateRecord> selectRecommendationCandidates(@Param("userId") Long userId,
            @Param("query") FeedQuery query, @Param("categoryIds") Collection<Long> categoryIds,
            @Param("topics") Collection<String> topics, @Param("channel") String channel,
            @Param("limit") int limit, @Param("seed") long seed);

    List<FeedRecord> selectOwnerList(@Param("authorId") Long authorId, @Param("query") FeedQuery query);

    FeedRecord selectOwnerById(@Param("feedId") Long feedId, @Param("authorId") Long authorId);

    List<FeedRecord> selectAdminList(@Param("query") FeedQuery query);

    FeedRecord selectAdminById(Long feedId);

    List<FeedTopicResponse> selectHotTopics(@Param("limit") int limit);

    int increaseLikeCount(Long feedId);

    int decreaseLikeCount(Long feedId);

    int increaseCommentCount(Long feedId);

    int decreaseCommentCount(@Param("feedId") Long feedId, @Param("count") int count);

    int clearRejectReason(Long feedId);
}
