package com.sgiri.comun.web;

import java.util.List;

public record PageMeta(int page, int pageSize, long total, int totalPages) {

    public static PageMeta of(int page, int pageSize, long total) {
        int pages = pageSize <= 0 ? 0 : (int) Math.ceil((double) total / pageSize);
        return new PageMeta(page, pageSize, total, pages);
    }
}
