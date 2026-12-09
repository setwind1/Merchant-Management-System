package team1.merchant.common.api;

import java.util.Collections;
import java.util.List;

/**
 * 统一分页响应：{@code data: {total, page, size, list}}（见《后端总体设计文档》8.2）。
 *
 * <p>列表为空时返回 {@code list: []} 与 {@code total: 0}，不返回 {@code null}，
 * 前端可以少写一层判空。</p>
 *
 * @param <T> 列表元素类型
 */
public class PageResult<T> {

    private long total;
    private long page;
    private long size;
    private List<T> list;

    public PageResult() {
    }

    public PageResult(List<T> list, long total, long page, long size) {
        this.list = list == null ? Collections.emptyList() : list;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> of(List<T> list, long total, long page, long size) {
        return new PageResult<>(list, total, page, size);
    }

    public static <T> PageResult<T> empty(long page, long size) {
        return new PageResult<>(Collections.emptyList(), 0L, page, size);
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public long getPage() {
        return page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list == null ? Collections.emptyList() : list;
    }
}
