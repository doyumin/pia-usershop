package pia.usershop.hook;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * 섬과 잇는 연결 지점. [공용 계약] 섬 플러그인이 구현해서 {@code ServicesManager} 에 등록한다.
 * 등록이 없으면 {@link #DEFAULT} (누구나 어디든) 를 쓴다.
 * <p>
 * 서버 메인 스레드에서 자주 불린다. 빨라야 하고 예외를 던지지 않아야 한다.
 */
public interface StallHook {

    /** 이 자리에 섬 노점을 설치·철거할 수 있는지 (섬장·부섬장 등). */
    default boolean canPlaceStall(Player player, Block block) {
        return true;
    }

    /**
     * 이 자리가 속한 묶음(섬)에 둘 수 있는 섬 노점 수.
     *
     * @param configured config.yml 의 기본값
     */
    default int stallLimit(Player player, Block block, int configured) {
        return configured;
    }

    /** 노점 수를 셀 묶음 (보통 섬 ID). null 이면 설치한 사람 기준으로 센다. */
    default String stallGroup(Block block) {
        return null;
    }

    /** 이 노점까지 갈 수 있는지. false 면 검색에 나오지 않고 이동할 수 없다. */
    default boolean canVisit(Player player, Location stall) {
        return true;
    }

    StallHook DEFAULT = new StallHook() {
    };
}
