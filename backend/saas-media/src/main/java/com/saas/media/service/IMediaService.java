package com.saas.media.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.media.domain.po.Media;
import com.saas.media.domain.vo.MediaPlaybackVO;
import com.saas.media.domain.vo.MediaVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 媒体业务接口。
 */
public interface IMediaService extends IService<Media> {

    MediaVO upload(MultipartFile file, String type, Integer duration);

    PageDTO<MediaVO> pageMedia(PageQuery query, String type, String keyword);

    MediaVO detail(Long id);

    boolean deleteMedia(Long id);

    MediaVO transcode(Long id);

    MediaPlaybackVO playback(Long id);

    String playbackManifest(Long id, Long tenantId, Long expiresAt, String signature);

    byte[] playbackKey(Long id, Long tenantId, Long expiresAt, String signature);
}
