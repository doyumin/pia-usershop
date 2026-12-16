package pia.usershop.browse;

import java.util.List;

/** 쪽 나누기 계산 (Bukkit 에 의존하지 않는다). 쪽 번호는 0부터. */
public final class Paging {

    private Paging() {
    }

    /** 전체 쪽 수 (항목이 없어도 1). */
    public static int pageCount(int total, int perPage) {
        if (perPage <= 0) {
            throw new IllegalArgumentException("perPage");
        }
        return Math.max(1, (Math.max(0, total) + perPage - 1) / perPage);
    }

    /** 쪽 번호를 0 ~ 마지막 쪽 안으로 맞춘다. */
    public static int clamp(int page, int total, int perPage) {
        return Math.max(0, Math.min(page, pageCount(total, perPage) - 1));
    }

    /** 한 쪽 분량만 잘라 낸다. 범위를 벗어난 쪽은 마지막 쪽으로 본다. */
    public static <T> List<T> slice(List<T> items, int page, int perPage) {
        int p = clamp(page, items.size(), perPage);
        int from = Math.min(items.size(), p * perPage);
        int to = Math.min(items.size(), from + perPage);
        return items.subList(from, to);
    }
}
