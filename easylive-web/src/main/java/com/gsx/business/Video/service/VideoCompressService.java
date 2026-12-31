package com.gsx.business.Video.service;

import com.gsx.Utils.VideoUtil.VideoCompressConfig;
import com.gsx.Utils.VideoUtil.VideoUtil;
import com.gsx.Utils.VideoUtil.VideoUtil.VideoInfo;
import com.gsx.business.Video.entity.Video;
import com.gsx.business.Video.message.VideoCompressMessage;
import com.gsx.mapper.VideoMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

@Service
public class VideoCompressService {
    private static final Logger log = LoggerFactory.getLogger(VideoCompressService.class);
    private final VideoMapper mapper;
    private final VideoFiles files;

    public VideoCompressService(VideoMapper mapper, VideoFiles files) {
        this.mapper = mapper;
        this.files = files;
    }

    /** 压制可能持续几分钟，只在开始和结束时访问数据库，不持有长事务。 */
    public void compress(VideoCompressMessage message) {
        Video video = mapper.selectCompressing(message.videoId());
        if (video == null) {
            return; // 已完成、已隐藏或消息重复投递
        }

        Path source = files.source(message.sourceFileName());
        String key = message.sourceFileName().split("\\.", 2)[0];
        if (!(VideoFiles.VIDEO_URL + key + ".mp4").equals(video.getVideoUrl())) {
            throw new IllegalArgumentException("压制任务与投稿不匹配");
        }

        try {
            Path result = prepareVideo(source, key);
            double duration = VideoUtil.getDuration(result);
            if (video.getCover() == null || video.getCover().isBlank()) {
                video.setCover(createCover(result, key, duration));
            }
            video.setVideoUrl(VideoFiles.VIDEO_URL + result.getFileName());
            video.setDuration(Math.max(1, (int) Math.round(duration)));
        } catch (IOException | RuntimeException e) {
            // 所有方式都失败且原片无法直接播放时隐藏投稿，保留原片供排查。
            log.error("视频处理失败，保留原片 videoId={}, file={}", video.getVideoId(), source, e);
            mapper.hideUnplayable(video.getVideoId());
            return;
        }

        // 只有成品就绪且数据库成功从 1 改为 0，才允许删除临时原片。
        if (mapper.finishCompression(video) == 1) {
            try {
                Files.deleteIfExists(source);
            } catch (IOException e) {
                log.warn("视频已经发布，清理原片失败 {}", source, e);
            }
        }
    }

    private Path prepareVideo(Path source, String key) throws IOException {
        VideoInfo original = VideoUtil.inspect(source);
        Path output = files.video(key + ".mp4");
        Files.createDirectories(output.getParent());
        // 进程可能在文件已生成、数据库尚未更新时退出。再次消费时复用已校验的成品。
        if (Files.isRegularFile(output) && validMp4(output, original)) {
            return output;
        }

        // 先在私有 work 目录处理，校验通过再移入公开目录。
        Path candidate = files.workFile(key + ".mp4");
        try {
            Files.deleteIfExists(candidate);
            for (VideoCompressConfig config : attempts()) {
                try {
                    if (compressOnce(source, candidate, original, config)) {
                        return Files.move(candidate, output, StandardCopyOption.REPLACE_EXISTING);
                    }
                    log.warn("输出格式或时长异常，重试 {} {}", key, config.getPreset());
                } catch (FileSystemException e) {
                    throw e; // 文件权限等问题无法靠换编码参数解决
                } catch (IOException e) {
                    log.warn("压制失败 {} {}: {}", key, config.getPreset(), e.getMessage());
                }
                Files.deleteIfExists(candidate);
            }
            log.warn("三次压制均失败，检查原片是否可用 {}", source);
            return useOriginal(source, candidate, original);
        } finally {
            Files.deleteIfExists(candidate);
        }
    }

    /** 一次尝试包括编码和结果校验。能生成文件并不代表成品的时长和音轨都正常。 */
    boolean compressOnce(Path source, Path candidate, VideoInfo original, VideoCompressConfig config)
            throws IOException {
        VideoUtil.compress(source, candidate, config);
        return validMp4(candidate, original);
    }

    /** 按标准、低负载、容错顺序尝试。每次创建独立配置，避免不同任务互相影响。 */
    private List<VideoCompressConfig> attempts() {
        return List.of(
                new VideoCompressConfig(),
                new VideoCompressConfig().setMaxWidth(1280).setMaxHeight(720)
                        .setMaxVideoKbps(1200).setAudioKbps(96).setCrf(23)
                        .setPreset("veryfast").setThreads(2),
                new VideoCompressConfig().setMaxWidth(1280).setMaxHeight(720).setMaxFps(25)
                        .setMaxVideoKbps(1000).setAudioKbps(96).setCrf(25)
                        .setPreset("ultrafast").setThreads(1).setTolerateErrors(true));
    }

    private boolean validMp4(Path file, VideoInfo original) throws IOException {
        VideoInfo result = VideoUtil.inspect(file);
        // 转码允许少量帧舍入误差，但不能把截断的视频当作完整成品。
        return result.isBrowserMp4() && (original.audioCodec() == null || result.audioCodec() != null)
                && Math.abs(result.seconds() - original.seconds()) <= Math.max(0.25, original.seconds() * 0.01);
    }

    /** 保留原片直到数据库更新成功。MP4 / WebM 可以直接用，其他容器优先尝试无损复制视频轨。 */
    Path useOriginal(Path source, Path candidate, VideoInfo original) throws IOException {
        String name = candidate.getFileName().toString();
        if (original.isBrowserMp4()) {
            Files.copy(source, candidate);
        } else if (original.isH264()) {
            VideoUtil.remux(source, candidate, original);
            if (!validMp4(candidate, original)) {
                throw new IOException("重新封装后的视频不完整");
            }
        } else if (source.toString().endsWith(".webm") && original.format().contains("webm")
                && ("vp8".equals(original.codec()) || "vp9".equals(original.codec()))
                && (original.audioCodec() == null || "opus".equals(original.audioCodec())
                    || "vorbis".equals(original.audioCodec()))) {
            Files.copy(source, candidate);
            name = name.replace(".mp4", ".webm");
        } else {
            throw new IOException("原片编码不适合网页播放");
        }
        VideoUtil.verifyDecoding(candidate);
        return Files.move(candidate, files.video(name), StandardCopyOption.REPLACE_EXISTING);
    }

    private String createCover(Path video, String key, double duration) {
        Path cover = files.cover(key + ".jpg");
        try {
            if (!Files.exists(cover)) {
                VideoUtil.getCover(video, cover, duration);
            }
            return VideoFiles.COVER_URL + cover.getFileName();
        } catch (IOException | RuntimeException e) {
            log.warn("自动截取封面失败，使用前端默认封面 {}", video, e);
            return null;
        }
    }
}
