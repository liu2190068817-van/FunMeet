package com.example.activityplatform.common.utils;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.credentials.EnvironmentVariableCredentialsProvider;
import com.aliyun.sdk.service.oss2.models.PutObjectRequest;
import com.aliyun.sdk.service.oss2.transport.BinaryData;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 阿里云 OSS 文件上传工具（Java SDK V2）。
 * <p>
 * AccessKey 从 OSS_ACCESS_KEY_ID 和 OSS_ACCESS_KEY_SECRET 环境变量读取；
 * publicBaseUrl 应配置为对象可访问的公开域名或 CDN 域名，不应包含对象 key。
 */
public final class AliOssUtil {

    private final String region;
    private final String bucketName;
    private final String publicBaseUrl;

    public AliOssUtil(String region, String bucketName, String publicBaseUrl) {
        this.region = requireText(region, "OSS region 不能为空");
        this.bucketName = requireText(bucketName, "OSS bucketName 不能为空");
        String baseUrl = requireText(publicBaseUrl, "OSS publicBaseUrl 不能为空");
        URI uri = URI.create(baseUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("OSS publicBaseUrl 必须是无查询参数和片段的 HTTPS 域名");
        }
        this.publicBaseUrl = baseUrl.replaceAll("/+$", "");
    }

    /**
     * 上传对象并返回其公开访问 URL。
     * <p>
     * 该 URL 可访问的前提是 Bucket/CDN 已按预期配置读取权限；本方法不会将 Bucket 设置为公开。
     *
     * @param bytes     文件内容
     * @param objectKey OSS 对象键（对象路径）
     * @return 对象公开访问 URL
     */
    public String upload(byte[] bytes, String objectKey) {
        Objects.requireNonNull(bytes, "上传内容不能为空");
        String key = requireText(objectKey, "OSS objectKey 不能为空");
        if (bytes.length == 0) {
            throw new IllegalArgumentException("上传内容不能为空");
        }

        try (OSSClient client = OSSClient.newBuilder()
                .credentialsProvider(new EnvironmentVariableCredentialsProvider())
                .region(region)
                .build()) {
            client.putObject(PutObjectRequest.newBuilder()
                    .bucket(bucketName)
                    .key(key)
                    .body(BinaryData.fromBytes(bytes))
                    .build());
        } catch (Exception exception) {
            throw new IllegalStateException("上传文件到 OSS 失败", exception);
        }
        return publicBaseUrl + "/" + encodeObjectKey(key);
    }

    private static String encodeObjectKey(String objectKey) {
        return Arrays.stream(objectKey.split("/", -1))
                .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(Collectors.joining("/"));
    }

    private static String requireText(String value, String message) {
        Objects.requireNonNull(value, message);
        if (value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}


