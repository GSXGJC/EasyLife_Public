package com.gsx.Utils.VideoUtil;

import com.github.kokorin.jaffree.JaffreeException;
import com.github.kokorin.jaffree.StreamType;
import com.github.kokorin.jaffree.ffmpeg.FFmpeg;
import com.github.kokorin.jaffree.ffmpeg.NullOutput;
import com.github.kokorin.jaffree.ffmpeg.UrlInput;
import com.github.kokorin.jaffree.ffmpeg.UrlOutput;
import com.github.kokorin.jaffree.ffprobe.FFprobe;
import com.github.kokorin.jaffree.ffprobe.FFprobeResult;
import com.github.kokorin.jaffree.ffprobe.Stream;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class VideoUtil {

    private VideoUtil() {}

    // 只接收本地媒体文件，避免把用户上传的播放列表当作文件或网络请求执行。
    private static final String FORMATS =
            "mov,mp4,m4a,3gp,3g2,mj2,matroska,webm,avi,flv,mpegts,mpeg,asf,ogg,h264,hevc";

    private static UrlInput localInput(Path input) {
        return UrlInput.fromPath(input.toAbsolutePath())
                .addArguments("-protocol_whitelist", "file")
                .addArguments("-format_whitelist", FORMATS);
    }

    public record VideoInfo(double seconds, String format, String brand, String codec,
                            String pixelFormat, String audioCodec) {
        public boolean isH264() {
            return "h264".equals(codec) && "yuv420p".equals(pixelFormat);
        }

        public boolean isBrowserMp4() {
            return format.contains("mp4") && brand != null && !brand.startsWith("qt")
                    && isH264() && (audioCodec == null || "aac".equals(audioCodec));
        }
    }

    /** 时长以秒为单位。跳过音频文件中可能存在的内嵌专辑封面。 */
    public static VideoInfo inspect(Path input) throws IOException {
        try {
            FFprobeResult result = FFprobe.atPath()
                    .addArguments("-protocol_whitelist", "file")
                    .addArguments("-format_whitelist", FORMATS)
                    .setInput(input.toAbsolutePath()).setShowStreams(true).setShowFormat(true).execute();
            Stream video = result.getStreams().stream()
                    .filter(s -> s.getCodecType() == StreamType.VIDEO)
                    .filter(s -> !Boolean.TRUE.equals(s.getDisposition().getAttachedPic()))
                    .findFirst().orElseThrow(() -> new IOException("没有找到视频轨道"));
            String audio = result.getStreams().stream()
                    .filter(s -> s.getCodecType() == StreamType.AUDIO)
                    .map(Stream::getCodecName).findFirst().orElse(null);
            var format = result.getFormat();
            Float seconds = video.getDuration();
            if (seconds == null || seconds <= 0) {
                seconds = format.getDuration();
            }
            if (seconds == null || !Float.isFinite(seconds) || seconds <= 0) {
                throw new IOException("无法读取视频时长");
            }
            return new VideoInfo(seconds, format.getFormatName(), format.getTag("major_brand"),
                    video.getCodecName(), video.getPixFmt(), audio);
        } catch (JaffreeException e) {
            throw new IOException("读取视频信息失败: " + input, e);
        }
    }

    public static double getDuration(Path input) throws IOException {
        return inspect(input).seconds();
    }

    /** 优先取中间帧。极短视频或无法定位到中点时，再从开头取一帧。 */
    public static Path getCover(Path input, Path output) throws IOException {
        return getCover(input, output, getDuration(input));
    }

    /** 调用方已取得时长时复用该值，省去一次 FFprobe。 */
    public static Path getCover(Path input, Path output, double durationSeconds) throws IOException {
        long midpointMs = Math.round(durationSeconds * 1000 / 2);
        Files.createDirectories(output.toAbsolutePath().getParent());
        Path temp = Files.createTempFile(output.toAbsolutePath().getParent(), ".cover-", ".jpg");
        try {
            for (long position : new long[]{midpointMs, 0}) {
                try {
                    FFmpeg.atPath().addArgument("-nostdin").setOverwriteOutput(true)
                            .addArguments("-abort_on", "empty_output")
                            .addInput(localInput(input).setPosition(position))
                            .addOutput(UrlOutput.toPath(temp).addArguments("-map", "0:V:0")
                                    .addArguments("-frames:v", "1").addArguments("-update", "1")
                                    .addArguments("-vf", "scale='min(960,iw)':-2")
                                    .addArguments("-q:v", "3"))
                            .execute();
                    if (Files.size(temp) > 0) {
                        return Files.move(temp, output);
                    }
                } catch (JaffreeException e) {
                    if (position == 0) {
                        throw new IOException("截取封面失败", e);
                    }
                }
            }
            throw new IOException("没有可用的视频帧");
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** 保留 H.264 视频轨道，必要时只转换音频，避免再次压制画面。 */
    public static void remux(Path input, Path output, VideoInfo info) throws IOException {
        try {
            FFmpeg.atPath().addArgument("-nostdin").addArgument("-xerror")
                    .addInput(localInput(input))
                    .addOutput(UrlOutput.toPath(output).addArguments("-map", "0:V:0")
                            .addArguments("-map", "0:a:0?").addArguments("-c:v", "copy")
                            .addArguments("-c:a", "aac".equals(info.audioCodec()) ? "copy" : "aac")
                            .addArguments("-movflags", "+faststart"))
                    .execute();
        } catch (JaffreeException e) {
            throw new IOException("重新封装 MP4 失败", e);
        }
    }

    /** 仅在兜底时完整解码检查，防止只读到文件头就发布损坏的原片。 */
    public static void verifyDecoding(Path input) throws IOException {
        try {
            FFmpeg.atPath().addArgument("-nostdin").addArgument("-xerror")
                    .addArguments("-abort_on", "empty_output")
                    .addInput(localInput(input))
                    .addOutput(new NullOutput().addArguments("-map", "0:V:0").addArguments("-map", "0:a:0?"))
                    .execute();
        } catch (JaffreeException e) {
            throw new IOException("视频解码校验失败", e);
        }
    }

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

        FFmpeg ffmpeg = FFmpeg.atPath().addArgument("-nostdin").addArguments("-abort_on", "empty_output");
        UrlInput source = localInput(input).addArguments("-threads", String.valueOf(config.getThreads()));
        if (config.isTolerateErrors()) {
            source.addArguments("-err_detect", "ignore_err").addArguments("-fflags", "+discardcorrupt");
        } else {
            ffmpeg.addArgument("-xerror");
        }
        ffmpeg.addInput(source)
                .addOutput(UrlOutput.toPath(temp)
                        .addArguments("-map", "0:V:0")  // 跳过内嵌封面
                        .addArguments("-map", "0:a:0?") // 允许静音视频
                        .addArguments("-vf", scale)
                        .addArguments("-fpsmax", String.valueOf(config.getMaxFps()))
                        .addArguments("-c:v", "libx264")
                        .addArguments("-threads:v", String.valueOf(config.getThreads()))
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
