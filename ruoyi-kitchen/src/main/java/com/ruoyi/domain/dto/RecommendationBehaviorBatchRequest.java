package com.ruoyi.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** 推荐行为批量上报请求。 */
@Getter
@Setter
public class RecommendationBehaviorBatchRequest
{
    @Valid
    @NotEmpty(message = "行为列表不能为空")
    @Size(max = 50, message = "单次最多上报50条行为")
    private List<RecommendationBehaviorRequest> behaviors;
}
