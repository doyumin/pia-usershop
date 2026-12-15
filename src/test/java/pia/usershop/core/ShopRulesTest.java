package pia.usershop.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopRulesTest {

    @Test
    void feeRoundsDown() {
        ShopRules rules = ShopRules.defaults(); // 5%
        assertEquals(5, rules.feeOf(100));
        assertEquals(0, rules.feeOf(19));
        assertEquals(1, rules.feeOf(20));
        assertEquals(6, rules.feeOf(139));
    }

    @Test
    void feeDoesNotOverflow() {
        ShopRules rules = ShopRules.defaults();
        long total = Long.MAX_VALUE - 7;
        long expected = java.math.BigInteger.valueOf(total).multiply(java.math.BigInteger.valueOf(50))
                .divide(java.math.BigInteger.valueOf(1000)).longValueExact();
        assertEquals(expected, rules.feeOf(total));
    }
}
