package pia.usershop;

/** 플러그인 안의 기능 묶음. {@link UserShopPlugin} 이 켜고 끈다. */
public interface ShopModule {
    void enable();

    default void disable() {
    }

    /** config.yml 을 다시 읽은 뒤 불린다. */
    default void reload() {
    }
}
