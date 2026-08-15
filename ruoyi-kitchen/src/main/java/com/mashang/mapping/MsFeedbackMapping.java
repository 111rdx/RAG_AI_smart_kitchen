package com.mashang.mapping;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.create.MsFeedbackCreate;
import com.mashang.domain.entity.MsFeedback;
import com.mashang.domain.vo.MsFeedbackDetail;
import com.mashang.domain.vo.MsFeedbackVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsFeedbackMapping {

    MsFeedbackMapping INSTANCE = Mappers.getMapper(MsFeedbackMapping.class);

    Page<MsFeedbackVo> topage(Page<MsFeedback> page);

    MsFeedbackVo toVo(MsFeedback msFeedback);

    MsFeedbackDetail toDetail(MsFeedback msFeedback);

    MsFeedback toCreate(MsFeedbackCreate msFeedbackCreate);
}
