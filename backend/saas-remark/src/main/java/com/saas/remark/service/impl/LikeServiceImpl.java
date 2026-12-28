package com.saas.remark.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.remark.domain.dto.LikeFormDTO;
import com.saas.remark.domain.po.LikedRecord;
import com.saas.remark.mapper.LikedRecordMapper;
import com.saas.remark.service.ILikeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 点赞业务实现。
 * <p>点赞是切换操作：未点赞则新增记录，已点赞则删除记录。同一用户对同一内容只保留一条记录。</p>
 */
@Service
@RequiredArgsConstructor
public class LikeServiceImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikeService {

    /**
     * 切换点赞状态。
     *
     * @return true 表示切换后为已点赞，false 表示已取消点赞
     */
    @Override
    @Transactional
    public boolean toggle(LikeFormDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        LikedRecord liked = findLike(tenantId, userId, dto.getBizType(), dto.getBizId());
        if (liked != null) {
            removeById(liked.getId());
            return false;
        }
        save(new LikedRecord()
                .setTenantId(tenantId)
                .setBizType(dto.getBizType().trim())
                .setBizId(dto.getBizId())
                .setUserId(userId));
        return true;
    }

    private LikedRecord findLike(Long tenantId, Long userId, String bizType, Long bizId) {
        return lambdaQuery()
                .eq(LikedRecord::getTenantId, tenantId)
                .eq(LikedRecord::getBizType, bizType)
                .eq(LikedRecord::getBizId, bizId)
                .eq(LikedRecord::getUserId, userId)
                .last("limit 1")
                .one();
    }

    /** 某业务对象的点赞总数（所有用户）。 */
    @Override
    public Long count(String bizType, Long bizId) {
        return lambdaQuery()
                .eq(LikedRecord::getBizType, bizType)
                .eq(LikedRecord::getBizId, bizId)
                .count();
    }

    /** 当前用户是否已点赞某业务对象。 */
    @Override
    public boolean liked(String bizType, Long bizId) {
        Long userId = requireUser();
        long count = lambdaQuery()
                .eq(LikedRecord::getBizType, bizType)
                .eq(LikedRecord::getBizId, bizId)
                .eq(LikedRecord::getUserId, userId)
                .count();
        return count > 0;
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    private Long requireUser() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return userId;
    }
}
