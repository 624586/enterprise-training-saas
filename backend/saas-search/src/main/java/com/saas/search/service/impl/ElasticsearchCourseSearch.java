package com.saas.search.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.api.dto.search.CourseSearchDocDTO;
import com.saas.api.dto.search.SectionSearchDTO;
import com.saas.search.domain.vo.SearchResultVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Elasticsearch 7.x 课程索引。每次搜索先校验该企业的课程快照，再执行全文检索。 */
@Component
@ConditionalOnProperty(name = "saas.search.elasticsearch.enabled", havingValue = "true")
public class ElasticsearchCourseSearch {

    private static final String INDEX_NAME = "saas-course-v1";

    @Value("${saas.search.elasticsearch.uri:http://localhost:9200}")
    private String elasticsearchUri;

    @Value("${saas.search.elasticsearch.username:}")
    private String username;

    @Value("${saas.search.elasticsearch.password:}")
    private String password;

    @Value("${saas.search.elasticsearch.connect-timeout-ms:2000}")
    private int connectTimeoutMs;

    @Value("${saas.search.elasticsearch.read-timeout-ms:5000}")
    private int readTimeoutMs;

    private final ObjectMapper objectMapper;
    private final ConcurrentMap<Long, String> indexedFingerprints = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Object> tenantLocks = new ConcurrentHashMap<>();

    private RestTemplate restTemplate;
    private volatile boolean indexReady;

    public ElasticsearchCourseSearch(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void initializeClient() {
        if ((username == null || username.isBlank()) != (password == null || password.isBlank())) {
            throw new IllegalStateException("Elasticsearch 用户名和密码必须同时配置");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        restTemplate = new RestTemplate(factory);
        restTemplate.getMessageConverters().forEach(converter -> {
            if (converter instanceof org.springframework.http.converter.StringHttpMessageConverter) {
                ((org.springframework.http.converter.StringHttpMessageConverter) converter)
                        .setDefaultCharset(StandardCharsets.UTF_8);
            }
        });
        if (username != null && !username.isBlank()) {
            restTemplate.getInterceptors().add(new BasicAuthenticationInterceptor(username, password));
        }
        elasticsearchUri = stripTrailingSlash(elasticsearchUri);
    }

    /** 按租户覆盖索引快照，再从 Elasticsearch 返回相关课程和小节。 */
    public List<SearchResultVO> search(Long tenantId,
                                       List<CourseSearchDocDTO> courses,
                                       String keyword,
                                       int limit) {
        if (tenantId == null || tenantId == 0) {
            return Collections.emptyList();
        }
        ensureIndex();
        synchronizeTenant(tenantId, courses == null ? Collections.emptyList() : courses);
        return query(tenantId, keyword, limit);
    }

    private void synchronizeTenant(Long tenantId, List<CourseSearchDocDTO> courses) {
        String fingerprint = fingerprint(courses);
        Object lock = tenantLocks.computeIfAbsent(tenantId, ignored -> new Object());
        synchronized (lock) {
            if (fingerprint.equals(indexedFingerprints.get(tenantId))) {
                return;
            }

            Map<String, Object> deleteQuery = Map.of(
                    "query", Map.of("term", Map.of("tenantId", tenantId.toString())));
            JsonNode deleted = exchangeJson(HttpMethod.POST,
                    "/" + INDEX_NAME + "/_delete_by_query?refresh=true&conflicts=proceed",
                    toJson(deleteQuery), MediaType.APPLICATION_JSON);
            if (deleted.path("failures").isArray() && !deleted.path("failures").isEmpty()) {
                throw new IllegalStateException("Elasticsearch 删除旧租户索引失败");
            }

            StringBuilder bulk = new StringBuilder();
            for (CourseSearchDocDTO course : courses) {
                if (course == null || course.getCourseId() == null) {
                    continue;
                }
                appendBulkDocument(bulk, tenantId, course, null);
                if (course.getSections() == null) {
                    continue;
                }
                for (SectionSearchDTO section : course.getSections()) {
                    if (section != null && section.getSectionId() != null) {
                        appendBulkDocument(bulk, tenantId, course, section);
                    }
                }
            }

            if (!bulk.isEmpty()) {
                JsonNode indexed = exchangeJson(HttpMethod.POST,
                        "/_bulk?refresh=wait_for", bulk.toString(), MediaType.parseMediaType("application/x-ndjson"));
                if (indexed.path("errors").asBoolean(false)) {
                    throw new IllegalStateException("Elasticsearch 写入课程索引失败");
                }
            }
            indexedFingerprints.put(tenantId, fingerprint);
        }
    }

    private void appendBulkDocument(StringBuilder bulk,
                                    Long tenantId,
                                    CourseSearchDocDTO course,
                                    SectionSearchDTO section) {
        String type = section == null ? "course" : "section";
        String itemId = section == null ? course.getCourseId().toString() : section.getSectionId().toString();
        Map<String, Object> action = Map.of("index", Map.of(
                "_index", INDEX_NAME,
                "_id", tenantId + ":" + type + ":" + itemId));
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("tenantId", tenantId.toString());
        document.put("type", type);
        document.put("courseId", course.getCourseId());
        document.put("sectionId", section == null ? null : section.getSectionId());
        document.put("title", section == null ? course.getCourseName() : section.getName());
        document.put("courseName", course.getCourseName());
        document.put("intro", section == null ? course.getIntro() : null);
        document.put("highlight", section == null ? course.getIntro() : course.getCourseName());
        document.put("coverUrl", course.getCoverUrl());
        bulk.append(toJson(action)).append('\n').append(toJson(document)).append('\n');
    }

    private List<SearchResultVO> query(Long tenantId, String keyword, int limit) {
        Map<String, Object> multiMatch = new LinkedHashMap<>();
        multiMatch.put("query", keyword);
        multiMatch.put("fields", List.of("title^3", "courseName^2", "intro"));
        multiMatch.put("operator", "or");

        Map<String, Object> bool = new LinkedHashMap<>();
        bool.put("filter", List.of(Map.of("term", Map.of("tenantId", tenantId.toString()))));
        bool.put("must", List.of(Map.of("multi_match", multiMatch)));

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("size", limit);
        request.put("query", Map.of("bool", bool));
        request.put("sort", List.of(Map.of("_score", Map.of("order", "desc"))));

        JsonNode response = exchangeJson(HttpMethod.POST,
                "/" + INDEX_NAME + "/_search", toJson(request), MediaType.APPLICATION_JSON);
        JsonNode hits = response.path("hits").path("hits");
        List<SearchResultVO> results = new ArrayList<>();
        if (!hits.isArray()) {
            return results;
        }
        for (JsonNode hit : hits) {
            JsonNode source = hit.path("_source");
            SearchResultVO result = new SearchResultVO();
            result.setType(source.path("type").asText());
            result.setCourseId(readLong(source.path("courseId")));
            result.setSectionId(readLong(source.path("sectionId")));
            result.setTitle(source.path("title").asText(null));
            result.setHighlight(source.path("highlight").asText(null));
            result.setCoverUrl(source.path("coverUrl").asText(null));
            result.setScore(Math.max(1, Math.round(hit.path("_score").floatValue() * 100)));
            results.add(result);
        }
        return results;
    }

    private Long readLong(JsonNode node) {
        return node == null || node.isMissingNode() || node.isNull() ? null : node.asLong();
    }

    private void ensureIndex() {
        if (indexReady) {
            return;
        }
        synchronized (this) {
            if (indexReady) {
                return;
            }
            try {
                restTemplate.getForEntity(elasticsearchUri + "/" + INDEX_NAME, String.class);
                indexReady = true;
                return;
            } catch (HttpClientErrorException.NotFound ignored) {
                // 首次使用时创建索引及字段类型。
            }

            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("tenantId", Map.of("type", "keyword"));
            properties.put("courseId", Map.of("type", "long"));
            properties.put("sectionId", Map.of("type", "long"));
            properties.put("type", Map.of("type", "keyword"));
            properties.put("title", Map.of("type", "text", "analyzer", "standard"));
            properties.put("courseName", Map.of("type", "text", "analyzer", "standard"));
            properties.put("intro", Map.of("type", "text", "analyzer", "standard"));
            properties.put("highlight", Map.of("type", "text", "index", false));
            properties.put("coverUrl", Map.of("type", "keyword", "index", false));
            Map<String, Object> definition = Map.of("mappings", Map.of("properties", properties));
            try {
                exchangeJson(HttpMethod.PUT, "/" + INDEX_NAME, toJson(definition), MediaType.APPLICATION_JSON);
            } catch (HttpClientErrorException e) {
                // 并发实例可能同时创建索引；只忽略 Elasticsearch 的资源已存在响应。
                if (e.getStatusCode().value() != 400
                        || !e.getResponseBodyAsString().contains("resource_already_exists_exception")) {
                    throw e;
                }
            }
            indexReady = true;
        }
    }

    private JsonNode exchangeJson(HttpMethod method, String path, String body, MediaType contentType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        ResponseEntity<String> response = restTemplate.exchange(
                elasticsearchUri + path, method, entity, String.class);
        try {
            String responseBody = response.getBody();
            return responseBody == null || responseBody.isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(responseBody);
        } catch (Exception e) {
            throw new IllegalStateException("Elasticsearch 返回了无效 JSON", e);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("生成 Elasticsearch 请求失败", e);
        }
    }

    private String fingerprint(List<CourseSearchDocDTO> courses) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(objectMapper.writeValueAsBytes(courses));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        } catch (Exception e) {
            throw new IllegalStateException("生成课程索引指纹失败", e);
        }
    }

    private String stripTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Elasticsearch 地址不能为空");
        }
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
