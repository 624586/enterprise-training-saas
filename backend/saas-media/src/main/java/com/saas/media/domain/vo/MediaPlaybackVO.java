package com.saas.media.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

/** 短时有效的 HLS 播放地址。 */
@Data
@ApiModel("媒体播放信息")
public class MediaPlaybackVO {
    private String status;
    private String url;
    private Long expiresAt;
}
