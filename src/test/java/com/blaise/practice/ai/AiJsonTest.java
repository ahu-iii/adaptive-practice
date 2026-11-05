package com.blaise.practice.ai;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiJsonTest {

    private static String stem(String json) throws AiException {
        JsonObject o = AiJson.extractObject(json);
        return o.get("stem").getAsString();
    }

    @Test
    void keepsLatexWrittenWithSingleBackslash() throws AiException {
        assertEquals("$\\frac{1}{2} \\neq \\times \\sum \\alpha$",
                stem("{\"stem\": \"$\\frac{1}{2} \\neq \\times \\sum \\alpha$\"}"));
        assertEquals("$\\underline{x}$", stem("{\"stem\": \"$\\underline{x}$\"}"), "\\u 后面不是十六进制");
    }

    @Test
    void realEscapesStillWork() throws AiException {
        assertEquals("第一行\n第二行\tA\"B\\C 中", stem("{\"stem\": \"第一行\\n第二行\\tA\\\"B\\\\C \\u4e2d\"}"));
        assertEquals("\\frac{1}{2}", stem("{\"stem\": \"\\\\frac{1}{2}\"}"), "已经写成两个反斜杠的不动");
        assertEquals("```java\nint n;\n```", stem("{\"stem\": \"```java\\nint n;\\n```\"}"), "\\n 后面跟普通单词仍是换行");
    }

    @Test
    void outsideStringsUntouched() {
        assertEquals("{\"a\": 1}", AiJson.repairEscapes("{\"a\": 1}"));
    }
}
