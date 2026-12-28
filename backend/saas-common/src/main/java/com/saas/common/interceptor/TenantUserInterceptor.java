package com.saas.common.interceptor;

import com.saas.common.constants.Constant;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 用户与企业上下文拦截器。
 * <p>从请求头解析 user-info、tenant-id 写入线程本地变量；请求结束后无论成功失败都会清理，防止线程复用时串号。</p>
 * <p>请求头缺失或格式错误时不报错，相应上下文保持为空，由业务层决定是否拒绝请求。</p>
 */
public class TenantUserInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long userId = parseLongHeader(request, Constant.USER_HEADER);
        if (userId != null) {
            UserContext.setUser(userId);
        }
        Long tenantId = parseLongHeader(request, Constant.TENANT_HEADER);
        if (tenantId != null) {
            TenantContext.setTenant(tenantId);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.removeUser();
        TenantContext.removeTenant();
    }

    /** 读取数字类型的请求头；为空或不是合法数字时返回 null。 */
    private Long parseLongHeader(HttpServletRequest request, String headerName) {
        String value = request.getHeader(headerName);
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
