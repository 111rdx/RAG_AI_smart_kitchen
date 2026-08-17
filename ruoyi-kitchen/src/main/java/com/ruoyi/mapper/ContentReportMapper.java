package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.ContentReport;
import com.ruoyi.domain.vo.ContentReportResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ContentReportMapper extends BaseMapper<ContentReport>
{
    List<ContentReportResponse> selectByReporterId(Long reporterId);

    List<ContentReportResponse> selectAdminList(@Param("status") String status);

    ContentReportResponse selectResponseById(Long reportId);
}
