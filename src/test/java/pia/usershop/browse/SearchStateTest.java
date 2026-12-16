package pia.usershop.browse;

import org.junit.jupiter.api.Test;
import pia.usershop.core.Category;
import pia.usershop.core.SearchQuery;

import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SearchStateTest {

    @Test
    void categoryCyclesThroughAllAndBack() {
        SearchState s = new SearchState(null);
        assertNull(s.category());
        s.cycleCategory(true);
        assertEquals(Category.FOOD, s.category());
        for (int i = 0; i < Category.values().length - 1; i++) {
            s.cycleCategory(true);
        }
        assertEquals(Category.ETC, s.category());
        s.cycleCategory(true);
        assertNull(s.category());
        s.cycleCategory(false);
        assertEquals(Category.ETC, s.category());
    }

    @Test
    void gradeCyclesOneToFiveThenAll() {
        SearchState s = new SearchState(null);
        for (int g = 1; g <= 5; g++) {
            s.cycleGrade(true);
            assertEquals(g, s.grade());
        }
        s.cycleGrade(true);
        assertNull(s.grade());
    }

    @Test
    void changingFilterResetsPageAndQueryFetchesOneExtra() {
        SearchState s = new SearchState("  수프 ");
        assertEquals("수프", s.text());
        s.nextPage();
        s.nextPage();
        SearchQuery q = s.query();
        assertEquals(90, q.offset());
        assertEquals(46, q.limit());
        s.cycleSort(true);
        assertEquals(0, s.page());
        assertEquals(SearchQuery.Sort.PRICE_DESC, s.sort());
        s.nextPage();
        s.setText("");
        assertNull(s.text());
        assertEquals(0, s.page());
        s.prevPage();
        assertEquals(0, s.page());
    }

    @Test
    void pagingMath() {
        assertEquals(1, Paging.pageCount(0, 45));
        assertEquals(1, Paging.pageCount(45, 45));
        assertEquals(2, Paging.pageCount(46, 45));
        assertEquals(1, Paging.clamp(99, 46, 45));
        assertEquals(0, Paging.clamp(-3, 46, 45));
        List<Integer> items = List.of(1, 2, 3, 4, 5);
        assertEquals(List.of(3, 4), Paging.slice(items, 1, 2));
        assertEquals(List.of(5), Paging.slice(items, 9, 2));
        assertEquals(List.of(), Paging.slice(List.<Integer>of(), 0, 2));
    }

    @Test
    void timeFormat() {
        assertEquals("1970-01-01 09:00", TimeFormat.format(0, ZoneId.of("Asia/Seoul")));
    }
}
