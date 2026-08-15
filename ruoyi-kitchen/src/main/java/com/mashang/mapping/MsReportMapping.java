//package com.mashang.mapping;
//
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.create.MsFeedbackCreate;
//import com.mashang.domain.entity.MsFeedback;
//import com.mashang.domain.entity.MsReport;
//import com.mashang.domain.vo.MsFeedbackDetail;
//import com.mashang.domain.vo.MsFeedbackVo;
//import com.mashang.domain.vo.MsReportDetail;
//import com.mashang.domain.vo.MsReportVo;
//import org.mapstruct.Mapper;
//import org.mapstruct.factory.Mappers;
//
//@Mapper
//public interface MsReportMapping {
//
//    MsReportMapping INSTANCE = Mappers.getMapper(MsReportMapping.class);
//
//    Page<MsReportVo> topage(Page<MsReport> page);
//
//    MsReportDetail toDetail(MsReport msReport);
//
////    MsReport toCreate(MsReportCreate msReportCreate);
//}
