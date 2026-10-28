package com.blaise.practice.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * 从模型回复里取出 JSON 对象（spec §5 结构化输出）：开了 json_object 时回复本身就是 JSON；
 * 没开或模型不听话时，可能包在 ```json 代码块里、前后还有说明文字，这里截取第一个 { 到最后一个 } 再解析。
 */
public final class AiJson {

    private AiJson() {
    }

    public static JsonObject extractObject(String content) throws AiException {
        if (content == null) {
            throw new AiException("回复为空");
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiException("回复里没有 JSON 对象：" + preview(content));
        }
        try {
            JsonElement e = JsonParser.parseString(content.substring(start, end + 1));
            if (!e.isJsonObject()) {
                throw new AiException("回复不是 JSON 对象：" + preview(content));
            }
            return e.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new AiException("回复里的 JSON 格式不对：" + preview(content), e);
        }
    }

    static String preview(String s) {
        String one = s.replaceAll("\\s+", " ").strip();
        return one.length() <= 120 ? one : one.substring(0, 120) + "…";
    }
}
