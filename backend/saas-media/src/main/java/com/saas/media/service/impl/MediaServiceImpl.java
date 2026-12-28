package com.saas.media.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.media.domain.po.Media;
import com.saas.media.domain.vo.MediaVO;
import com.saas.media.mapper.MediaMapper;
import com.saas.media.service.IMediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 媒体业务实现：上传到本地目录，数据库只保存元数据与访问地址。
 * <p>安全约定：存储文件名由服务端 UUID 生成，原始文件名只用于展示；
 * 所有磁盘路径都必须落在上传根目录内，防止路径穿越。</p>
 */
@Service
@RequiredArgsConstructor
public class MediaServiceImpl extends ServiceImpl<MediaMapper, Media> implements IMediaService {

    /** 文件访问地址前缀，与网关前缀 /mds 及 MediaWebConfig 的静态映射保持一致 */
    private static final String FILE_URL_PREFIX = "/mds/files/";

    @Value("${saas.media.upload-dir:./uploads/media}")
    private String uploadDir;

    @Override
    @Transactional
    public MediaVO upload(MultipartFile file, String type, Integer duration) {
        Long tenantId = requireTenant();
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }

        String originalName = file.getOriginalFilename();
        String storedName = generateStoredName(originalName);
        saveFile(file, storedName);

        // 媒体类型优先使用调用方指定的值，否则使用上传文件自带的 Content-Type
        String mediaType = StringUtils.hasText(type) ? type : file.getContentType();
        Media media = new Media()
                .setTenantId(tenantId)
                .setName(StringUtils.hasText(originalName) ? originalName : storedName)
                .setUrl(FILE_URL_PREFIX + storedName)
                .setType(mediaType)
                .setSize(file.getSize())
                .setDuration(duration == null ? 0 : duration)
                .setCreateBy(UserContext.getUser());
        save(media);
        return toVO(media);
    }

    /** 生成服务端存储文件名：UUID（去掉横线）加原文件扩展名。扩展名只取最后一个点之后的部分。 */
    private String generateStoredName(String originalName) {
        String suffix = "";
        if (StringUtils.hasText(originalName) && originalName.contains(".")) {
            suffix = originalName.substring(originalName.lastIndexOf('.'));
        }
        return UUID.randomUUID().toString().replace("-", "") + suffix;
    }

    /**
     * 把上传文件写入上传目录，目标路径必须仍在上传目录内。
     * 读取上传流与写盘放在同一个 try 中，IO 异常统一转为业务异常。
     */
    private void saveFile(MultipartFile file, String storedName) {
        Path directory = uploadDirectory();
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(directory)) {
            throw new BizException("文件路径不合法");
        }
        try (InputStream input = file.getInputStream()) {
            Files.createDirectories(directory);
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }
    }

    @Override
    public PageDTO<MediaVO> pageMedia(PageQuery query, String type, String keyword) {
        PageQuery condition = query == null ? new PageQuery() : query;

        LambdaQueryWrapper<Media> wrapper = new LambdaQueryWrapper<Media>()
                .eq(StringUtils.hasText(type), Media::getType, type)
                .orderByDesc(Media::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Media::getName, keyword.trim());
        }

        Page<Media> page = page(new Page<>(condition.getPageNo(), condition.getPageSize()), wrapper);
        List<MediaVO> list = new ArrayList<>();
        for (Media media : page.getRecords()) {
            list.add(toVO(media));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public MediaVO detail(Long id) {
        return toVO(requireMedia(id));
    }

    /**
     * 删除媒体：先删数据库记录，再尝试删除磁盘文件。
     * 磁盘文件删除失败不影响接口结果，遗留文件由运维任务清理。
     */
    @Override
    @Transactional
    public boolean deleteMedia(Long id) {
        Media media = requireMedia(id);
        if (!removeById(id)) {
            return true;
        }
        deleteStoredFile(media.getUrl());
        return true;
    }

    /** 只删除由本服务生成的文件（地址以 /mds/files/ 开头），且路径仍需在上传目录内。 */
    private void deleteStoredFile(String url) {
        if (url == null || !url.startsWith(FILE_URL_PREFIX)) {
            return;
        }
        String storedName = url.substring(FILE_URL_PREFIX.length());
        Path directory = uploadDirectory();
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(directory)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // 数据库记录已删除，文件清理失败不影响接口，由后续运维任务清理
        }
    }

    private Path uploadDirectory() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private Media requireMedia(Long id) {
        Media media = getById(id);
        if (media == null) {
            throw new BizException("媒体文件不存在");
        }
        return media;
    }

    private MediaVO toVO(Media media) {
        MediaVO vo = new MediaVO();
        BeanUtils.copyProperties(media, vo);
        return vo;
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }
}
