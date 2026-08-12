package com.ruoyi.service;

import com.ruoyi.domain.dto.ContentReportHandleRequest;
import com.ruoyi.domain.dto.ContentReportRequest;
import com.ruoyi.domain.vo.ContentReportResponse;
import java.util.List;

public interface IContentReportService
{
    Long create(Long reporterId, ContentReportRequest request);

    List<ContentReportResponse> listMine(Long reporterId);

    List<ContentReportResponse> listAdmin(String status);

    ContentReportResponse getAdmin(Long reportId);

    void handle(Long operatorId, Long reportId, ContentReportHandleRequest request);
}
