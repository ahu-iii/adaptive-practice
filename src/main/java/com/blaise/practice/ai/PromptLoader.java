package com.blaise.practice.ai;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 提示词模板（spec §5 Prompt 管理）：resources/prompts/&lt;名称&gt;_v&lt;N&gt;.txt，
 * 文件里用单独一行的 [system] 和 [user] 分成两段，{{变量}} 在调用时替换。
 * 改提示词时新建 _v2 文件、改 {@link AiFeature} 里的名字，旧版本留着对比效果。
 */
public final class PromptLoader {

    private static final Pattern VAR = Pattern.compile("\\{\\{(\\w+)}}");
    private static final Map<String, String[]> CACHE = new ConcurrentHashMap<>();

    private PromptLoader() {
    }

    /** 读模板并填变量；模板里用到但没传的变量直接报错，免得把 {{xxx}} 原样发给模型。 */
    public static Prompt load(String name, Map<String, String> vars) {
        String[] parts = CACHE.computeIfAbsent(name, PromptLoader::read);
        return new Prompt(name, fill(name, parts[0], vars), fill(name, parts[1], vars), Map.copyOf(vars));
    }

    /**
     * 学生写的内容放进提示词之前先过一遍（spec §5 防提示词注入）：模板用 &lt;&lt;&lt; &gt;&gt;&gt; 做分隔标记，
     * 把内容里同样的符号换掉，学生没法提前“闭合”分隔区、把后面的话伪装成指令。
     */
    public static String untrusted(String text) {
        if (text == null || text.isBlank()) {
            return "（未作答）";
        }
        return text.replace("<<<", "‹‹‹").replace(">>>", "›››");
    }

    static String fill(String name, String template, Map<String, String> vars) {
        Matcher m = VAR.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = vars.get(m.group(1));
            if (value == null) {
                throw new IllegalArgumentException("提示词 " + name + " 缺少变量 " + m.group(1));
            }
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString().strip();
    }

    static String[] split(String name, String text) {
        int sys = text.indexOf("[system]");
        int user = text.indexOf("[user]");
        if (sys < 0 || user < sys) {
            throw new IllegalStateException("提示词 " + name + " 要有 [system] 和 [user] 两段，且 [system] 在前");
        }
        return new String[]{text.substring(sys + "[system]".length(), user), text.substring(user + "[user]".length())};
    }

    private static String[] read(String name) {
        String path = "prompts/" + name + ".txt";
        try (InputStream in = PromptLoader.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("找不到提示词文件 " + path);
            }
            return split(name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("读取提示词文件 " + path + " 失败", e);
        }
    }
}
