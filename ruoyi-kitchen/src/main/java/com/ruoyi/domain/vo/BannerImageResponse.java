package com.ruoyi.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 轮播图图片上传结果。 */
@Getter
@AllArgsConstructor
public class BannerImageResponse
{
    private final String url;
    private final String fileName;
    private final String originalFilename;
}
