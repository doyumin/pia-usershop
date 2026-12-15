package pia.usershop.core;

/** 검색 결과 한 줄: 진열 물건과 그 노점. */
public record SearchHit(Listing listing, Stall stall) {
}
