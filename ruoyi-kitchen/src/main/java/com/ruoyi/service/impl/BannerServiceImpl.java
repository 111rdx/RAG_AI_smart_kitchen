package com.ruoyi.service.impl;

import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.domain.dto.BannerSaveRequest;
import com.ruoyi.domain.entity.Banner;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.BannerImageResponse;
import com.ruoyi.domain.vo.BannerResponse;
import com.ruoyi.enums.banner.BannerLinkType;
import com.ruoyi.enums.banner.BannerMoveDirection;
import com.ruoyi.enums.banner.BannerStatus;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.mapper.BannerMapper;
import com.ruoyi.mapper.RecipeCategoryMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.service.IBannerService;
import com.ruoyi.framework.config.ServerConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.net.URI;
import java.util.Iterator;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** 轮播图管理服务。 */
@Service
@RequiredArgsConstructor
public class BannerServiceImpl implements IBannerService
{
    static final int MAX_BANNER_COUNT = 8;
    static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final String[] ALLOWED_IMAGE_EXTENSIONS = {"jpg", "jpeg", "png"};

    private final BannerMapper bannerMapper;
    private final RecipeMapper recipeMapper;
    private final RecipeCategoryMapper categoryMapper;
    private final ServerConfig serverConfig;

    @Override
    public List<BannerResponse> listAdmin()
    {
        return bannerMapper.selectAdminList();
    }

    @Override
    public BannerResponse getAdmin(Long bannerId)
    {
        BannerResponse banner = bannerMapper.selectAdminById(bannerId);
        if (banner == null)
        {
            throw new ServiceException("轮播图不存在");
        }
        return banner;
    }

    @Override
    public List<BannerResponse> listVisible()
    {
        return bannerMapper.selectPublicList(LocalDateTime.now());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long create(BannerSaveRequest request)
    {
        validateRequest(request);
        List<Banner> banners = bannerMapper.selectAllForUpdate();
        if (banners.size() >= MAX_BANNER_COUNT)
        {
            throw new ServiceException("最多只能配置8张轮播图");
        }
        validatePosition(request.getSortNo(), banners.size() + 1);

        Banner banner = new Banner();
        applyRequest(banner, request);
        bannerMapper.insert(banner);
        banners.add(request.getSortNo() - 1, banner);
        normalizeSort(banners);
        return banner.getBannerId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(Long bannerId, BannerSaveRequest request)
    {
        validateRequest(request);
        List<Banner> banners = bannerMapper.selectAllForUpdate();
        Banner banner = removeFromList(banners, bannerId);
        validatePosition(request.getSortNo(), banners.size() + 1);
        applyRequest(banner, request);
        bannerMapper.updateById(banner);
        banners.add(request.getSortNo() - 1, banner);
        normalizeSort(banners);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void changeStatus(Long bannerId, String status)
    {
        if (!CodeValue.contains(BannerStatus.class, status))
        {
            throw new ServiceException("轮播图状态不合法");
        }
        Banner banner = requireBanner(bannerId);
        banner.setStatus(status);
        bannerMapper.updateById(banner);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void move(Long bannerId, BannerMoveDirection direction)
    {
        List<Banner> banners = bannerMapper.selectAllForUpdate();
        int currentIndex = indexOf(banners, bannerId);
        int targetIndex = direction == BannerMoveDirection.UP ? currentIndex - 1 : currentIndex + 1;
        if (targetIndex < 0 || targetIndex >= banners.size())
        {
            return;
        }
        Collections.swap(banners, currentIndex, targetIndex);
        normalizeSort(banners);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(Long bannerId)
    {
        List<Banner> banners = bannerMapper.selectAllForUpdate();
        removeFromList(banners, bannerId);
        if (bannerMapper.deleteById(bannerId) == 0)
        {
            throw new ServiceException("轮播图不存在");
        }
        normalizeSort(banners);
    }

    @Override
    public BannerImageResponse uploadImage(MultipartFile file)
    {
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("请选择要上传的轮播图片");
        }
        if (file.getSize() > MAX_IMAGE_SIZE)
        {
            throw new ServiceException("轮播图片不能超过2MB");
        }
        try
        {
            if (!isValidImage(file))
            {
                throw new ServiceException("上传文件不是有效图片");
            }
            String fileName = FileUploadUtils.upload(RuoYiConfig.getUploadPath(), file, ALLOWED_IMAGE_EXTENSIONS);
            return new BannerImageResponse(serverConfig.getUrl() + fileName, fileName,
                    FileUtils.getName(file.getOriginalFilename()));
        }
        catch (ServiceException exception)
        {
            throw exception;
        }
        catch (Exception exception)
        {
            throw new ServiceException(exception.getMessage());
        }
    }

    private boolean isValidImage(MultipartFile file) throws Exception
    {
        try (ImageInputStream input = ImageIO.createImageInputStream(file.getInputStream()))
        {
            if (input == null)
            {
                return false;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext())
            {
                return false;
            }
            ImageReader reader = readers.next();
            try
            {
                reader.setInput(input, true, true);
                String format = reader.getFormatName();
                if (!"jpg".equalsIgnoreCase(format) && !"jpeg".equalsIgnoreCase(format)
                        && !"png".equalsIgnoreCase(format))
                {
                    return false;
                }
                return reader.getWidth(0) > 0 && reader.getHeight(0) > 0;
            }
            finally
            {
                reader.dispose();
            }
        }
    }

    private void validateRequest(BannerSaveRequest request)
    {
        if (!CodeValue.contains(BannerLinkType.class, request.getLinkType()))
        {
            throw new ServiceException("轮播图跳转类型不合法");
        }
        if (!CodeValue.contains(BannerStatus.class, request.getStatus()))
        {
            throw new ServiceException("轮播图状态不合法");
        }
        if (!request.getStartTime().isBefore(request.getEndTime()))
        {
            throw new ServiceException("轮播图结束时间必须晚于开始时间");
        }
        request.setTitle(request.getTitle().trim());
        request.setSubtitle(normalizeNullable(request.getSubtitle()));
        request.setImageUrl(request.getImageUrl().trim());
        request.setLinkTarget(request.getLinkTarget().trim());
        validateLinkTarget(request.getLinkType(), request.getLinkTarget());
    }

    private void validateLinkTarget(String linkType, String linkTarget)
    {
        if (BannerLinkType.RECIPE.getValue().equals(linkType))
        {
            Long recipeId = parsePositiveId(linkTarget, "菜谱");
            Recipe recipe = recipeMapper.selectById(recipeId);
            if (recipe == null || !"0".equals(recipe.getDelFlag()))
            {
                throw new ServiceException("跳转菜谱不存在");
            }
            return;
        }
        if (BannerLinkType.CATEGORY.getValue().equals(linkType))
        {
            Long categoryId = parsePositiveId(linkTarget, "分类");
            if (categoryMapper.selectById(categoryId) == null)
            {
                throw new ServiceException("跳转分类不存在");
            }
            return;
        }
        if (BannerLinkType.URL.getValue().equals(linkType))
        {
            try
            {
                URI uri = URI.create(linkTarget);
                if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                        || uri.getHost() == null)
                {
                    throw new IllegalArgumentException();
                }
            }
            catch (IllegalArgumentException exception)
            {
                throw new ServiceException("外部链接必须为有效的HTTP或HTTPS地址");
            }
        }
    }

    private Long parsePositiveId(String value, String targetName)
    {
        try
        {
            long id = Long.parseLong(value);
            if (id <= 0)
            {
                throw new NumberFormatException();
            }
            return id;
        }
        catch (NumberFormatException exception)
        {
            throw new ServiceException(targetName + "跳转目标必须为有效数字ID");
        }
    }

    private void applyRequest(Banner banner, BannerSaveRequest request)
    {
        banner.setTitle(request.getTitle());
        banner.setSubtitle(request.getSubtitle());
        banner.setImageUrl(request.getImageUrl());
        banner.setLinkType(request.getLinkType());
        banner.setLinkTarget(request.getLinkTarget());
        banner.setStartTime(request.getStartTime());
        banner.setEndTime(request.getEndTime());
        banner.setSortNo(request.getSortNo());
        banner.setStatus(request.getStatus());
    }

    private Banner requireBanner(Long bannerId)
    {
        Banner banner = bannerMapper.selectById(bannerId);
        if (banner == null)
        {
            throw new ServiceException("轮播图不存在");
        }
        return banner;
    }

    private Banner removeFromList(List<Banner> banners, Long bannerId)
    {
        int index = indexOf(banners, bannerId);
        return banners.remove(index);
    }

    private int indexOf(List<Banner> banners, Long bannerId)
    {
        for (int i = 0; i < banners.size(); i++)
        {
            if (bannerId.equals(banners.get(i).getBannerId()))
            {
                return i;
            }
        }
        throw new ServiceException("轮播图不存在");
    }

    private void validatePosition(int position, int maximum)
    {
        if (position < 1 || position > maximum)
        {
            throw new ServiceException("排序位置必须在1到" + maximum + "之间");
        }
    }

    private void normalizeSort(List<Banner> banners)
    {
        for (int i = 0; i < banners.size(); i++)
        {
            Banner banner = banners.get(i);
            int sortNo = i + 1;
            if (!Integer.valueOf(sortNo).equals(banner.getSortNo()))
            {
                banner.setSortNo(sortNo);
                bannerMapper.updateSortNo(banner.getBannerId(), sortNo);
            }
        }
    }

    private String normalizeNullable(String value)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }
        return value.trim();
    }
}
