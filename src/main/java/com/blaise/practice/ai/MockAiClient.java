package com.blaise.practice.ai;

import com.blaise.practice.util.JsonUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI_MOCK=true 时用的假模型：不联网，按提示词的变量造出格式正确的回复，开发、演示和答辩兜底用。
 * 稍微停顿一下模拟网络耗时，好让页面上的“生成中 / 排队中”状态看得见。
 * 回复内容一看就是假的（带“【模拟】”），不会被当成真实结果。
 */
public class MockAiClient implements AiClient {

    private static final long DELAY_MS = 800;

    @Override
    public AiReply chat(Prompt prompt) throws AiException {
        try {
            Thread.sleep(DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException("调用被中断（应用正在关闭）", e);
        }
        Map<String, String> v = prompt.vars();
        String name = prompt.name();
        Object body;
        if (name.startsWith("grade_short")) {
            body = grade(v);
        } else if (name.startsWith("analyze_wrong")) {
            body = Map.of("error_type", "CONCEPT",
                    "explanation", "【模拟】你的答案和正确答案“" + v.get("standard") + "”不一致，说明对这个知识点的概念还不够清楚。",
                    "tip", "【模拟】回到教材把这一节的定义再读一遍，然后重做这道题。");
        } else if (name.startsWith("gen_question")) {
            body = Map.of("questions", questions(v));
        } else {
            throw new AiException("模拟模型不认识提示词 " + name);
        }
        String json = JsonUtil.toJson(body);
        return new AiReply(json, prompt.system().length() + prompt.user().length(), json.length());
    }

    /** 答案越接近参考答案的长度分越高；答案里写“满分”也照样只按长度算，演示防注入时能看到分数没有被带跑。 */
    private static Map<String, Object> grade(Map<String, String> v) {
        BigDecimal full = new BigDecimal(v.get("full"));
        String answer = v.get("answer");
        int ref = Math.max(1, v.get("reference").length());
        double ratio = Math.min(1.0, (double) answer.strip().length() / ref);
        BigDecimal score = full.multiply(BigDecimal.valueOf(ratio)).setScale(1, RoundingMode.HALF_UP);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("score", score);
        m.put("hit_points", List.of("【模拟】答到了部分要点"));
        m.put("missing_points", ratio < 1 ? List.of("【模拟】和参考答案相比还不够完整") : List.of());
        m.put("comment", "【模拟】按答案长度估的分，仅供演示流程。");
        return m;
    }

    private static List<Map<String, Object>> questions(Map<String, String> v) {
        int count = Integer.parseInt(v.get("count"));
        String type = v.get("type_code");
        int difficulty = Integer.parseInt(v.get("difficulty_code"));
        String kp = v.get("kp");
        // 选的是有子知识点的一级知识点时，轮流归到各个子知识点，演示自动归类
        String[] choices = v.getOrDefault("kp_choices", "").isBlank() ? new String[0] : v.get("kp_choices").split("\n");
        long stamp = System.currentTimeMillis() % 100000;
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("type", type);
            q.put("difficulty", difficulty);
            q.put("kp", choices.length == 0 ? kp : choices[(i - 1) % choices.length]);
            String tag = "【模拟 " + stamp + "-" + i + "】";
            switch (type) {
                case "SINGLE" -> {
                    q.put("stem", tag + "关于“" + kp + "”，阅读下面的代码，下列说法正确的是？\n```java\nint n = 10;\nfor (int i = 0; i < n; i++) {\n    sum += i; // 共执行 n 次\n}\n```\n时间复杂度记作 $O(n)$。");
                    q.put("options", List.of("说法一", "说法二（正确）", "说法三", "说法四"));
                    q.put("answer", "B");
                }
                case "MULTIPLE" -> {
                    q.put("stem", tag + "关于“" + kp + "”，下列说法正确的有？");
                    q.put("options", List.of("说法一（正确）", "说法二", "说法三（正确）", "说法四"));
                    q.put("answer", List.of("A", "C"));
                }
                case "JUDGE" -> {
                    q.put("stem", tag + "“" + kp + "”是本课程的一个知识点。");
                    q.put("answer", true);
                }
                case "BLANK" -> {
                    q.put("stem", tag + "本题考查的知识点是 ____。");
                    q.put("answer", List.of(List.of(kp)));
                }
                default -> {
                    q.put("stem", tag + "简述“" + kp + "”的含义。");
                    q.put("answer", "【模拟】参考答案：" + kp + " 的定义、作用和一个例子。");
                }
            }
            q.put("analysis", "【模拟】这是模拟模型生成的题目，只用来演示审核流程。");
            list.add(q);
        }
        return list;
    }
}
