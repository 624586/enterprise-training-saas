package com.saas.media.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 媒体文件视图。
 */
@Data
@ApiModel("媒体文件")
public class MediaVO {
    private Long id;
    private String name;
    private String url;
    private String type;
    private Long size;
    private Integer duration;
    private String playbackUrl;
    private String transcodeStatus;
    private LocalDateTime createTime;
}
