package com.sgiri.comun.web;

import java.util.List;

public record PageResponse<T>(List<T> data, PageMeta meta) {

    public static <T> PageResponse<T> of(List<T> data, int page, int pageSize, long total) {
        return new PageResponse<>(data, PageMeta.of(page, pageSize, total));
    }
}
