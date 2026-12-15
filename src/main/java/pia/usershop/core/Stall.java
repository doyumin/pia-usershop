package pia.usershop.core;

import java.util.UUID;

/**
 * 노점 하나. 광장 상가 칸은 비어 있을 때도 노점으로 저장하고 {@code owner} 가 null 이다.
 *
 * @param group      노점 수를 세는 묶음 (보통 섬 ID). null 이면 주인 기준
 * @param rentUntil  광장 임대 만료 시각 (epoch ms). 섬 노점과 빈 칸은 0
 * @param noticeStage 광장 만료 알림 단계 (0 없음, 1 하루 전 보냄, 2 한 시간 전 보냄)
 */
public record Stall(long id, StallKind kind, UUID owner, String group, String world, int x, int y, int z,
                    String name, long rentUntil, int noticeStage, long createdAt) {

    public boolean vacant() {
        return owner == null;
    }

    public boolean ownedBy(UUID player) {
        return owner != null && owner.equals(player);
    }

    public Stall withOwner(UUID newOwner, String newName, long newRentUntil) {
        return new Stall(id, kind, newOwner, group, world, x, y, z, newName, newRentUntil, 0, createdAt);
    }
}
