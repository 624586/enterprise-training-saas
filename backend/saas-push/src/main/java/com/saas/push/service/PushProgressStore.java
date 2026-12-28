package com.saas.push.service;

import com.saas.push.domain.po.PushTask;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

/**
 * 推送进度 Redis 快照。
 * <p>用于前端实时展示进度，减少对数据库的聚合查询。数据库中的明细状态仍是最终事实源，
 * Redis 数据丢失或不一致时，以数据库统计结果为准重新同步。</p>
 * <p>存储结构：Hash，key 为 push:progress:{tenantId}:{taskId}，字段包括 total、success、fail、pending、withdrawn。</p>
 */
@Component
@RequiredArgsConstructor
public class PushProgressStore {

    /** 进度快照保留 7 天，任务结束后自动过期 */
    private static final Duration TTL = Duration.ofDays(7);

    private static final String FIELD_TOTAL = "total";
    private static final String FIELD_SUCCESS = "success";
    private static final String FIELD_FAIL = "fail";
    private static final String FIELD_PENDING = "pending";
    private static final String FIELD_WITHDRAWN = "withdrawn";

    private final StringRedisTemplate redisTemplate;

    /** 任务创建时初始化快照：刚创建时所有明细都处于待处理状态。 */
    public void init(PushTask task) {
        String key = key(task.getTenantId(), task.getId());
        writeField(key, FIELD_TOTAL, task.getTotal());
        writeField(key, FIELD_SUCCESS, task.getSuccess());
        writeField(key, FIELD_FAIL, task.getFail());
        writeField(key, FIELD_PENDING, task.getTotal());
        redisTemplate.expire(key, TTL);
    }

    /** 用数据库统计的最新计数覆盖快照。 */
    public void sync(Long tenantId, Long taskId, long total, long success, long fail, long pending, long withdrawn) {
        String key = key(tenantId, taskId);
        writeField(key, FIELD_TOTAL, total);
        writeField(key, FIELD_SUCCESS, success);
        writeField(key, FIELD_FAIL, fail);
        writeField(key, FIELD_PENDING, pending);
        writeField(key, FIELD_WITHDRAWN, withdrawn);
        redisTemplate.expire(key, TTL);
    }

    /** 一条明细投递成功：成功数 +1，待处理数 -1。 */
    public void incrementSuccess(Long tenantId, Long taskId) {
        moveOnePending(tenantId, taskId, FIELD_SUCCESS);
    }

    /** 一条明细投递失败：失败数 +1，待处理数 -1。 */
    public void incrementFail(Long tenantId, Long taskId) {
        moveOnePending(tenantId, taskId, FIELD_FAIL);
    }

    /** 读取快照全部字段，供进度接口使用。 */
    public Map<Object, Object> read(Long tenantId, Long taskId) {
        return redisTemplate.opsForHash().entries(key(tenantId, taskId));
    }

    /** 把一条待处理明细转为指定结果（成功或失败）。 */
    private void moveOnePending(Long tenantId, Long taskId, String resultField) {
        String key = key(tenantId, taskId);
        redisTemplate.opsForHash().increment(key, resultField, 1);
        redisTemplate.opsForHash().increment(key, FIELD_PENDING, -1);
        redisTemplate.expire(key, TTL);
    }

    private void writeField(String key, String field, Object value) {
        redisTemplate.opsForHash().put(key, field, String.valueOf(value));
    }

    private String key(Long tenantId, Long taskId) {
        return "push:progress:" + tenantId + ":" + taskId;
    }
}
