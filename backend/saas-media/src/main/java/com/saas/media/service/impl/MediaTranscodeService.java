package com.saas.media.service.impl;

import com.saas.common.exception.BizException;
import com.saas.media.domain.po.Media;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.PostConstruct;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** FFmpeg HLS 转码、AES-128 加密及播放地址签名。 */
@Service
@Slf4j
public class MediaTranscodeService {

    public static final String STATUS_DISABLED = "DISABLED";
    public static final String STATUS_NOT_APPLICABLE = "NOT_APPLICABLE";
    public static final String STATUS_NOT_STARTED = "NOT_STARTED";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_DELETED = "DELETED";

    private static final String FILE_URL_PREFIX = "/mds/files/";
    private static final String PLAYBACK_URL_PREFIX = "/mds/media/";
    private static final String KEY_URI_PLACEHOLDER = "__SAAS_HLS_KEY__";
    private static final Pattern SAFE_SEGMENT_NAME = Pattern.compile("[A-Za-z0-9._-]{1,160}");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of(
            ".mp4", ".m4v", ".mov", ".mkv", ".avi", ".webm", ".mpeg", ".mpg", ".ts", ".3gp");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final java.util.concurrent.ConcurrentMap<Long, Object> mediaLocks = new java.util.concurrent.ConcurrentHashMap<>();

    @Value("${saas.media.upload-dir:./uploads/media}")
    private String uploadDir;

    @Value("${saas.media.private-dir:./uploads/media-private}")
    private String privateDir;

    @Value("${saas.media.transcode.enabled:false}")
    private boolean transcodeEnabled;

    @Value("${saas.media.transcode.ffmpeg:ffmpeg}")
    private String ffmpegBinary;

    @Value("${saas.media.transcode.playback-secret:}")
    private String playbackSecret;

    @Value("${saas.media.transcode.playback-url-ttl-seconds:300}")
    private int playbackUrlTtlSeconds;

    @PostConstruct
    public void validateConfiguration() {
        if (!transcodeEnabled) {
            return;
        }
        if (!StringUtils.hasText(playbackSecret) || playbackSecret.trim().length() < 32) {
            throw new IllegalStateException("启用视频转码时必须设置至少 32 个字符的 SAAS_MEDIA_PLAYBACK_SECRET");
        }
        if (playbackUrlTtlSeconds < 60 || playbackUrlTtlSeconds > 3600) {
            throw new IllegalStateException("视频播放链接有效期必须在 60 到 3600 秒之间");
        }
        Path uploadPath = uploadDirectory();
        Path privatePath = privateDirectory();
        if (privatePath.startsWith(uploadPath) || uploadPath.startsWith(privatePath)) {
            throw new IllegalStateException("媒体私有目录必须与公开上传目录分开，不能互相包含");
        }
        try {
            secureDirectory(privatePath);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建媒体私有目录", e);
        }
    }

    public boolean isEnabled() {
        return transcodeEnabled;
    }

    public Path uploadDirectory() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public Path privateDirectory() {
        return Paths.get(privateDir).toAbsolutePath().normalize();
    }

    public Path privateSourceDirectory() {
        return privateDirectory().resolve("source").normalize();
    }

    public boolean isVideo(Media media) {
        if (media == null) {
            return false;
        }
        return isVideoFile(media.getName(), media.getType()) || hasVideoExtension(media.getUrl());
    }

    public boolean isVideoFile(String filename, String type) {
        if (StringUtils.hasText(type)) {
            String normalizedType = type.trim().toLowerCase();
            if ("video".equals(normalizedType) || normalizedType.startsWith("video/")) {
                return true;
            }
        }
        return hasVideoExtension(filename);
    }

    public boolean isManagedVideo(Media media) {
        return transcodeEnabled && isVideo(media);
    }

    /** 依据数据库保存的服务端文件名定位原文件；优先取私有源文件，兼容旧公开文件。 */
    public Path resolveSourcePath(Media media) {
        String storedName = storedFileName(media == null ? null : media.getUrl());
        if (storedName == null) {
            throw new BizException("媒体源文件地址无效");
        }
        Path privateSource = privateSourceDirectory().resolve(storedName).normalize();
        if (privateSource.startsWith(privateSourceDirectory()) && Files.isRegularFile(privateSource)) {
            return privateSource;
        }
        Path publicSource = uploadDirectory().resolve(storedName).normalize();
        if (publicSource.startsWith(uploadDirectory()) && Files.isRegularFile(publicSource)) {
            return publicSource;
        }
        throw new BizException("原视频文件不存在，请重新上传");
    }

    /** 将尚在公开目录的历史视频移入私有源目录，再开始转码。 */
    public Path moveSourceToPrivate(Media media) {
        Path source = resolveSourcePath(media);
        if (source.startsWith(privateSourceDirectory())) {
            return source;
        }
        Path target = privateSourceDirectory().resolve(source.getFileName()).normalize();
        if (!target.startsWith(privateSourceDirectory())) {
            throw new BizException("媒体文件路径无效");
        }
        try {
            secureDirectory(privateSourceDirectory());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            secureFile(target);
            return target;
        } catch (IOException e) {
            throw new BizException("无法将视频源文件移入私有目录");
        }
    }

    public String playbackPath(Long mediaId) {
        return PLAYBACK_URL_PREFIX + mediaId + "/playback";
    }

    public int playbackUrlTtlSeconds() {
        return playbackUrlTtlSeconds;
    }

    public Path manifestPath(Long mediaId) {
        return uploadDirectory().resolve("hls").resolve(mediaId.toString()).resolve("index.m3u8").normalize();
    }

    public Path keyPath(Long mediaId) {
        return privateDirectory().resolve("keys").resolve(mediaId + ".key").normalize();
    }

    public boolean isReady(Long mediaId) {
        return Files.isRegularFile(manifestPath(mediaId)) && Files.isRegularFile(keyPath(mediaId));
    }

    public String status(Long mediaId) {
        if (!transcodeEnabled) {
            return STATUS_DISABLED;
        }
        if (mediaId == null) {
            return STATUS_NOT_APPLICABLE;
        }
        Path statusPath = statusPath(mediaId);
        try {
            if (Files.isRegularFile(statusPath)) {
                List<String> lines = Files.readAllLines(statusPath, StandardCharsets.UTF_8);
                if (!lines.isEmpty() && STATUS_DELETED.equals(lines.get(0).trim())) {
                    return STATUS_DELETED;
                }
            }
        } catch (IOException e) {
            return STATUS_FAILED;
        }
        if (isReady(mediaId)) {
            return STATUS_READY;
        }
        if (!Files.isRegularFile(statusPath)) {
            return STATUS_NOT_STARTED;
        }
        try {
            List<String> lines = Files.readAllLines(statusPath, StandardCharsets.UTF_8);
            return lines.isEmpty() ? STATUS_NOT_STARTED : lines.get(0).trim();
        } catch (IOException e) {
            return STATUS_FAILED;
        }
    }

    public void markProcessing(Long mediaId) {
        writeStatus(mediaId, STATUS_PROCESSING);
    }

    public void markFailed(Long mediaId) {
        writeStatus(mediaId, STATUS_FAILED);
    }

    /** 由 Spring 代理异步执行；每次只处理一个文件，避免挤占开发 VM 资源。 */
    @Async("mediaTranscodeExecutor")
    public void processAsync(Media media, String sourcePath) {
        if (media == null || media.getId() == null) {
            return;
        }
        Path staging = privateDirectory().resolve("staging")
                .resolve(media.getId() + "-" + System.nanoTime()).normalize();
        Path key = keyPath(media.getId());
        Process process = null;
        try {
            secureDirectory(staging);
            secureDirectory(key.getParent());
            secureDirectory(statusPath(media.getId()).getParent());
            writeEncryptionKey(key);
            Path keyInfo = staging.resolve("key-info.txt");
            Files.writeString(keyInfo,
                    KEY_URI_PLACEHOLDER + System.lineSeparator() + key.toAbsolutePath() + System.lineSeparator(),
                    StandardCharsets.UTF_8);
            secureFile(keyInfo);

            Path source = Paths.get(sourcePath).toAbsolutePath().normalize();
            if (!Files.isRegularFile(source)) {
                throw new IOException("源视频文件不存在");
            }

            Path playlist = staging.resolve("index.m3u8");
            Path segmentPattern = staging.resolve("segment_%05d.ts");
            List<String> command = new ArrayList<>();
            command.add(ffmpegBinary);
            command.addAll(List.of(
                    "-hide_banner", "-nostdin", "-y", "-i", source.toString(),
                    "-map", "0:v:0", "-map", "0:a:0?",
                    "-vf", "scale=w='min(1280,iw)':h='min(720,ih)':force_original_aspect_ratio=decrease:force_divisible_by=2",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "24", "-threads", "1",
                    "-c:a", "aac", "-b:a", "128k", "-ac", "2",
                    "-f", "hls", "-hls_time", "6", "-hls_playlist_type", "vod",
                    "-hls_flags", "independent_segments",
                    "-hls_key_info_file", keyInfo.toString(),
                    "-hls_segment_filename", segmentPattern.toString(),
                    playlist.toString()));

            Path processLog = staging.resolve("ffmpeg.log");
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(processLog.toFile())
                    .start();
            boolean finished = process.waitFor(6, TimeUnit.HOURS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("FFmpeg 转码超时");
            }
            int exitCode = process.exitValue();
            if (exitCode != 0 || !Files.isRegularFile(playlist)) {
                throw new IOException("FFmpeg 转码失败，退出码 " + exitCode);
            }
            String manifest = Files.readString(playlist, StandardCharsets.UTF_8);
            if (!manifest.contains("#EXTM3U") || !manifest.contains(KEY_URI_PLACEHOLDER)) {
                throw new IOException("FFmpeg 未生成有效的加密 HLS 播放列表");
            }

            Files.deleteIfExists(keyInfo);
            Files.deleteIfExists(processLog);
            synchronized (lockFor(media.getId())) {
                if (STATUS_DELETED.equals(status(media.getId()))) {
                    deleteTree(staging);
                    deleteQuietly(key);
                    return;
                }
                publishDirectory(staging, uploadDirectory().resolve("hls").resolve(media.getId().toString()));
                Files.deleteIfExists(source);
                writeStatus(media.getId(), STATUS_READY);
            }
            log.info("视频转码完成，mediaId={}", media.getId());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            destroy(process);
            deleteTree(staging);
            deleteTree(uploadDirectory().resolve("hls").resolve(media.getId().toString()));
            deleteQuietly(key);
            if (!STATUS_DELETED.equals(status(media.getId()))) {
                writeStatus(media.getId(), STATUS_FAILED);
            }
            log.warn("视频转码被中断，mediaId={}", media.getId());
        } catch (Exception e) {
            destroy(process);
            deleteTree(staging);
            deleteTree(uploadDirectory().resolve("hls").resolve(media.getId().toString()));
            deleteQuietly(key);
            if (!STATUS_DELETED.equals(status(media.getId()))) {
                writeStatus(media.getId(), STATUS_FAILED);
            }
            log.error("视频转码失败，mediaId={}，原因类型={}", media.getId(), e.getClass().getSimpleName());
        }
    }

    public void deleteAssets(Media media) {
        if (media == null || media.getId() == null) {
            return;
        }
        synchronized (lockFor(media.getId())) {
            writeStatus(media.getId(), STATUS_DELETED);
            String storedName = storedFileName(media.getUrl());
            if (storedName != null) {
                deleteQuietly(privateSourceDirectory().resolve(storedName).normalize());
            }
            deleteTree(uploadDirectory().resolve("hls").resolve(media.getId().toString()));
            deleteQuietly(keyPath(media.getId()));
        }
    }

    public String signPlayback(Long tenantId, Long mediaId, long expiresAt) {
        if (!transcodeEnabled || tenantId == null || mediaId == null || !StringUtils.hasText(playbackSecret)) {
            throw new BizException("视频加密播放未启用");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(playbackSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signature = mac.doFinal((tenantId + ":" + mediaId + ":" + expiresAt)
                    .getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        } catch (Exception e) {
            throw new BizException("生成播放授权失败");
        }
    }

    public boolean verifyPlaybackSignature(Long tenantId, Long mediaId, Long expiresAt, String signature) {
        if (tenantId == null || mediaId == null || expiresAt == null || !StringUtils.hasText(signature)) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (expiresAt <= now || expiresAt - now > playbackUrlTtlSeconds + 10L) {
            return false;
        }
        try {
            byte[] expected = Base64.getUrlDecoder().decode(signPlayback(tenantId, mediaId, expiresAt));
            byte[] actual = Base64.getUrlDecoder().decode(signature);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException | BizException e) {
            return false;
        }
    }

    /** 替换私有密钥 URI，并把分片路径改为网关可访问的相对地址。 */
    public String buildSignedManifest(Long mediaId, Long tenantId, Long expiresAt, String signature) {
        try {
            String manifest = Files.readString(manifestPath(mediaId), StandardCharsets.UTF_8);
            String keyUri = "key?tenantId=" + tenantId + "&expiresAt=" + expiresAt + "&signature=" + signature;
            String keyDirective = "URI=\"" + KEY_URI_PLACEHOLDER + "\"";
            if (!manifest.contains(keyDirective)) {
                throw new BizException("加密播放列表缺少密钥标记");
            }

            String[] lines = manifest.split("\\r?\\n", -1);
            StringBuilder output = new StringBuilder();
            for (String line : lines) {
                if (line.contains(keyDirective)) {
                    line = line.replace(keyDirective, "URI=\"" + keyUri + "\"");
                } else if (!line.isBlank() && !line.startsWith("#")) {
                    if (!SAFE_SEGMENT_NAME.matcher(line).matches()) {
                        throw new BizException("播放列表包含不安全的分片路径");
                    }
                    line = "../../../files/hls/" + mediaId + "/" + line;
                }
                output.append(line).append('\n');
            }
            return output.toString();
        } catch (IOException e) {
            throw new BizException("加密播放列表暂不可用");
        }
    }

    public byte[] readKey(Long mediaId) {
        try {
            byte[] key = Files.readAllBytes(keyPath(mediaId));
            if (key.length != 16) {
                throw new BizException("视频播放密钥无效");
            }
            return key;
        } catch (IOException e) {
            throw new BizException("视频播放密钥暂不可用");
        }
    }

    private boolean hasVideoExtension(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String candidate = value;
        int query = candidate.indexOf('?');
        if (query >= 0) {
            candidate = candidate.substring(0, query);
        }
        int fragment = candidate.indexOf('#');
        if (fragment >= 0) {
            candidate = candidate.substring(0, fragment);
        }
        int dot = candidate.lastIndexOf('.');
        return dot >= 0 && VIDEO_EXTENSIONS.contains(candidate.substring(dot).toLowerCase());
    }

    private String storedFileName(String url) {
        if (url == null || !url.startsWith(FILE_URL_PREFIX)) {
            return null;
        }
        String name = url.substring(FILE_URL_PREFIX.length());
        if (name.isBlank() || name.contains("/") || name.contains("\\") || name.equals(".") || name.equals("..")) {
            return null;
        }
        return name;
    }

    private void writeEncryptionKey(Path keyPath) throws IOException {
        byte[] key = new byte[16];
        SECURE_RANDOM.nextBytes(key);
        Files.write(keyPath, key);
        secureFile(keyPath);
    }

    private Path statusPath(Long mediaId) {
        return privateDirectory().resolve("status").resolve(mediaId + ".status").normalize();
    }

    private Object lockFor(Long mediaId) {
        return mediaLocks.computeIfAbsent(mediaId, ignored -> new Object());
    }

    private void writeStatus(Long mediaId, String status) {
        if (mediaId == null) {
            return;
        }
        Path target = statusPath(mediaId);
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            secureDirectory(target.getParent());
            Files.writeString(temp, status + System.lineSeparator() + System.currentTimeMillis(), StandardCharsets.UTF_8);
            secureFile(temp);
            moveReplace(temp, target);
            secureFile(target);
        } catch (IOException e) {
            log.error("无法写入视频处理状态，mediaId={}，状态={}", mediaId, status);
        }
    }

    private void publishDirectory(Path source, Path target) throws IOException {
        secureDirectory(target.getParent());
        deleteTree(target);
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException moveFailure) {
            try {
                copyDirectory(source, target);
                deleteTree(source);
            } catch (RuntimeException | IOException copyFailure) {
                copyFailure.addSuppressed(moveFailure);
                throw copyFailure;
            }
        }
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        try (var paths = Files.walk(source)) {
            paths.forEach(path -> {
                try {
                    Path relative = source.relativize(path);
                    Path destination = target.resolve(relative).normalize();
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(destination);
                    } else {
                        Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new CopyFailure(e);
                }
            });
        } catch (CopyFailure e) {
            throw (IOException) e.getCause();
        }
    }

    private void moveReplace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void secureDirectory(Path directory) throws IOException {
        Files.createDirectories(directory);
        try {
            Files.setPosixFilePermissions(directory, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE));
        } catch (UnsupportedOperationException ignored) {
            // Windows 文件系统没有 POSIX 权限位；目录仍位于应用私有存储根目录。
        }
    }

    private void secureFile(Path file) throws IOException {
        try {
            Files.setPosixFilePermissions(file, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE));
        } catch (UnsupportedOperationException ignored) {
            // Windows 文件系统没有 POSIX 权限位。
        }
    }

    private void destroy(Process process) {
        if (process != null && process.isAlive()) {
            process.destroyForcibly();
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 由运维清理任务处理遗留文件。
        }
    }

    private void deleteTree(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try {
            try (var paths = Files.walk(path)) {
                paths.sorted((left, right) -> right.getNameCount() - left.getNameCount())
                        .forEach(this::deleteQuietly);
            }
        } catch (IOException ignored) {
            // 由运维清理任务处理遗留文件。
        }
    }

    private static final class CopyFailure extends RuntimeException {
        private CopyFailure(IOException cause) {
            super(cause);
        }
    }
}
