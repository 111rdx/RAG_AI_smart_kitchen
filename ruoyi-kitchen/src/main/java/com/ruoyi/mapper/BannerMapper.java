package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.Banner;
import com.ruoyi.domain.vo.BannerResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BannerMapper extends BaseMapper<Banner>
{
    List<BannerResponse> selectAdminList();

    BannerResponse selectAdminById(Long bannerId);

    List<BannerResponse> selectPublicList(@Param("currentTime") LocalDateTime currentTime);

    List<Banner> selectAllForUpdate();

    int updateSortNo(@Param("bannerId") Long bannerId, @Param("sortNo") int sortNo);

    int increaseShowCount(@Param("bannerId") Long bannerId, @Param("count") long count);

    int increaseClickCount(@Param("bannerId") Long bannerId, @Param("count") long count);
}
