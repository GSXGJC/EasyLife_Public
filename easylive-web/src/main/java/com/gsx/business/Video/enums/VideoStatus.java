package com.gsx.business.Video.enums;

public enum VideoStatus {
    NORMAL(0), COMPRESSING(1), REVIEWING(2), HIDDEN(3);

    private final int code;

    VideoStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
