package com.example.activityplatform.common;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分页查询结果。
 *
 * @param <T> 每条记录的类型
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private final long total;
    private final List<T> records;

    public PageResult(long total, List<T> records) {
        this.total = total;
        this.records = records == null ? List.of() : List.copyOf(records);
    }
}