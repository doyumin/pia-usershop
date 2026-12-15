package pia.usershop.admin;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AdminArgsTest {

    @Test
    void parseAmount() {
        assertEquals(1500L, AdminArgs.parseAmount("1,500", false));
        assertNull(AdminArgs.parseAmount("0", false));
        assertEquals(0L, AdminArgs.parseAmount("0", true));
        assertNull(AdminArgs.parseAmount("-5", true));
        assertNull(AdminArgs.parseAmount("abc", false));
        assertNull(AdminArgs.parseAmount("", false));
        assertNull(AdminArgs.parseAmount("9999999999999999", false));
    }

    @Test
    void parseInt() {
        assertEquals(-12, AdminArgs.parseInt("-12"));
        assertNull(AdminArgs.parseInt("1.5"));
        assertNull(AdminArgs.parseInt(null));
    }

    @Test
    void pageIndexIsZeroBased() {
        assertEquals(0, AdminArgs.pageIndex(new String[]{"name"}, 1));
        assertEquals(2, AdminArgs.pageIndex(new String[]{"name", "3"}, 1));
        assertEquals(0, AdminArgs.pageIndex(new String[]{"name", "x"}, 1));
        assertEquals(0, AdminArgs.pageIndex(new String[]{"name", "0"}, 1));
    }

    @Test
    void joinAndFilter() {
        assertEquals("a b", AdminArgs.joinFrom(new String[]{"x", "a", "b"}, 1));
        assertEquals("", AdminArgs.joinFrom(new String[]{"x"}, 1));
        assertEquals(List.of("Steve"), AdminArgs.filterPrefix(List.of("Steve", "Alex"), "st"));
    }
}
