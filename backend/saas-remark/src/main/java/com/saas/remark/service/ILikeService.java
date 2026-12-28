package com.saas.remark.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.remark.domain.dto.LikeFormDTO;
import com.saas.remark.domain.po.LikedRecord;

/**
 * 点赞业务接口。
 */
public interface ILikeService extends IService<LikedRecord> {

    boolean toggle(LikeFormDTO dto);

    Long count(String bizType, Long bizId);

    boolean liked(String bizType, Long bizId);
}