package com.ruoyi.service;

import com.ruoyi.domain.dto.BannerSaveRequest;
import com.ruoyi.domain.vo.BannerImageResponse;
import com.ruoyi.domain.vo.BannerResponse;
import com.ruoyi.enums.banner.BannerMoveDirection;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IBannerService
{
    List<BannerResponse> listAdmin();

    BannerResponse getAdmin(Long bannerId);

    List<BannerResponse> listVisible();

    Long create(BannerSaveRequest request);

    void update(Long bannerId, BannerSaveRequest request);

    void changeStatus(Long bannerId, String status);

    void move(Long bannerId, BannerMoveDirection direction);

    void delete(Long bannerId);

    BannerImageResponse uploadImage(MultipartFile file);
}
