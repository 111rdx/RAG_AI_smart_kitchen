package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsReport;
import com.mashang.mapper.MsReportMapper;
import com.mashang.service.IMsReportService;
import org.springframework.stereotype.Service;

@Service
public class MsReportServiceImpl extends ServiceImpl<MsReportMapper, MsReport> implements IMsReportService {
}
