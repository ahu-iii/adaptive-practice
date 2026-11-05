package com.blaise.practice.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.Set;

/**
 * 从模型回复里取出 JSON 对象（spec §5 结构化输出）：开了 json_object 时回复本身就是 JSON；
 * 没开或模型不听话时，可能包在 ```json 代码块里、前后还有说明文字，这里截取第一个 { 到最后一个 } 再解析。
 * <p>
 * 解析前先修一遍字符串里的反斜杠（{@link #repairEscapes}）：模型写 LaTeX 时常把 {@code \frac} 直接写成
 * {@code \frac}，按 JSON 规则 {@code \f} 是换页符、{@code \n} 开头的 {@code \neq} 会变成换行，{@code \s}、{@code \l} 干脆非法。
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
            JsonElement e = JsonParser.parseString(repairEscapes(content.substring(start, end + 1)));
            if (!e.isJsonObject()) {
                throw new AiException("回复不是 JSON 对象：" + preview(content));
            }
            return e.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new AiException("回复里的 JSON 格式不对：" + preview(content), e);
        }
    }

    /** 和 JSON 合法转义 \\b \\f \\n \\r \\t 撞车的常见 LaTeX 命令：遇到这些整词时把反斜杠当普通字符。 */
    private static final Set<String> LATEX = Set.of(
            "beta", "bar", "bf", "binom", "big", "bigl", "bigr", "bigg", "boldsymbol", "bmod", "bot", "bullet",
            "backslash", "begin", "boxed", "because",
            "frac", "forall", "flat", "frown", "frak",
            "neq", "ne", "nabla", "nu", "not", "neg", "newline", "ni", "notin", "nleq", "ngeq", "nmid", "nsubseteq",
            "rightarrow", "rho", "right", "rangle", "rceil", "rfloor", "rm", "rbrace",
            "times", "theta", "tau", "to", "top", "text", "textbf", "textit", "textrm", "tan", "tanh", "tilde",
            "triangle", "tfrac", "therefore", "texttt", "tt");

    /**
     * 只改 JSON 字符串里面的反斜杠：后面不是合法转义字符的（如 {@code \sum}、{@code \alpha}、反斜杠加 u 后面不是四位十六进制）、
     * 或者后面跟着的整个单词是 {@link #LATEX} 里的命令，就把反斜杠写成两个，按字面保留。其余原样不动。
     */
    public static String repairEscapes(String json) {
        StringBuilder sb = new StringBuilder(json.length() + 16);
        boolean inString = false;
        int n = json.length();
        for (int i = 0; i < n; i++) {
            char c = json.charAt(i);
            if (!inString) {
                sb.append(c);
                inString = c == '"';
                continue;
            }
            if (c == '"') {
                sb.append(c);
                inString = false;
                continue;
            }
            if (c != '\\' || i + 1 >= n) {
                sb.append(c);
                continue;
            }
            char next = json.charAt(i + 1);
            if (next == '"' || next == '\\' || next == '/') {
                sb.append(c).append(next);
                i++;
                continue;
            }
            if (next == 'u' && i + 5 < n && json.substring(i + 2, i + 6).matches("[0-9a-fA-F]{4}")) {
                sb.append(c);
                continue;
            }
            if ("bfnrt".indexOf(next) >= 0) {
                int j = i + 1;
                while (j < n && Character.isLetter(json.charAt(j)) && json.charAt(j) < 128) {
                    j++;
                }
                if (!LATEX.contains(json.substring(i + 1, j))) {
                    sb.append(c);
                    continue;
                }
            }
            sb.append("\\\\");
        }
        return sb.toString();
    }

    static String preview(String s) {
        String one = s.replaceAll("\\s+", " ").strip();
        return one.length() <= 120 ? one : one.substring(0, 120) + "…";
    }
}
