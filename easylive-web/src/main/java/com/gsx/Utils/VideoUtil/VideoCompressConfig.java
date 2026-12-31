package com.gsx.Utils.VideoUtil;

import java.util.Set;

/**
 * 单次 MP4 压制的可选参数。未设置或传 null 的字段使用默认值。
 * 分辨率是输出的上限，例如竖屏可设为 1080 x 1920。
 */
public final class VideoCompressConfig {
    private static final Set<String> PRESETS = Set.of(
            "ultrafast", "superfast", "veryfast", "faster", "fast",
            "medium", "slow", "slower", "veryslow", "placebo");

    private Integer maxWidth;
    private Integer maxHeight;
    private Integer maxFps;
    private Integer crf;
    private Integer maxVideoKbps;
    private Integer audioKbps;
    private Integer bufferKbits;
    private String preset;
    private int threads;
    private boolean tolerateErrors;

    /** 0 由编码器自动决定，重试时可以限制 CPU 占用。 */
    public int getThreads() {
        return threads;
    }

    public VideoCompressConfig setThreads(int threads) {
        this.threads = atLeast("threads", threads, 0);
        return this;
    }

    public boolean isTolerateErrors() {
        return tolerateErrors;
    }

    /** 仅在最后一次重试时允许跳过损坏帧，输出仍需校验。 */
    public VideoCompressConfig setTolerateErrors(boolean tolerateErrors) {
        this.tolerateErrors = tolerateErrors;
        return this;
    }

    public int getMaxWidth() {
        return maxWidth == null ? 1920 : maxWidth;
    }

    public VideoCompressConfig setMaxWidth(Integer width) {
        this.maxWidth = atLeast("maxWidth", width, 2);
        return this;
    }

    public int getMaxHeight() {
        return maxHeight == null ? 1080 : maxHeight;
    }

    public VideoCompressConfig setMaxHeight(Integer height) {
        this.maxHeight = atLeast("maxHeight", height, 2);
        return this;
    }

    public int getMaxFps() {
        return maxFps == null ? 30 : maxFps;
    }

    public VideoCompressConfig setMaxFps(Integer fps) {
        this.maxFps = atLeast("maxFps", fps, 1);
        return this;
    }

    /** H.264 质量参数，数值越低画质越高。使用有损模式以便同时限制码率。 */
    public int getCrf() {
        return crf == null ? 22 : crf;
    }

    public VideoCompressConfig setCrf(Integer crf) {
        if (crf != null && (crf < 1 || crf > 51)) {
            throw new IllegalArgumentException("crf 必须在 1 到 51 之间");
        }
        this.crf = crf;
        return this;
    }

    public int getMaxVideoKbps() {
        return maxVideoKbps == null ? 1600 : maxVideoKbps;
    }

    public VideoCompressConfig setMaxVideoKbps(Integer kbps) {
        this.maxVideoKbps = atLeast("maxVideoKbps", kbps, 1);
        return this;
    }

    public int getAudioKbps() {
        return audioKbps == null ? 128 : audioKbps;
    }

    public VideoCompressConfig setAudioKbps(Integer kbps) {
        this.audioKbps = atLeast("audioKbps", kbps, 1);
        return this;
    }

    /** 默认容纳两秒的视频数据，修改最大码率后自动跟随。 */
    public long getBufferKbits() {
        return bufferKbits == null ? 2L * getMaxVideoKbps() : bufferKbits;
    }

    public VideoCompressConfig setBufferKbits(Integer kbits) {
        this.bufferKbits = atLeast("bufferKbits", kbits, 1);
        return this;
    }

    public String getPreset() {
        return preset == null ? "medium" : preset;
    }

    public VideoCompressConfig setPreset(String preset) {
        String value = preset == null || preset.isBlank() ? null : preset.trim();
        if (value != null && !PRESETS.contains(value)) {
            throw new IllegalArgumentException("不支持的 libx264 preset: " + preset);
        }
        this.preset = value;
        return this;
    }

    private static Integer atLeast(String name, Integer value, int minimum) {
        if (value != null && value < minimum) {
            throw new IllegalArgumentException(name + " 不能小于 " + minimum);
        }
        return value;
    }
}
