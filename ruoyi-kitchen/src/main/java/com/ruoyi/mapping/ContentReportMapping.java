package com.ruoyi.mapping;

import com.ruoyi.domain.dto.ContentReportRequest;
import com.ruoyi.domain.entity.ContentReport;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** 内容举报对象映射。 */
@Mapper(componentModel = "spring")
public interface ContentReportMapping
{
    @Mapping(target = "reportId", ignore = true)
    @Mapping(target = "reporterId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "handleAction", ignore = true)
    @Mapping(target = "handleRemark", ignore = true)
    @Mapping(target = "handleBy", ignore = true)
    @Mapping(target = "handleTime", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    ContentReport toEntity(ContentReportRequest source);
}
