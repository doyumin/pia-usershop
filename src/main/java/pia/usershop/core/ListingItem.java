package pia.usershop.core;

import java.util.Arrays;

/**
 * 진열할 아이템 한 종류의 정보. 개수는 담지 않는다.
 *
 * @param bytes    개수 1개로 직렬화한 아이템 ({@code ItemStack#serializeAsBytes})
 * @param itemKey  아이템 ID (예: food:tomato_soup, minecraft:diamond)
 * @param grade    등급 1~5
 * @param category 검색 분류
 * @param name     검색과 기록에 쓰는 표시 이름 (일반 텍스트)
 */
public record ListingItem(byte[] bytes, String itemKey, int grade, Category category, String name) {

    public boolean sameItem(ListingItem other) {
        return Arrays.equals(bytes, other.bytes);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ListingItem other && sameItem(other) && itemKey.equals(other.itemKey)
                && grade == other.grade && category == other.category && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(bytes);
    }

    @Override
    public String toString() {
        return "ListingItem[" + itemKey + ", grade=" + grade + ", " + name + "]";
    }
}
