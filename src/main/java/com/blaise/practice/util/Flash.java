package com.blaise.practice.util;

import java.io.Serializable;

/**
 * 重定向后显示一次的提示（Post/Redirect/Get）。由 {@link WebUtil#flash} 放进 Session，
 * app.tag 显示后立即移除。type 对应提示条样式：success / error / info。
 */
public class Flash implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String type;
    private final String message;

    public Flash(String type, String message) {
        this.type = type;
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }
}
