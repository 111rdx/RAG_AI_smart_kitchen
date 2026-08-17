package com.mashang.mapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.create.MsReportCreate;
import com.mashang.domain.entity.MsReport;
import com.mashang.domain.vo.MsReportDetail;
import com.mashang.domain.vo.MsReportUserDetail;
import com.mashang.domain.vo.MsReportUserVo;
import com.mashang.domain.vo.MsReportVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsReportMapping {

    MsReportMapping INSTANCE = Mappers.getMapper(MsReportMapping.class);

    MsReportVo toVo(MsReport msReport);

    Page<MsReportVo> topage(Page<MsReport> page);

    MsReportUserVo toUserVo(MsReport msReport);

    Page<MsReportUserVo> toUserpage(Page<MsReport> page);

    MsReportDetail toDetail(MsReport msReport);

    MsReportUserDetail toUserDetail(MsReport msReport);

    MsReport toCreate(MsReportCreate msReportCreate);
}
