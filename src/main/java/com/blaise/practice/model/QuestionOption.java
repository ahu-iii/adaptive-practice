package com.blaise.practice.model;

/** 选择题的一个选项，对应 options_json 里的 {"key":"A","text":"..."}。 */
public class QuestionOption {

    private String key;
    private String text;

    public QuestionOption() {
    }

    public QuestionOption(String key, String text) {
        this.key = key;
        this.text = text;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
