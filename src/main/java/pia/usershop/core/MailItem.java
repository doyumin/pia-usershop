package pia.usershop.core;

import java.util.UUID;

/** 수령함에 들어 있는 물건. 임대 만료·관리자 철거로 내려간 진열 물건이 들어온다. */
public record MailItem(long id, UUID owner, ListingItem item, int amount, String reason, long createdAt) {
}
