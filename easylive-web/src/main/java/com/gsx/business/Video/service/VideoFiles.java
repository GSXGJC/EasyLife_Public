package com.gsx.business.Video.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 上传和消费共用的路径约定。pending 和 work 都不映射为静态资源。 */
@Component
public class VideoFiles {
    public static final String VIDEO_URL = "/api/storage/videos/";
    public static final String COVER_URL = "/api/storage/covers/";

    private final Path pending;
    private final Path storage;

    public VideoFiles(@Value("${easylife.upload-path:./upload}") String upload,
                      @Value("${easylife.storage-path:./storage}") String storage) {
        this.pending = Path.of(upload).toAbsolutePath().resolve("pending");
        this.storage = Path.of(storage).toAbsolutePath();
    }

    public Path source(String filename) {
        // 消息中只允许 UUID + 后缀，不能通过消息指定任意磁盘路径。
        if (filename == null || !filename.matches("[a-f0-9-]{36}\\.[a-z0-9]{1,10}")) {
            throw new IllegalArgumentException("无效的原视频文件名");
        }
        return pending.resolve(filename);
    }

    public Path video(String filename) {
        return storage.resolve("videos").resolve(filename);
    }

    public Path cover(String filename) {
        return storage.resolve("covers").resolve(filename);
    }

    public Path workFile(String filename) throws IOException {
        return Files.createDirectories(storage.resolve("work")).resolve(filename);
    }
}
