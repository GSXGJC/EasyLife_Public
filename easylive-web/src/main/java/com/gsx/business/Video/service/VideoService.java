package com.gsx.business.Video.service;

import com.gsx.business.Video.vo.VideoVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface VideoService {

    /**
     * 保存原片、插入压制中的投稿，再发送异步任务。返回时视频可能还未压制完成。
     */
    void publish(MultipartFile file, MultipartFile cover, String title,
                 String description, Integer category, Integer duration);

    /**
     * 分页查视频列表，返回 { list, total, hasMore }。
     */
    Map<String, Object> getVideoList(int page, int pageSize);

    /**
     * 查视频详情，不存在抛 ServiceException("视频不存在")。
     */
    VideoVO getVideoDetail(Long videoId);

    /**
     * 查当前登录用户发布的视频（「我的投稿」），没登录抛 401。
     * 核心表是 video_info（按 user_id 过滤），所以归 VideoService。
     */
    List<VideoVO> getMyVideos();
}
