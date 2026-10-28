package com.blaise.practice.ai;

/** AI 调用失败：网络、超时、接口返回错误、输出不合格。消息会写进 ai_call_log.error_msg，不直接给用户看。 */
public class AiException extends Exception {

    public AiException(String message) {
        super(message);
    }

    public AiException(String message, Throwable cause) {
        super(message, cause);
    }
}
