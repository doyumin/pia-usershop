package pia.usershop.stall;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StallGeometryTest {

    @Test
    void yawFacesTowardStall() {
        // 노점의 남쪽(+z)에 서면 북쪽(-z)을 본다: yaw 180
        assertEquals(180f, Math.abs(StallGeometry.yawFacingStall(0, 1)), 0.01f);
        // 노점의 북쪽(-z)에 서면 남쪽(+z)을 본다: yaw 0
        assertEquals(0f, StallGeometry.yawFacingStall(0, -1), 0.01f);
        // 노점의 동쪽(+x)에 서면 서쪽(-x)을 본다: yaw 90
        assertEquals(90f, StallGeometry.yawFacingStall(1, 0), 0.01f);
        // 노점의 서쪽(-x)에 서면 동쪽(+x)을 본다: yaw -90
        assertEquals(-90f, StallGeometry.yawFacingStall(-1, 0), 0.01f);
    }

    @Test
    void firstOpenPicksEarliest() {
        assertEquals(2, StallGeometry.firstOpen(new boolean[]{false, false, true, true}));
        assertEquals(-1, StallGeometry.firstOpen(new boolean[]{false, false}));
    }
}
