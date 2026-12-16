package pia.usershop.browse;

import pia.usershop.core.Category;
import pia.usershop.core.SearchQuery;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 검색 화면의 조건(글자·분류·등급·정렬·쪽). 조건을 바꾸면 첫 쪽으로 돌아간다. Bukkit 에 의존하지 않는다. */
public final class SearchState {

    public static final int PAGE_SIZE = 45;
    public static final int MAX_GRADE = 5;

    private static final List<Category> CATEGORIES = withAll(Arrays.asList(Category.values()));
    private static final List<Integer> GRADES = withAll(List.of(1, 2, 3, 4, 5));
    private static final List<SearchQuery.Sort> SORTS = Arrays.asList(SearchQuery.Sort.values());

    private String text;
    private Category category;
    private Integer grade;
    private SearchQuery.Sort sort = SearchQuery.Sort.PRICE_ASC;
    private int page;

    public SearchState(String text) {
        setText(text);
    }

    public String text() {
        return text;
    }

    public Category category() {
        return category;
    }

    public Integer grade() {
        return grade;
    }

    public SearchQuery.Sort sort() {
        return sort;
    }

    public int page() {
        return page;
    }

    /** 빈 글자는 검색어 없음으로 본다. */
    public void setText(String value) {
        this.text = value == null || value.isBlank() ? null : value.strip();
        this.page = 0;
    }

    public void cycleCategory(boolean forward) {
        category = cycle(CATEGORIES, category, forward);
        page = 0;
    }

    public void cycleGrade(boolean forward) {
        grade = cycle(GRADES, grade, forward);
        page = 0;
    }

    public void cycleSort(boolean forward) {
        sort = cycle(SORTS, sort, forward);
        page = 0;
    }

    public void nextPage() {
        page++;
    }

    public void prevPage() {
        page = Math.max(0, page - 1);
    }

    /** 다음 쪽 존재 여부를 알려고 한 건 더 가져온다. */
    public SearchQuery query() {
        return new SearchQuery(text, category, grade, sort, page * PAGE_SIZE, PAGE_SIZE + 1);
    }

    /** 목록을 돌려 다음(또는 이전) 값을 고른다. 목록에 없는 값이면 첫 값. null 도 목록 안의 값으로 쓸 수 있다. */
    static <T> T cycle(List<T> values, T current, boolean forward) {
        int index = values.indexOf(current);
        int size = values.size();
        int next = index < 0 ? 0 : (index + (forward ? 1 : size - 1)) % size;
        return values.get(next);
    }

    private static <T> List<T> withAll(List<T> values) {
        List<T> list = new ArrayList<>();
        list.add(null); // null = 전체
        list.addAll(values);
        return list;
    }
}
