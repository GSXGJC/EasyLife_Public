package com.gsx.handler.RabbitMQ;

import com.gsx.business.Video.message.VideoCompressMessage;
import com.gsx.business.Video.service.VideoCompressService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class VideoCompressConsumer {
    private final VideoCompressService service;

    public VideoCompressConsumer(VideoCompressService service) {
        this.service = service;
    }

    // 单机串行处理，编码重试由 Service 负责，避免坏消息在队列里无限循环。
    @RabbitListener(queues = "videoCompressQueue", concurrency = "1")
    public void compressVideo(VideoCompressMessage message) {
        try {
            service.compress(message);
        } catch (RuntimeException e) {
            throw new AmqpRejectAndDontRequeueException("压制任务处理异常 " + message, e);
        }
    }
}
