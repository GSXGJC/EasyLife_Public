package com.gsx.business.Video.message;

/** 只发送主键和服务端生成的临时文件名，两个目录由服务器配置决定。 */
public record VideoCompressMessage(Long videoId, String sourceFileName) {
}
