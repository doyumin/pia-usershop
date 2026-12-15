package pia.usershop.stall;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.Stall;

/**
 * 노점 블록과 노점 화면. (구현 예정 — 아래 공개 메서드는 다른 모듈이 쓰는 약속이다.)
 */
public final class StallModule implements ShopModule {

    private final UserShopPlugin plugin;

    public StallModule(UserShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
    }

    /** 노점 정보(이름·주인·임대 상태)가 바뀐 뒤 블록과 이름표를 다시 그린다. */
    public void refresh(Stall stall) {
    }

    /** 노점이 저장소에서 지워진 뒤 블록과 이름표를 없앤다. */
    public void removed(Stall stall) {
    }

    /** 노점 화면을 연다. 주인이면 관리 화면, 아니면 구매 화면, 빈 광장 칸이면 임대 안내. */
    public void open(Player player, Stall stall) {
    }

    /** 검색 화면의 ‘이동’ 이 데려갈 위치 (노점 앞, 노점을 바라봄). 월드가 없으면 null. */
    public Location visitLocation(Stall stall) {
        return null;
    }
}
