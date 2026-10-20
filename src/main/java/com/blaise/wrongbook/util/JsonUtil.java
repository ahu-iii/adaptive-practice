package com.blaise.wrongbook.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Gson 单例 + 统一的 JSON 响应体 {code, msg, data}。 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd HH:mm:ss")
            .disableHtmlEscaping()
            .create();

    private JsonUtil() {
    }

    public static Gson gson() {
        return GSON;
    }

    public static String toJson(Object obj) {
        return GSON.toJson(obj);
    }

    public static <T> T fromJson(String json, Class<T> type) {
        return GSON.fromJson(json, type);
    }

    public static void write(HttpServletResponse resp, int httpStatus, Result<?> body) throws IOException {
        resp.setStatus(httpStatus);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(toJson(body));
    }

    public static void ok(HttpServletResponse resp, Object data) throws IOException {
        write(resp, HttpServletResponse.SC_OK, Result.ok(data));
    }

    public record Result<T>(int code, String msg, T data) {
        public static <T> Result<T> ok(T data) {
            return new Result<>(0, "ok", data);
        }

        public static Result<Void> fail(int code, String msg) {
            return new Result<>(code, msg, null);
        }
    }
}
