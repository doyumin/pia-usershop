package pia.usershop.core;

/** 노점 한 칸에 진열한 물건. 칸 하나 = 아이템 한 종류 + 개당 가격 + 재고. */
public record Listing(long id, long stallId, int slot, ListingItem item, long unitPrice, int stock, long createdAt) {
}
