package com.gsx.business.Video.service.impl;

import com.gsx.Utils.ResultUtil.ResultCode;
import com.gsx.business.Video.entity.Video;
import com.gsx.business.Video.enums.VideoStatus;
import com.gsx.business.Video.message.VideoCompressMessage;
import com.gsx.business.Video.service.VideoFiles;
import com.gsx.business.Video.service.VideoService;
import com.gsx.business.Video.vo.VideoVO;
import com.gsx.handler.ExceptionHandler.ServiceException;
import com.gsx.handler.RabbitMQ.RabbitMQProducer;
import com.gsx.handler.UserHolder;
import com.gsx.mapper.VideoMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class VideoServiceImpl implements VideoService {

    private static final Logger log = LoggerFactory.getLogger(VideoServiceImpl.class);

    private final VideoMapper videoMapper;
    private final VideoFiles files;
    private final RabbitMQProducer producer;

    public VideoServiceImpl(VideoMapper videoMapper, VideoFiles files, RabbitMQProducer producer) {
        this.videoMapper = videoMapper;
        this.files = files;
        this.producer = producer;
    }

    @Override
    public void publish(MultipartFile file, MultipartFile cover, String title,
                        String description, Integer category, Integer duration) {
        String userId = UserHolder.getUserId();
        if (userId == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        if (file == null || file.isEmpty()) {
            throw new ServiceException("视频文件不能为空");
        }
        if (title == null || title.isBlank()) {
            throw new ServiceException("标题不能为空");
        }

        // 同一份投稿共用一个 UUID。原文件保留后缀，成品默认输出为 MP4。
        String key = UUID.randomUUID().toString();
        String sourceName = key + "." + extension(file);
        Path source = files.source(sourceName);
        String coverName = null;
        if (cover != null && !cover.isEmpty()) {
            if (cover.getSize() > 5 * 1024 * 1024) {
                throw new ServiceException("封面图片过大，请上传 5MB 以内的图片");
            }
            String ext = extension(cover);
            if (!Set.of("jpg", "jpeg", "png", "webp", "gif", "avif").contains(ext)) {
                throw new ServiceException("请上传 JPG、PNG、WebP、GIF 或 AVIF 封面");
            }
            coverName = key + "." + ext;
        }

        Video video = new Video();
        video.setUserId(userId);
        video.setTitle(title);
        video.setDescription(description);
        video.setCategory(category == null ? 0 : category);
        video.setCover(coverName == null ? null : VideoFiles.COVER_URL + coverName);
        video.setVideoUrl(VideoFiles.VIDEO_URL + key + ".mp4");
        video.setDuration(0); // 消费者用 FFprobe 读取真实时长，不依赖前端传值。
        video.setStatus(VideoStatus.COMPRESSING.getCode());

        // 此处只有一条插入语句，MyBatis 在返回时已提交。避免把发消息也包进数据库事务。
        try {
            saveFile(file, source);
            if (coverName != null) {
                saveFile(cover, files.cover(coverName));
            }
            videoMapper.insertVideo(video);
        } catch (RuntimeException e) {
            deleteQuietly(source);
            if (coverName != null) {
                deleteQuietly(files.cover(coverName));
            }
            throw e;
        }

        try {
            producer.send("Exchange1", "videoCompress", new VideoCompressMessage(video.getVideoId(), sourceName));
        } catch (RuntimeException e) {
            log.error("压制任务发送失败，保留原片 videoId={}, file={}", video.getVideoId(), sourceName, e);
            videoMapper.hideUnplayable(video.getVideoId());
            throw new ServiceException("视频处理任务发送失败，请稍后重试");
        }
    }

    private String extension(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null || !name.contains(".")) {
            return "bin";
        }
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return ext.matches("[a-z0-9]{1,10}") ? ext : "bin";
    }

    private void saveFile(MultipartFile file, Path target) {
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException e) {
            log.error("上传文件保存失败 {}", target, e);
            throw new ServiceException("文件保存失败");
        }
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("清理上传文件失败 {}", path, e);
        }
    }

    @Override
    public Map<String, Object> getVideoList(int page, int pageSize) {
        // 前端传的是"第几页"（从 1 开始），数据库 LIMIT 要的是"跳过几行"
        int offset = (page - 1) * pageSize;
        List<VideoVO> list = videoMapper.selectVideoList(offset, pageSize);
        long total = videoMapper.countVideo();
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("hasMore", (long) page * pageSize < total);
        return result;
    }

    @Override
    public VideoVO getVideoDetail(Long videoId) {
        VideoVO video = videoMapper.selectVideoById(videoId);
        if (video == null) {
            throw new ServiceException("视频不存在");
        }
        videoMapper.increasePlayCount(videoId);
        return video;
    }

    @Override
    public List<VideoVO> getMyVideos() {
        // 拦截器对 GET /video/** 是"可选登录"，走到这必须真登录，
        // 没登录 UserHolder 里是 null，这里拦一道（和互动"我的列表"同一套路）
        String userId = UserHolder.getUserId();
        if (userId == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }

        List<VideoVO> videos = videoMapper.selectMyVideoList(userId);
        // 处理中的地址只是占位，前端拿到状态即可。
        for (VideoVO video : videos) {
            if (video.getStatus() != VideoStatus.NORMAL.getCode()) {
                video.setVideoUrl(null);
            }
        }
        return videos;
    }
}
