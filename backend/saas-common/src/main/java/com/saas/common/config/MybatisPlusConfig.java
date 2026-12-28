package com.saas.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.saas.common.utils.TenantContext;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * MyBatis-Plus 配置：多租户隔离、分页、字段自动填充。
 * <p>多租户：所有业务表自动追加 tenant_id 条件。下面的忽略表是全局或跨企业的数据，不做租户隔离。
 * 忽略表以外的表若缺少 tenant_id 字段，会导致 SQL 报错，新增表时需要同步检查。</p>
 */
@Configuration
@ConditionalOnClass(MybatisPlusInterceptor.class)
public class MybatisPlusConfig {

    /** 不做租户隔离的表（小写表名）。 */
    private static final Set<String> IGNORE_TABLES = new HashSet<>(Arrays.asList(
            "tenant",
            "user",
            "plan",
            "permission",
            "question_detail",
            "undo_log",
            "enterprise_application"
    ));

    private static final String TENANT_COLUMN = "tenant_id";

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new SaasTenantLineHandler()));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    /** 插入与更新时自动填充 createTime、updateTime。 */
    @Bean
    public MetaObjectHandler auditMetaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                LocalDateTime now = LocalDateTime.now();
                this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
                this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
            }
        };
    }

    /**
     * 租户处理规则。
     * 没有租户上下文时使用 0 作为租户值，查询结果为空，避免误读其他企业的数据。
     */
    private static class SaasTenantLineHandler implements TenantLineHandler {

        @Override
        public Expression getTenantId() {
            Long tenantId = TenantContext.getTenant();
            return new LongValue(tenantId == null ? 0L : tenantId);
        }

        @Override
        public String getTenantIdColumn() {
            return TENANT_COLUMN;
        }

        @Override
        public boolean ignoreTable(String tableName) {
            return tableName == null || IGNORE_TABLES.contains(tableName.toLowerCase());
        }
    }
}
