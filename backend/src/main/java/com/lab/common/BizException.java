package com.lab.common;

import lombok.Getter;

/** 业务异常，由全局处理器转成 Result */
@Getter
public class BizException extends RuntimeException {
    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this(400, message);
    }
}