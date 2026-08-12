package com.ruoyi.common.core.page;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "分页条件")
public class PageQuery {

    @Schema(description = "页码", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "页码不能为空")
    private int pageNum;

    @Schema(description = "大小", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "大小不能为空")
    private int pageSize;
}
