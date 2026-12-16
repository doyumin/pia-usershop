package pia.usershop.stall;

import pia.usershop.core.Stall;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 노점 위치 → 노점 캐시. 보호 이벤트에서 DB 를 거치지 않고 빠르게 찾는다. Bukkit 에 의존하지 않는다. */
final class StallIndex {

    record Key(String world, int x, int y, int z) {
    }

    private final Map<Key, Stall> byLocation = new HashMap<>();
    private final Map<Long, Key> byId = new HashMap<>();

    void put(Stall stall) {
        Key key = new Key(stall.world(), stall.x(), stall.y(), stall.z());
        Key old = byId.put(stall.id(), key);
        if (old != null && !old.equals(key)) {
            byLocation.remove(old);
        }
        byLocation.put(key, stall);
    }

    void remove(Stall stall) {
        Key key = byId.remove(stall.id());
        if (key != null) {
            byLocation.remove(key);
        }
    }

    void clear() {
        byLocation.clear();
        byId.clear();
    }

    Stall at(String world, int x, int y, int z) {
        return byLocation.get(new Key(world, x, y, z));
    }

    Collection<Stall> all() {
        return new ArrayList<>(byLocation.values());
    }

    /** 청크 좌표(블록 좌표 >> 4) 안의 노점. */
    List<Stall> inChunk(String world, int chunkX, int chunkZ) {
        List<Stall> found = new ArrayList<>();
        for (Stall stall : byLocation.values()) {
            if (stall.world().equals(world) && (stall.x() >> 4) == chunkX && (stall.z() >> 4) == chunkZ) {
                found.add(stall);
            }
        }
        return found;
    }
}
