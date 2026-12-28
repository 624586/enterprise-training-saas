package com.saas.media.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.media.domain.po.Media;
import com.saas.media.domain.vo.MediaPlaybackVO;
import com.saas.media.domain.vo.MediaVO;
import com.saas.media.mapper.MediaMapper;
import com.saas.media.service.IMediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 媒体业务实现：上传到本地存储，数据库保存元数据与文件定位信息。
 * <p>安全约定：存储文件名由服务端 UUID 生成，原始文件名只用于展示；
 * 所有磁盘路径都必须落在上传根目录内，防止路径穿越。</p>
 */
@Service
@RequiredArgsConstructor
public class MediaServiceImpl extends ServiceImpl<MediaMapper, Media> implements IMediaService {

    /** 文件访问地址前缀，与网关前缀 /mds 及 MediaWebConfig 的静态映射保持一致 */
    private static final String FILE_URL_PREFIX = "/mds/files/";
    private static final String PLAYBACK_PATH_PREFIX = "/mds/media/";

    private final MediaTranscodeService transcodeService;
    private final MemberClient memberClient;

    @Override
    @Transactional
    public MediaVO upload(MultipartFile file, String type, Integer duration) {
        Long tenantId = requireTenant();
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }

        String originalName = file.getOriginalFilename();
        String storedName = generateStoredName(originalName);

        // 媒体类型优先使用调用方指定的值，否则使用上传文件自带的 Content-Type
        String mediaType = StringUtils.hasText(type) ? type : file.getContentType();
        boolean managedVideo = transcodeService.isEnabled()
                && transcodeService.isVideoFile(originalName, mediaType);
        Path savedFile = saveFile(file, storedName, managedVideo);
        Media media = new Media()
                .setTenantId(tenantId)
                .setName(StringUtils.hasText(originalName) ? originalName : storedName)
                .setUrl(FILE_URL_PREFIX + storedName)
                .setType(mediaType)
                .setSize(file.getSize())
                .setDuration(duration == null ? 0 : duration)
                .setCreateBy(UserContext.getUser());
        try {
            if (!save(media)) {
                throw new BizException("媒体信息保存失败");
            }
        } catch (RuntimeException e) {
            deleteQuietly(savedFile);
            throw e;
        }
        if (managedVideo) {
            startTranscode(media, savedFile);
        }
        return toVO(media);
    }

    /** 生成服务端存储文件名：UUID（去掉横线）加原文件扩展名。扩展名只取最后一个点之后的部分。 */
    private String generateStoredName(String originalName) {
        String suffix = "";
        if (StringUtils.hasText(originalName) && originalName.contains(".")) {
            String candidate = originalName.substring(originalName.lastIndexOf('.')).toLowerCase();
            if (candidate.matches("\\.[a-z0-9]{1,10}")) {
                suffix = candidate;
            }
        }
        return UUID.randomUUID().toString().replace("-", "") + suffix;
    }

    /**
     * 把上传文件写入上传目录，目标路径必须仍在上传目录内。
     * 读取上传流与写盘放在同一个 try 中，IO 异常统一转为业务异常。
     */
    private Path saveFile(MultipartFile file, String storedName, boolean privateSource) {
        Path directory = privateSource
                ? transcodeService.privateSourceDirectory()
                : uploadDirectory();
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(directory)) {
            throw new BizException("文件路径不合法");
        }
        try (InputStream input = file.getInputStream()) {
            Files.createDirectories(directory);
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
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
        if (transcodeService.isVideo(media)) {
            transcodeService.deleteAssets(media);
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
        if (storedName.isBlank() || storedName.contains("/") || storedName.contains("\\")) {
            return;
        }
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
        return transcodeService.uploadDirectory();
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
        if (transcodeService.isManagedVideo(media)) {
            String playbackUrl = transcodeService.playbackPath(media.getId());
            // 新上传的源视频保存在公开静态目录之外，前端应保存受控播放地址。
            vo.setUrl(playbackUrl);
            vo.setPlaybackUrl(playbackUrl);
            vo.setTranscodeStatus(transcodeService.status(media.getId()));
        }
        return vo;
    }

    @Override
    public MediaVO transcode(Long id) {
        if (!transcodeService.isEnabled()) {
            throw new BizException("视频转码未启用");
        }
        Media media = requireMedia(id);
        if (!transcodeService.isVideo(media)) {
            throw new BizException("该媒体文件不是受支持的视频格式");
        }
        String currentStatus = transcodeService.status(id);
        if (MediaTranscodeService.STATUS_READY.equals(currentStatus)
                || MediaTranscodeService.STATUS_PROCESSING.equals(currentStatus)) {
            return toVO(media);
        }
        Path source = transcodeService.moveSourceToPrivate(media);
        startTranscode(media, source);
        return toVO(media);
    }

    @Override
    public MediaPlaybackVO playback(Long id) {
        Long tenantId = requireTenant();
        requireCurrentMember(tenantId);
        Media media = requireMedia(id);
        if (!transcodeService.isManagedVideo(media)) {
            throw new BizException("该视频尚未启用加密播放");
        }

        MediaPlaybackVO vo = new MediaPlaybackVO();
        String status = transcodeService.status(id);
        vo.setStatus(status);
        if (!MediaTranscodeService.STATUS_READY.equals(status) || !transcodeService.isReady(id)) {
            return vo;
        }

        long expiresAt = Instant.now().getEpochSecond() + transcodeService.playbackUrlTtlSeconds();
        String signature = transcodeService.signPlayback(tenantId, id, expiresAt);
        vo.setUrl(PLAYBACK_PATH_PREFIX + id + "/playback/manifest?tenantId=" + tenantId
                + "&expiresAt=" + expiresAt + "&signature=" + signature);
        vo.setExpiresAt(expiresAt);
        return vo;
    }

    @Override
    public String playbackManifest(Long id, Long tenantId, Long expiresAt, String signature) {
        requireSignedMedia(id, tenantId, expiresAt, signature);
        return transcodeService.buildSignedManifest(id, tenantId, expiresAt, signature);
    }

    @Override
    public byte[] playbackKey(Long id, Long tenantId, Long expiresAt, String signature) {
        requireSignedMedia(id, tenantId, expiresAt, signature);
        return transcodeService.readKey(id);
    }

    private void requireSignedMedia(Long mediaId, Long tenantId, Long expiresAt, String signature) {
        if (!transcodeService.verifyPlaybackSignature(tenantId, mediaId, expiresAt, signature)) {
            throw new BizException("视频播放链接已过期或无效");
        }
        Long previousTenant = TenantContext.getTenant();
        try {
            TenantContext.setTenant(tenantId);
            Media media = getById(mediaId);
            if (media == null || !transcodeService.isManagedVideo(media)
                    || !transcodeService.isReady(mediaId)) {
                throw new BizException("视频播放资源不存在");
            }
        } finally {
            if (previousTenant == null) {
                TenantContext.removeTenant();
            } else {
                TenantContext.setTenant(previousTenant);
            }
        }
    }

    private void requireCurrentMember(Long tenantId) {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException("缺少登录用户信息");
        }
        try {
            R<MemberSimpleDTO> result = memberClient.getMember(tenantId, userId);
            if (result == null || result.getCode() != 200 || result.getData() == null) {
                throw new BizException("当前用户不属于该企业");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("验证企业成员身份失败");
        }
    }

    private void startTranscode(Media media, Path source) {
        transcodeService.markProcessing(media.getId());
        try {
            // 通过独立 Spring Bean 代理进入 @Async 方法，避免同类自调用导致同步转码。
            transcodeService.processAsync(media, source.toString());
        } catch (RuntimeException e) {
            transcodeService.markFailed(media.getId());
        }
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 遗留文件后续由运维清理。
        }
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }
}
