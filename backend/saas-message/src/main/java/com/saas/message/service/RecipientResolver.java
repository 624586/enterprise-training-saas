package com.saas.message.service;

import com.saas.api.client.MemberClient;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 消息接收人解析器：把“全员 / 部门 / 名单”等推送范围解析为具体员工 ID 列表。
 * <p>目标类型：1全员、2部门、3名单。</p>
 */
@Component
@RequiredArgsConstructor
public class RecipientResolver {

    /** 目标类型 */
    private static final int TARGET_ALL = 1;
    private static final int TARGET_DEPARTMENT = 2;
    private static final int TARGET_LIST = 3;

    private final MemberClient memberClient;

    /**
     * 解析接收人，返回去重后的员工 ID 列表（保持首次出现的顺序）。
     * 目标类型为空时视为全员。
     */
    public List<Long> resolve(Long tenantId, Integer targetType, Long departmentId, List<Long> employeeIds) {
        int type = targetType == null ? TARGET_ALL : targetType;
        if (type < TARGET_ALL || type > TARGET_LIST) {
            throw new BizException("消息目标类型仅支持 1全员、2部门、3名单");
        }
        if (type == TARGET_LIST) {
            return distinctNonNull(employeeIds);
        }
        if (type == TARGET_DEPARTMENT && departmentId == null) {
            throw new BizException("请选择接收部门");
        }

        Long filterDepartmentId = type == TARGET_DEPARTMENT ? departmentId : null;
        R<List<Long>> result = memberClient.employeeIds(tenantId, filterDepartmentId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException("获取企业成员失败");
        }
        return distinctNonNull(result.getData());
    }

    /** 名单或远程结果去掉空值与重复项，保持顺序。 */
    private List<Long> distinctNonNull(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Collections.emptyList();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    /** 校验接收员工属于指定企业，否则抛出业务异常。 */
    public void ensureEmployee(Long tenantId, Long userId) {
        R<List<Long>> result = memberClient.employeeIds(tenantId, null);
        boolean isEmployee = result != null && result.getCode() == 200
                && result.getData() != null && result.getData().contains(userId);
        if (!isEmployee) {
            throw new BizException("接收员工不属于当前企业");
        }
    }
}
