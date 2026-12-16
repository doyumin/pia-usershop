package pia.usershop.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pia.usershop.core.ShopException.Reason;
import pia.usershop.hook.BuiltinWallet;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ShopServiceTest {

    private static final UUID SELLER = UUID.randomUUID();
    private static final UUID BUYER = UUID.randomUUID();
    private static final ListingItem SOUP = item("food:tomato_soup", 3, Category.FOOD, "토마토 수프", 1);
    private static final ListingItem STONE = item("minecraft:stone", 1, Category.BLOCK, "돌", 2);

    private ShopStore store;
    private BuiltinWallet wallet;
    private ShopService service;
    private final AtomicLong clock = new AtomicLong(1_000_000_000_000L);

    @BeforeEach
    void setUp() {
        store = new ShopStore("jdbc:sqlite::memory:");
        wallet = new BuiltinWallet(store);
        service = new ShopService(store, ShopRules::defaults, () -> wallet, clock::get);
    }

    @AfterEach
    void tearDown() {
        store.close();
    }

    private static ListingItem item(String key, int grade, Category category, String name, int seed) {
        return new ListingItem(new byte[]{(byte) seed, 1, 2, 3}, key, grade, category, name);
    }

    private Stall islandStall(UUID owner) {
        return service.createIslandStall(owner, null, 2, "world", (int) (Math.random() * 100000), 64, 0, "가게");
    }

    // ---------------------------------------------------------------- 노점

    @Test
    void islandStallLimitCountsByOwnerOrGroup() {
        service.createIslandStall(SELLER, null, 2, "world", 0, 64, 0, "a");
        service.createIslandStall(SELLER, null, 2, "world", 1, 64, 0, "b");
        var ex = assertThrows(ShopException.class,
                () -> service.createIslandStall(SELLER, null, 2, "world", 2, 64, 0, "c"));
        assertEquals(Reason.STALL_LIMIT, ex.reason());

        // 섬(group) 기준이면 섬원 누가 설치해도 섬 하나로 센다
        service.createIslandStall(BUYER, "island-1", 1, "world", 3, 64, 0, "d");
        var ex2 = assertThrows(ShopException.class,
                () -> service.createIslandStall(SELLER, "island-1", 1, "world", 4, 64, 0, "e"));
        assertEquals(Reason.STALL_LIMIT, ex2.reason());
    }

    @Test
    void cannotPlaceTwoStallsOnOneBlock() {
        service.createIslandStall(SELLER, null, 5, "world", 0, 64, 0, "a");
        var ex = assertThrows(ShopException.class, () -> service.createPlot("world", 0, 64, 0));
        assertEquals(Reason.LOCATION_TAKEN, ex.reason());
    }

    @Test
    void ownerCanRemoveOnlyEmptyIslandStall() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 100, 5);
        assertEquals(Reason.NOT_OWNER,
                assertThrows(ShopException.class, () -> service.removeOwnStall(BUYER, stall.id())).reason());
        assertEquals(Reason.STALL_NOT_EMPTY,
                assertThrows(ShopException.class, () -> service.removeOwnStall(SELLER, stall.id())).reason());
        assertEquals(5, service.takeBack(SELLER, listing.id(), 64));
        service.removeOwnStall(SELLER, stall.id());
        assertTrue(service.stall(stall.id()).isEmpty());
    }

    @Test
    void forceRemoveSendsStockToMailbox() {
        Stall stall = islandStall(SELLER);
        service.addListing(SELLER, stall.id(), SOUP, 100, 5);
        service.addListing(SELLER, stall.id(), STONE, 1, 64);
        service.forceRemove(stall.id(), "관리자 철거");
        List<MailItem> mail = service.mail(SELLER);
        assertEquals(2, mail.size());
        assertEquals(5, mail.get(0).amount());
        assertEquals("관리자 철거", mail.get(0).reason());
        assertTrue(service.stall(stall.id()).isEmpty());
        assertTrue(store.listings(stall.id()).isEmpty());
    }

    // ---------------------------------------------------------------- 진열

    @Test
    void listingsFillSlotsInOrderAndStopWhenFull() {
        Stall stall = islandStall(SELLER);
        for (int i = 0; i < 9; i++) {
            assertEquals(i, service.addListing(SELLER, stall.id(), SOUP, 100, 1).slot());
        }
        assertEquals(Reason.STALL_FULL,
                assertThrows(ShopException.class, () -> service.addListing(SELLER, stall.id(), SOUP, 100, 1)).reason());
    }

    @Test
    void priceMustBeInRange() {
        Stall stall = islandStall(SELLER);
        assertEquals(Reason.PRICE_RANGE,
                assertThrows(ShopException.class, () -> service.addListing(SELLER, stall.id(), SOUP, 0, 1)).reason());
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 10, 1);
        assertEquals(Reason.PRICE_RANGE, assertThrows(ShopException.class,
                () -> service.setPrice(SELLER, listing.id(), 1_000_000_001L)).reason());
        assertEquals(500, service.setPrice(SELLER, listing.id(), 500).unitPrice());
    }

    @Test
    void addStockStopsAtMaxStockAndRejectsOtherItems() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 10, 1700);
        assertEquals(28, service.addStock(SELLER, listing.id(), SOUP, 64));
        assertEquals(Reason.STOCK_FULL,
                assertThrows(ShopException.class, () -> service.addStock(SELLER, listing.id(), SOUP, 1)).reason());
        assertEquals(Reason.DIFFERENT_ITEM,
                assertThrows(ShopException.class, () -> service.addStock(SELLER, listing.id(), STONE, 1)).reason());
    }

    @Test
    void takeBackPartialKeepsListing() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 10, 100);
        assertEquals(64, service.takeBack(SELLER, listing.id(), 64));
        assertEquals(36, store.listing(listing.id()).orElseThrow().stock());
        assertEquals(36, service.takeBack(SELLER, listing.id(), 64));
        assertTrue(store.listing(listing.id()).isEmpty());
    }

    // ---------------------------------------------------------------- 구매

    @Test
    void purchaseMovesMoneyStockAndTakesFee() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 200, 10);
        wallet.set(BUYER, 1000);

        Trade trade = service.purchase(BUYER, listing.id(), 3, 200);

        assertEquals(600, trade.total());
        assertEquals(30, trade.fee());
        assertEquals(400, wallet.balance(BUYER));
        assertEquals(570, wallet.balance(SELLER));
        assertEquals(7, store.listing(listing.id()).orElseThrow().stock());
        assertEquals(1, service.trades(BUYER, 0, 10).size());
    }

    @Test
    void purchaseFailsWithoutTouchingAnythingWhenMoneyIsShort() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 200, 10);
        wallet.set(BUYER, 399);
        assertEquals(Reason.NOT_ENOUGH_MONEY,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 2, 200)).reason());
        assertEquals(399, wallet.balance(BUYER));
        assertEquals(10, store.listing(listing.id()).orElseThrow().stock());
        assertTrue(service.trades(BUYER, 0, 10).isEmpty());
    }

    @Test
    void purchaseChecks() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 200, 2);
        wallet.set(BUYER, 100_000);
        wallet.set(SELLER, 100_000);
        assertEquals(Reason.OWN_STALL,
                assertThrows(ShopException.class, () -> service.purchase(SELLER, listing.id(), 1, 200)).reason());
        assertEquals(Reason.PRICE_CHANGED,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 1, 199)).reason());
        assertEquals(Reason.OUT_OF_STOCK,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 3, 200)).reason());
        service.ban(BUYER, "test");
        assertEquals(Reason.BANNED,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 1, 200)).reason());
        service.unban(BUYER);
        service.ban(SELLER, "test");
        assertEquals(Reason.BANNED,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 1, 200)).reason());
        assertEquals(100_000, wallet.balance(BUYER));
    }

    @Test
    void soldOutListingStaysButIsHiddenFromSearch() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 200, 1);
        wallet.set(BUYER, 1000);
        service.purchase(BUYER, listing.id(), 1, 200);
        assertEquals(0, store.listing(listing.id()).orElseThrow().stock());
        assertTrue(service.search(SearchQuery.all()).isEmpty());
        assertEquals(Reason.OUT_OF_STOCK,
                assertThrows(ShopException.class, () -> service.purchase(BUYER, listing.id(), 1, 200)).reason());
    }

    @Test
    void unseenSalesAreSummarizedOnce() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 100, 10);
        wallet.set(BUYER, 10_000);
        service.purchase(BUYER, listing.id(), 2, 100);
        service.purchase(BUYER, listing.id(), 3, 100);
        SalesSummary summary = service.takeUnseenSales(SELLER);
        assertEquals(2, summary.trades());
        assertEquals(5, summary.items());
        assertEquals(475, summary.income());
        assertTrue(service.takeUnseenSales(SELLER).empty());
    }

    // ---------------------------------------------------------------- 검색·시세

    @Test
    void searchFiltersAndSorts() {
        Stall a = islandStall(SELLER);
        service.addListing(SELLER, a.id(), SOUP, 300, 1);
        service.addListing(SELLER, a.id(), STONE, 5, 64);
        service.addListing(SELLER, a.id(), item("food:salad", 5, Category.FOOD, "샐러드", 3), 100, 1);

        List<SearchHit> food = service.search(new SearchQuery(null, Category.FOOD, null,
                SearchQuery.Sort.PRICE_ASC, 0, 45));
        assertEquals(List.of("샐러드", "토마토 수프"), food.stream().map(h -> h.listing().item().name()).toList());

        List<SearchHit> desc = service.search(new SearchQuery(null, null, null, SearchQuery.Sort.PRICE_DESC, 0, 45));
        assertEquals(300, desc.getFirst().listing().unitPrice());

        assertEquals(1, service.search(new SearchQuery("수프", null, null, SearchQuery.Sort.PRICE_ASC, 0, 45)).size());
        assertEquals(1, service.search(new SearchQuery(null, null, 5, SearchQuery.Sort.PRICE_ASC, 0, 45)).size());
        assertEquals(1, service.search(new SearchQuery("stone", null, null, SearchQuery.Sort.PRICE_ASC, 0, 45)).size());
        assertEquals(0, service.search(new SearchQuery("%", null, null, SearchQuery.Sort.PRICE_ASC, 0, 45)).size());
        assertEquals(1, service.search(new SearchQuery(null, null, null, SearchQuery.Sort.PRICE_ASC, 2, 45)).size());
    }

    @Test
    void averagePriceUsesRecentTradesOnly() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 100, 100);
        wallet.set(BUYER, 1_000_000);
        service.purchase(BUYER, listing.id(), 1, 100);
        clock.addAndGet(8 * ShopRules.DAY);
        service.setPrice(SELLER, listing.id(), 200);
        service.purchase(BUYER, listing.id(), 3, 200);
        assertEquals(200, service.averagePrice("food:tomato_soup", 3).orElseThrow());
        assertTrue(service.averagePrice("food:tomato_soup", 4).isEmpty());
    }

    // ---------------------------------------------------------------- 광장 상가

    @Test
    void rentExtendAndLimit() {
        Stall plot = service.createPlot("world", 10, 64, 10);
        Stall other = service.createPlot("world", 12, 64, 10);
        wallet.set(SELLER, 100_000);

        Stall rented = service.rentPlot(SELLER, plot.id(), "수프 가게");
        assertEquals(SELLER, rented.owner());
        assertEquals(clock.get() + 7 * ShopRules.DAY, rented.rentUntil());
        assertEquals(90_000, wallet.balance(SELLER));

        assertEquals(Reason.PLOT_TAKEN,
                assertThrows(ShopException.class, () -> service.rentPlot(BUYER, plot.id(), "x")).reason());
        assertEquals(Reason.ONE_PLOT,
                assertThrows(ShopException.class, () -> service.rentPlot(SELLER, other.id(), "x")).reason());

        // 바로 연장하면 남은 기간이 14일이 되고, 한 번 더는 안 된다
        assertEquals(clock.get() + 14 * ShopRules.DAY, service.extendPlot(SELLER, plot.id()).rentUntil());
        assertEquals(Reason.RENT_LIMIT,
                assertThrows(ShopException.class, () -> service.extendPlot(SELLER, plot.id())).reason());
        assertEquals(80_000, wallet.balance(SELLER));

        // 사흘 지나면 다시 연장할 수 있지만 14일을 넘기지 못한다
        clock.addAndGet(3 * ShopRules.DAY);
        assertEquals(Reason.RENT_LIMIT,
                assertThrows(ShopException.class, () -> service.extendPlot(SELLER, plot.id())).reason());
        clock.addAndGet(5 * ShopRules.DAY);
        service.extendPlot(SELLER, plot.id());
    }

    @Test
    void rentNeedsMoney() {
        Stall plot = service.createPlot("world", 10, 64, 10);
        wallet.set(SELLER, 9_999);
        assertEquals(Reason.NOT_ENOUGH_MONEY,
                assertThrows(ShopException.class, () -> service.rentPlot(SELLER, plot.id(), "x")).reason());
        assertTrue(service.stall(plot.id()).orElseThrow().vacant());
    }

    @Test
    void expiryNoticesThenVacatesToMailbox() {
        Stall plot = service.createPlot("world", 10, 64, 10);
        wallet.set(SELLER, 100_000);
        service.rentPlot(SELLER, plot.id(), "가게");
        service.addListing(SELLER, plot.id(), SOUP, 100, 4);

        assertTrue(service.dueNotices().isEmpty());
        clock.addAndGet(6 * ShopRules.DAY + ShopRules.HOUR);
        assertEquals(1, service.dueNotices().getFirst().stage());
        assertTrue(service.dueNotices().isEmpty());
        clock.addAndGet(23 * ShopRules.HOUR - 30 * 60 * 1000);
        assertEquals(2, service.dueNotices().getFirst().stage());
        assertTrue(service.expirePlots().isEmpty());

        clock.addAndGet(31 * 60 * 1000);
        List<Stall> expired = service.expirePlots();
        assertEquals(1, expired.size());
        assertEquals(SELLER, expired.getFirst().owner());
        Stall vacant = service.stall(plot.id()).orElseThrow();
        assertTrue(vacant.vacant());
        assertEquals(ShopService.DEFAULT_PLAZA_NAME, vacant.name());
        assertTrue(store.listings(plot.id()).isEmpty());
        assertEquals(4, service.mail(SELLER).getFirst().amount());

        // 빈 칸은 다른 사람이 빌릴 수 있다
        wallet.set(BUYER, 10_000);
        service.rentPlot(BUYER, plot.id(), "새 가게");
    }

    @Test
    void vacantPlotsAreNotSearchable() {
        Stall plot = service.createPlot("world", 10, 64, 10);
        wallet.set(SELLER, 100_000);
        service.rentPlot(SELLER, plot.id(), "가게");
        service.addListing(SELLER, plot.id(), SOUP, 100, 4);
        assertEquals(1, service.search(SearchQuery.all()).size());
        clock.addAndGet(8 * ShopRules.DAY);
        service.expirePlots();
        assertTrue(service.search(SearchQuery.all()).isEmpty());
    }

    @Test
    void adminCanShortenRentForTesting() {
        Stall plot = service.createPlot("world", 10, 64, 10);
        assertEquals(Reason.PLOT_VACANT,
                assertThrows(ShopException.class, () -> service.setRentRemaining(plot.id(), 0)).reason());
        wallet.set(SELLER, 100_000);
        service.rentPlot(SELLER, plot.id(), "가게");
        service.setRentRemaining(plot.id(), 30 * 60 * 1000);
        assertEquals(2, service.dueNotices().getFirst().stage());
        service.setRentRemaining(plot.id(), 0);
        assertEquals(1, service.expirePlots().size());
    }

    // ---------------------------------------------------------------- 수령함

    @Test
    void takeMailPartially() {
        Stall stall = islandStall(SELLER);
        service.addListing(SELLER, stall.id(), STONE, 1, 100);
        service.forceRemove(stall.id(), "관리자 철거");
        MailItem mail = service.mail(SELLER).getFirst();
        assertEquals(Reason.NOT_OWNER,
                assertThrows(ShopException.class, () -> service.takeMail(BUYER, mail.id(), 64)).reason());
        assertEquals(64, service.takeMail(SELLER, mail.id(), 64));
        assertEquals(36, service.mail(SELLER).getFirst().amount());
        assertEquals(36, service.takeMail(SELLER, mail.id(), 64));
        assertTrue(service.mail(SELLER).isEmpty());
    }

    @Test
    void oldTradesArePruned() {
        Stall stall = islandStall(SELLER);
        Listing listing = service.addListing(SELLER, stall.id(), SOUP, 100, 10);
        wallet.set(BUYER, 10_000);
        service.purchase(BUYER, listing.id(), 1, 100);
        clock.addAndGet(91 * ShopRules.DAY);
        service.purchase(BUYER, listing.id(), 1, 100);
        assertEquals(1, service.pruneTrades(90 * ShopRules.DAY));
        assertEquals(1, service.trades(BUYER, 0, 10).size());
    }
}
