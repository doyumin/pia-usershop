package pia.usershop.core;

/**
 * 검색 조건. null 인 조건은 쓰지 않는다.
 *
 * @param text     이름 또는 아이템 ID 에 들어 있는 글자
 * @param category 분류
 * @param grade    등급 (정확히 일치)
 */
public record SearchQuery(String text, Category category, Integer grade, Sort sort, int offset, int limit) {

    public enum Sort {
        PRICE_ASC("낮은 가격순"),
        PRICE_DESC("높은 가격순"),
        NEWEST("최신 등록순");

        private final String label;

        Sort(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public static SearchQuery all() {
        return new SearchQuery(null, null, null, Sort.PRICE_ASC, 0, 45);
    }
}
