package com.campuscat.vo;

import lombok.Data;

import java.util.List;

/** 通用分页响应 */
@Data
public class PageVO<T> {
    private List<T> list;
    private Long total;
    private Integer page;
    private Integer size;

    public PageVO(List<T> list, Long total, Integer page, Integer size) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.size = size;
    }
}
