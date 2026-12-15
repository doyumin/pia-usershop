package pia.usershop.stall;

/** 노점 앞 위치 계산 (Bukkit 에 의존하지 않는 부분). */
final class StallGeometry {

    /** 노점 옆 네 방향 (동, 남, 서, 북). {dx, dz} */
    static final int[][] SIDES = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private StallGeometry() {
    }

    /** 앞에서 노점을 바라볼 때의 yaw. (dx, dz) 는 노점에서 서는 자리로 가는 방향. */
    static float yawFacingStall(int dx, int dz) {
        // 마인크래프트 yaw: 바라보는 방향 = (-sin, cos). 노점은 서는 자리의 반대쪽에 있다.
        double lookX = -dx;
        double lookZ = -dz;
        return (float) Math.toDegrees(Math.atan2(-lookX, lookZ));
    }

    /** 먼저 쓸 수 있는 옆 방향의 번호. 없으면 -1. */
    static int firstOpen(boolean[] open) {
        for (int i = 0; i < open.length; i++) {
            if (open[i]) {
                return i;
            }
        }
        return -1;
    }
}
