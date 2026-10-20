package com.blaise.practice.model;

import java.util.List;

/** 分页结果。page 从 1 开始。用普通类而不是 record：Tomcat 10.1 的 EL 不认 record 的访问器。 */
public class Page<T> {

    private final List<T> items;
    private final long total;
    private final int page;
    private final int size;

    public Page(List<T> items, long total, int page, int size) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<T> getItems() {
        return items;
    }

    public long getTotal() {
        return total;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public int getTotalPages() {
        return total == 0 ? 1 : (int) ((total + size - 1) / size);
    }

    public boolean isHasPrev() {
        return page > 1;
    }

    public boolean isHasNext() {
        return page < getTotalPages();
    }

    /** 本页第一条是总数里的第几条，用于“第 21–40 条，共 57 条”。 */
    public long getFrom() {
        return total == 0 ? 0 : (long) (page - 1) * size + 1;
    }

    public long getTo() {
        return Math.min((long) page * size, total);
    }
}
