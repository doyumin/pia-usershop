package pia.usershop.core;

import pia.usershop.core.ShopException.Reason;
import pia.usershop.hook.WalletHook;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * 유저상점 규칙과 거래. Bukkit 에 의존하지 않는다 (아이템은 직렬화한 바이트로 다룬다).
 * <p>
 * 아이템을 플레이어에게 실제로 주고받는 일은 호출하는 쪽(Bukkit 계층)이 한다. 순서는 항상
 * <b>호출 쪽이 인벤토리 자리·아이템 보유를 먼저 확인 → 이 클래스가 돈과 재고를 확정 → 호출 쪽이 아이템을 옮김</b>이다.
 * 재고 숫자가 먼저 바뀌므로 아이템이 두 번 나가지 않는다.
 * 서버 메인 스레드에서만 부른다.
 */
public final class ShopService {

    /** 광장 만료 알림. stage 1 = 하루 전, 2 = 한 시간 전. */
    public record PlotNotice(Stall stall, int stage) {
    }

    public static final String DEFAULT_PLAZA_NAME = "빈 상가";

    private final ShopStore store;
    private final Supplier<ShopRules> rules;
    private final Supplier<WalletHook> wallet;
    private final LongSupplier clock;

    public ShopService(ShopStore store, Supplier<ShopRules> rules, Supplier<WalletHook> wallet, LongSupplier clock) {
        this.store = store;
        this.rules = rules;
        this.wallet = wallet;
        this.clock = clock;
    }

    public ShopStore store() {
        return store;
    }

    public ShopRules rules() {
        return rules.get();
    }

    public WalletHook wallet() {
        return wallet.get();
    }

    public long now() {
        return clock.getAsLong();
    }

    // ================================================================ 노점

    /**
     * 섬 노점을 만든다.
     *
     * @param group 노점 수를 세는 묶음 (섬 ID). null 이면 주인 기준
     * @param limit 이 묶음에 둘 수 있는 섬 노점 수
     */
    public Stall createIslandStall(UUID owner, String group, int limit, String world, int x, int y, int z,
                                   String name) {
        requireNotBanned(owner);
        if (store.stallAt(world, x, y, z).isPresent()) {
            throw new ShopException(Reason.LOCATION_TAKEN);
        }
        if (store.countIslandStalls(owner, group) >= limit) {
            throw new ShopException(Reason.STALL_LIMIT);
        }
        return store.insertStall(StallKind.ISLAND, owner, group, world, x, y, z, name, 0, now());
    }

    /** 관리자: 빈 광장 상가 칸을 만든다. */
    public Stall createPlot(String world, int x, int y, int z) {
        if (store.stallAt(world, x, y, z).isPresent()) {
            throw new ShopException(Reason.LOCATION_TAKEN);
        }
        return store.insertStall(StallKind.PLAZA, null, null, world, x, y, z, DEFAULT_PLAZA_NAME, 0, now());
    }

    public Optional<Stall> stall(long id) {
        return store.stall(id);
    }

    public Optional<Stall> stallAt(String world, int x, int y, int z) {
        return store.stallAt(world, x, y, z);
    }

    public List<Listing> listings(long stallId) {
        return store.listings(stallId);
    }

    /** 주인이 섬 노점을 철거한다. 진열 물건이 없어야 한다. 돌려줄 개설권은 호출 쪽이 준다. */
    public Stall removeOwnStall(UUID actor, long stallId) {
        Stall stall = owned(actor, stallId);
        if (stall.kind() != StallKind.ISLAND) {
            throw new ShopException(Reason.WRONG_KIND);
        }
        if (store.listings(stallId).stream().anyMatch(l -> l.stock() > 0)) {
            throw new ShopException(Reason.STALL_NOT_EMPTY);
        }
        store.deleteStall(stallId);
        return stall;
    }

    /** 관리자 철거: 남은 진열 물건은 주인의 수령함으로 보내고 노점을 지운다. 광장 칸도 지운다. */
    public Stall forceRemove(long stallId, String reason) {
        Stall stall = store.stall(stallId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        store.transaction(() -> {
            moveListingsToMail(stall, reason);
            store.deleteStall(stallId);
            return null;
        });
        return stall;
    }

    public Stall rename(UUID actor, long stallId, String name) {
        Stall stall = owned(actor, stallId);
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty() || clean.length() > 24) {
            throw new ShopException(Reason.INVALID);
        }
        Stall renamed = new Stall(stall.id(), stall.kind(), stall.owner(), stall.group(), stall.world(), stall.x(),
                stall.y(), stall.z(), clean, stall.rentUntil(), stall.noticeStage(), stall.createdAt());
        store.updateStall(renamed);
        return renamed;
    }

    // ================================================================ 진열 (판매자)

    /** 새 칸에 물건을 올린다. 호출 쪽은 성공한 뒤에 판매자에게서 {@code amount} 개를 가져간다. */
    public Listing addListing(UUID actor, long stallId, ListingItem item, long unitPrice, int amount) {
        Stall stall = owned(actor, stallId);
        requireNotBanned(actor);
        checkPrice(unitPrice);
        ShopRules r = rules();
        if (amount <= 0 || amount > r.maxStock()) {
            throw new ShopException(amount <= 0 ? Reason.INVALID : Reason.STOCK_FULL);
        }
        boolean[] used = new boolean[r.listingSlots()];
        for (Listing l : store.listings(stall.id())) {
            if (l.slot() >= 0 && l.slot() < used.length) {
                used[l.slot()] = true;
            }
        }
        for (int slot = 0; slot < used.length; slot++) {
            if (!used[slot]) {
                return store.insertListing(stall.id(), slot, item, unitPrice, amount, now());
            }
        }
        throw new ShopException(Reason.STALL_FULL);
    }

    /**
     * 이미 있는 칸에 재고를 더한다. 최대 재고를 넘는 만큼은 받지 않는다.
     *
     * @return 실제로 받은 개수. 호출 쪽은 이만큼 판매자에게서 가져간다
     */
    public int addStock(UUID actor, long listingId, ListingItem item, int amount) {
        Listing listing = ownedListing(actor, listingId);
        requireNotBanned(actor);
        if (!listing.item().sameItem(item)) {
            throw new ShopException(Reason.DIFFERENT_ITEM);
        }
        int accepted = Math.min(amount, rules().maxStock() - listing.stock());
        if (accepted <= 0) {
            throw new ShopException(Reason.STOCK_FULL);
        }
        store.setStock(listingId, listing.stock() + accepted);
        return accepted;
    }

    public Listing setPrice(UUID actor, long listingId, long unitPrice) {
        Listing listing = ownedListing(actor, listingId);
        checkPrice(unitPrice);
        store.setPrice(listingId, unitPrice);
        return new Listing(listing.id(), listing.stallId(), listing.slot(), listing.item(), unitPrice,
                listing.stock(), listing.createdAt());
    }

    /**
     * 진열 물건을 내린다. 재고가 0 이 되면 칸을 비운다.
     *
     * @param max 호출 쪽 인벤토리에 들어갈 수 있는 최대 개수
     * @return 실제로 내린 개수. 호출 쪽은 이만큼 판매자에게 준다
     */
    public int takeBack(UUID actor, long listingId, int max) {
        Listing listing = ownedListing(actor, listingId);
        int taken = Math.min(Math.max(0, max), listing.stock());
        if (taken == listing.stock()) {
            store.deleteListing(listingId);
        } else if (taken > 0) {
            store.setStock(listingId, listing.stock() - taken);
        }
        return taken;
    }

    // ================================================================ 구매

    /**
     * 산다. 호출 쪽은 먼저 구매자 인벤토리에 {@code amount} 개가 들어갈지 확인하고,
     * 성공하면 {@code listing.item()} 을 {@code amount} 개 준다.
     *
     * @param expectedUnitPrice 구매자가 화면에서 본 개당 가격. 그사이 가격이 바뀌었으면 거절한다
     */
    public Trade purchase(UUID buyer, long listingId, int amount, long expectedUnitPrice) {
        if (amount <= 0) {
            throw new ShopException(Reason.INVALID);
        }
        Listing listing = store.listing(listingId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        Stall stall = store.stall(listing.stallId()).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        if (stall.owner() == null) {
            throw new ShopException(Reason.NOT_FOUND);
        }
        requireNotBanned(buyer);
        if (store.banned(stall.owner())) {
            throw new ShopException(Reason.BANNED);
        }
        if (stall.ownedBy(buyer)) {
            throw new ShopException(Reason.OWN_STALL);
        }
        if (listing.unitPrice() != expectedUnitPrice) {
            throw new ShopException(Reason.PRICE_CHANGED);
        }
        if (listing.stock() < amount) {
            throw new ShopException(Reason.OUT_OF_STOCK);
        }
        long total;
        try {
            total = Math.multiplyExact(listing.unitPrice(), (long) amount);
        } catch (ArithmeticException ex) {
            throw new ShopException(Reason.PRICE_RANGE);
        }
        long fee = rules().feeOf(total);
        WalletHook money = wallet();
        if (!money.withdraw(buyer, total)) {
            throw new ShopException(Reason.NOT_ENOUGH_MONEY);
        }
        Trade trade;
        try {
            trade = store.transaction(() -> {
                store.setStock(listing.id(), listing.stock() - amount);
                return store.insertTrade(now(), stall.owner(), buyer, stall.id(), listing.item(), amount,
                        listing.unitPrice(), total, fee);
            });
        } catch (RuntimeException ex) {
            money.deposit(buyer, total); // 재고가 확정되지 않았으니 돈을 돌려준다
            throw ex;
        }
        money.deposit(stall.owner(), trade.sellerIncome());
        return trade;
    }

    // ================================================================ 광장 상가

    public Stall rentPlot(UUID tenant, long stallId, String name) {
        Stall plot = store.stall(stallId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        if (plot.kind() != StallKind.PLAZA) {
            throw new ShopException(Reason.WRONG_KIND);
        }
        if (!plot.vacant()) {
            throw new ShopException(Reason.PLOT_TAKEN);
        }
        requireNotBanned(tenant);
        if (store.rentedPlots().stream().anyMatch(s -> s.ownedBy(tenant))) {
            throw new ShopException(Reason.ONE_PLOT);
        }
        ShopRules r = rules();
        if (!wallet().withdraw(tenant, r.plazaRent())) {
            throw new ShopException(Reason.NOT_ENOUGH_MONEY);
        }
        Stall rented = plot.withOwner(tenant, name, now() + r.rentMillis());
        store.updateStall(rented);
        return rented;
    }

    public Stall extendPlot(UUID tenant, long stallId) {
        Stall plot = owned(tenant, stallId);
        if (plot.kind() != StallKind.PLAZA) {
            throw new ShopException(Reason.WRONG_KIND);
        }
        ShopRules r = rules();
        long now = now();
        long until = Math.max(plot.rentUntil(), now) + r.rentMillis();
        if (until - now > r.maxRentMillis()) {
            throw new ShopException(Reason.RENT_LIMIT);
        }
        if (!wallet().withdraw(tenant, r.plazaRent())) {
            throw new ShopException(Reason.NOT_ENOUGH_MONEY);
        }
        Stall extended = plot.withOwner(tenant, plot.name(), until);
        store.updateStall(extended);
        return extended;
    }

    /** 관리자·테스트용: 임대 중인 칸의 남은 기간을 정확히 맞춘다. 만료 알림은 처음부터 다시 보낸다. */
    public Stall setRentRemaining(long stallId, long remainingMillis) {
        Stall plot = store.stall(stallId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        if (plot.kind() != StallKind.PLAZA) {
            throw new ShopException(Reason.WRONG_KIND);
        }
        if (plot.vacant()) {
            throw new ShopException(Reason.PLOT_VACANT);
        }
        Stall updated = plot.withOwner(plot.owner(), plot.name(), now() + Math.max(0, remainingMillis));
        store.updateStall(updated);
        return updated;
    }

    /** 기간이 끝난 광장 칸을 비운다. 진열 물건은 세입자 수령함으로. 비운 칸(비우기 전 상태)을 돌려준다. */
    public List<Stall> expirePlots() {
        long now = now();
        List<Stall> expired = new ArrayList<>();
        for (Stall plot : store.rentedPlots()) {
            if (plot.rentUntil() <= now) {
                store.transaction(() -> {
                    moveListingsToMail(plot, "광장 상가 임대 만료");
                    store.updateStall(plot.withOwner(null, DEFAULT_PLAZA_NAME, 0));
                    return null;
                });
                expired.add(plot);
            }
        }
        return expired;
    }

    /** 보낼 만료 알림. 한 번 돌려준 알림은 다시 돌려주지 않는다. */
    public List<PlotNotice> dueNotices() {
        long now = now();
        List<PlotNotice> notices = new ArrayList<>();
        for (Stall plot : store.rentedPlots()) {
            long left = plot.rentUntil() - now;
            if (left <= 0) {
                continue;
            }
            int stage = left <= ShopRules.HOUR ? 2 : left <= ShopRules.DAY ? 1 : 0;
            if (stage > plot.noticeStage()) {
                Stall updated = new Stall(plot.id(), plot.kind(), plot.owner(), plot.group(), plot.world(),
                        plot.x(), plot.y(), plot.z(), plot.name(), plot.rentUntil(), stage, plot.createdAt());
                store.updateStall(updated);
                notices.add(new PlotNotice(updated, stage));
            }
        }
        return notices;
    }

    // ================================================================ 수령함

    public List<MailItem> mail(UUID owner) {
        return store.mail(owner);
    }

    /**
     * 수령함에서 꺼낸다.
     *
     * @param max 호출 쪽 인벤토리에 들어갈 수 있는 최대 개수
     * @return 실제로 꺼낸 개수
     */
    public int takeMail(UUID owner, long mailId, int max) {
        MailItem mail = store.mailItem(mailId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        if (!mail.owner().equals(owner)) {
            throw new ShopException(Reason.NOT_OWNER);
        }
        int taken = Math.min(Math.max(0, max), mail.amount());
        if (taken > 0) {
            store.setMailAmount(mailId, mail.amount() - taken);
        }
        return taken;
    }

    // ================================================================ 검색·기록·정지

    public List<SearchHit> search(SearchQuery query) {
        return store.search(query);
    }

    public Optional<Long> averagePrice(String itemKey, int grade) {
        return store.averagePrice(itemKey, grade, now() - rules().averageWindowMillis());
    }

    public SalesSummary takeUnseenSales(UUID seller) {
        SalesSummary summary = store.unseenSales(seller);
        if (!summary.empty()) {
            store.markSalesSeen(seller);
        }
        return summary;
    }

    public List<Trade> trades(UUID player, int offset, int limit) {
        return store.tradesOf(player, offset, limit);
    }

    public int pruneTrades(long retentionMillis) {
        return store.deleteTradesBefore(now() - retentionMillis);
    }

    public boolean banned(UUID player) {
        return store.banned(player);
    }

    public void ban(UUID player, String reason) {
        store.ban(player, reason, now());
    }

    public boolean unban(UUID player) {
        return store.unban(player);
    }

    // ================================================================ 내부

    private Stall owned(UUID actor, long stallId) {
        Stall stall = store.stall(stallId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        if (!stall.ownedBy(actor)) {
            throw new ShopException(Reason.NOT_OWNER);
        }
        return stall;
    }

    private Listing ownedListing(UUID actor, long listingId) {
        Listing listing = store.listing(listingId).orElseThrow(() -> new ShopException(Reason.NOT_FOUND));
        owned(actor, listing.stallId());
        return listing;
    }

    private void requireNotBanned(UUID player) {
        if (store.banned(player)) {
            throw new ShopException(Reason.BANNED);
        }
    }

    private void checkPrice(long unitPrice) {
        ShopRules r = rules();
        if (unitPrice < r.minPrice() || unitPrice > r.maxPrice()) {
            throw new ShopException(Reason.PRICE_RANGE);
        }
    }

    private void moveListingsToMail(Stall stall, String reason) {
        for (Listing listing : store.listings(stall.id())) {
            if (listing.stock() > 0 && stall.owner() != null) {
                store.insertMail(stall.owner(), listing.item(), listing.stock(), reason, now());
            }
            store.deleteListing(listing.id());
        }
    }
}
