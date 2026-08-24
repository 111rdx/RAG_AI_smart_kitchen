package com.mashang.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import java.util.Date;

@Data
public class MsRecipe {

    @TableId(type = IdType.AUTO)
    private Long recipeId;
    private Long authorId;
    private Long categoryId;
    private String title;
    private String coverUrl;
    private String summary;
    private String difficulty;
    private Long cookMinutes;
    private Long servings;
    private String ingredientsJson;
    private String stepsJson;
    private String tagsJson;
    private String tips;
    private String auditStatus;
    private String publishStatus;
    private Long auditBy;
    private Date auditTime;
    private String rejectReason;
    private Long likeCount;
    private Long favoriteCount;
    private Long commentCount;
    private Long viewCount;
    private Date publishedTime;
    private String delFlag;
    private Date createTime;
    private Date updateTime;
}
