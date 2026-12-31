package com.gsx.Utils.VideoUtil;

import com.github.kokorin.jaffree.JaffreeException;
import com.github.kokorin.jaffree.ffmpeg.FFmpeg;
import com.github.kokorin.jaffree.ffmpeg.UrlInput;
import com.github.kokorin.jaffree.ffmpeg.UrlOutput;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class VideoUtil {

    private VideoUtil() {}

    public static Path compress(Path input, Path output) throws IOException {
        return compress(input, output, null);
    }

    /**
     * 同步压制已落盘的视频，返回生成的 MP4 文件路径。原文件和已存在的目标文件不会被覆盖。
     * config 可传 null。默认使用 H.264 + AAC，最高 1920x1080、30 fps、视频 1600 kbps。
     * 运行环境需要在 PATH 中提供支持 libx264 的 ffmpeg。
     */
    public static Path compress(Path input, Path output, VideoCompressConfig config) throws IOException {
        if (!Files.isRegularFile(input) || !Files.isReadable(input)) {
            throw new IOException("视频文件不存在或不可读: " + input);
        }
        if (output.getFileName() == null ||
                !output.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp4")) {
            throw new IllegalArgumentException("输出文件扩展名必须为 .mp4");
        }
        if (Files.exists(output)) {
            throw new FileAlreadyExistsException(output.toString());
        }

        VideoCompressConfig settings = config == null ? new VideoCompressConfig() : config;
        Path directory = Files.createDirectories(output.toAbsolutePath().getParent());
        // 只允许 FFmpeg 覆盖刚创建的临时文件，成功后再将完整文件移到目标路径。
        Path temp = Files.createTempFile(directory, ".transcode-", ".mp4");
        try {
            transcode(input.toAbsolutePath(), temp, settings);
            return Files.move(temp, output);
        } catch (JaffreeException e) {
            throw new IOException("视频压制失败: " + input, e);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void transcode(Path input, Path temp, VideoCompressConfig config) {
        // 等比缩小，避免放大小视频。yuv420p 要求宽高都是偶数。
        String scale = "scale=w='min(iw," + config.getMaxWidth() + ")':h='min(ih,"
                + config.getMaxHeight() + ")':force_original_aspect_ratio=decrease:force_divisible_by=2";

        FFmpeg.atPath()
                .addArgument("-nostdin")
                .addArgument("-xerror")
                .addArguments("-abort_on", "empty_output")
                .addInput(UrlInput.fromPath(input).addArguments("-protocol_whitelist", "file"))
                .addOutput(UrlOutput.toPath(temp)
                        .addArguments("-map", "0:V:0")  // 跳过内嵌封面
                        .addArguments("-map", "0:a:0?") // 允许静音视频
                        .addArguments("-vf", scale)
                        .addArguments("-fpsmax", String.valueOf(config.getMaxFps()))
                        .addArguments("-c:v", "libx264")
                        .addArguments("-pix_fmt", "yuv420p")
                        .addArguments("-preset", config.getPreset())
                        .addArguments("-crf", String.valueOf(config.getCrf()))
                        .addArguments("-maxrate:v", config.getMaxVideoKbps() + "k")
                        .addArguments("-bufsize:v", config.getBufferKbits() + "k")
                        .addArguments("-c:a", "aac")
                        .addArguments("-b:a", config.getAudioKbps() + "k")
                        .addArguments("-movflags", "+faststart"))
                .setOverwriteOutput(true)
                .execute();
    }
}
