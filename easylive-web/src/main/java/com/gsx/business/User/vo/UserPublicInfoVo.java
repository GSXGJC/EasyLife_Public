package com.gsx.business.User.vo;

/** 公开资料的字段白名单，独立于包含登录凭据的 User 实体。 */
public record UserPublicInfoVo(
        String userId,
        String nickName,
        String avatar,
        String email,
        Integer sex,
        String birthday,
        String school,
        String personalIntroduction,
        Integer status,
        String noticeInfo
) {}
