package pia.usershop.core;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite 저장소. 서버 메인 스레드에서만 쓴다 (연결 하나, 동기).
 * 서버(Purpur)에는 sqlite-jdbc 가 들어 있어 따로 넣지 않는다.
 */
public final class ShopStore implements AutoCloseable {

    private final Connection db;

    /** @param url 예: {@code jdbc:sqlite:plugins/PiaUserShop/shop.db}, 테스트는 {@code jdbc:sqlite::memory:} */
    public ShopStore(String url) {
        try {
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException ignored) {
                // DriverManager 가 직접 찾게 둔다
            }
            db = DriverManager.getConnection(url);
            try (Statement st = db.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
                st.execute("PRAGMA journal_mode = WAL");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS stalls (
                          id INTEGER PRIMARY KEY AUTOINCREMENT,
                          kind TEXT NOT NULL, owner TEXT, grp TEXT,
                          world TEXT NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL,
                          name TEXT NOT NULL, rent_until INTEGER NOT NULL DEFAULT 0,
                          notice_stage INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL,
                          UNIQUE (world, x, y, z))""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS listings (
                          id INTEGER PRIMARY KEY AUTOINCREMENT,
                          stall_id INTEGER NOT NULL REFERENCES stalls(id) ON DELETE CASCADE,
                          slot INTEGER NOT NULL, item BLOB NOT NULL, item_key TEXT NOT NULL,
                          grade INTEGER NOT NULL, category TEXT NOT NULL, name TEXT NOT NULL,
                          unit_price INTEGER NOT NULL, stock INTEGER NOT NULL, created_at INTEGER NOT NULL,
                          UNIQUE (stall_id, slot))""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS mail (
                          id INTEGER PRIMARY KEY AUTOINCREMENT, owner TEXT NOT NULL,
                          item BLOB NOT NULL, item_key TEXT NOT NULL, grade INTEGER NOT NULL,
                          category TEXT NOT NULL, name TEXT NOT NULL,
                          amount INTEGER NOT NULL, reason TEXT NOT NULL, created_at INTEGER NOT NULL)""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS trades (
                          id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER NOT NULL,
                          seller TEXT NOT NULL, buyer TEXT NOT NULL, stall_id INTEGER NOT NULL,
                          item_key TEXT NOT NULL, grade INTEGER NOT NULL, name TEXT NOT NULL,
                          amount INTEGER NOT NULL, unit_price INTEGER NOT NULL, total INTEGER NOT NULL,
                          fee INTEGER NOT NULL, seen INTEGER NOT NULL DEFAULT 0)""");
                st.execute("CREATE INDEX IF NOT EXISTS trades_seller ON trades (seller, seen)");
                st.execute("CREATE INDEX IF NOT EXISTS trades_item ON trades (item_key, grade, time)");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS bans (
                          player TEXT PRIMARY KEY, reason TEXT NOT NULL, time INTEGER NOT NULL)""");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS wallet (
                          player TEXT PRIMARY KEY, balance INTEGER NOT NULL)""");
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("유저상점 저장소를 열 수 없습니다: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void close() {
        try {
            db.close();
        } catch (SQLException ignored) {
            // 종료 중
        }
    }

    // ---------------------------------------------------------------- 트랜잭션

    public interface Work<T> {
        T run() throws SQLException;
    }

    /** 여러 쓰기를 한 번에 확정한다. 중간에 예외가 나면 모두 되돌린다. */
    public <T> T transaction(Work<T> work) {
        try {
            boolean outer = db.getAutoCommit();
            if (!outer) {
                return work.run();
            }
            db.setAutoCommit(false);
            try {
                T result = work.run();
                db.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                db.rollback();
                throw ex;
            } finally {
                db.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ---------------------------------------------------------------- 노점

    public Stall insertStall(StallKind kind, UUID owner, String group, String world, int x, int y, int z,
                             String name, long rentUntil, long now) {
        long id = insert("INSERT INTO stalls (kind, owner, grp, world, x, y, z, name, rent_until, created_at) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?)", kind.name(), str(owner), group, world, x, y, z, name, rentUntil, now);
        return new Stall(id, kind, owner, group, world, x, y, z, name, rentUntil, 0, now);
    }

    public void updateStall(Stall stall) {
        update("UPDATE stalls SET owner=?, grp=?, name=?, rent_until=?, notice_stage=? WHERE id=?",
                str(stall.owner()), stall.group(), stall.name(), stall.rentUntil(), stall.noticeStage(), stall.id());
    }

    public void deleteStall(long id) {
        update("DELETE FROM stalls WHERE id=?", id);
    }

    public Optional<Stall> stall(long id) {
        return one("SELECT * FROM stalls WHERE id=?", ShopStore::stallRow, id);
    }

    public Optional<Stall> stallAt(String world, int x, int y, int z) {
        return one("SELECT * FROM stalls WHERE world=? AND x=? AND y=? AND z=?", ShopStore::stallRow, world, x, y, z);
    }

    /** 청크 (16x16) 안의 노점. */
    public List<Stall> stallsInChunk(String world, int chunkX, int chunkZ) {
        return many("SELECT * FROM stalls WHERE world=? AND x>=? AND x<? AND z>=? AND z<?", ShopStore::stallRow,
                world, chunkX * 16, chunkX * 16 + 16, chunkZ * 16, chunkZ * 16 + 16);
    }

    public List<Stall> stalls() {
        return many("SELECT * FROM stalls ORDER BY id", ShopStore::stallRow);
    }

    public List<Stall> stallsOf(UUID owner) {
        return many("SELECT * FROM stalls WHERE owner=? ORDER BY id", ShopStore::stallRow, owner.toString());
    }

    /** 묶음(group)이 있으면 묶음 기준, 없으면 주인 기준으로 섬 노점 수를 센다. */
    public int countIslandStalls(UUID owner, String group) {
        return group == null
                ? count("SELECT COUNT(*) FROM stalls WHERE kind='ISLAND' AND owner=? AND grp IS NULL", owner.toString())
                : count("SELECT COUNT(*) FROM stalls WHERE kind='ISLAND' AND grp=?", group);
    }

    public List<Stall> rentedPlots() {
        return many("SELECT * FROM stalls WHERE kind='PLAZA' AND owner IS NOT NULL", ShopStore::stallRow);
    }

    // ---------------------------------------------------------------- 진열

    public Listing insertListing(long stallId, int slot, ListingItem item, long unitPrice, int stock, long now) {
        long id = insert("INSERT INTO listings (stall_id, slot, item, item_key, grade, category, name, unit_price, "
                        + "stock, created_at) VALUES (?,?,?,?,?,?,?,?,?,?)", stallId, slot, item.bytes(), item.itemKey(),
                item.grade(), item.category().name(), item.name(), unitPrice, stock, now);
        return new Listing(id, stallId, slot, item, unitPrice, stock, now);
    }

    public void setStock(long listingId, int stock) {
        update("UPDATE listings SET stock=? WHERE id=?", stock, listingId);
    }

    public void setPrice(long listingId, long unitPrice) {
        update("UPDATE listings SET unit_price=? WHERE id=?", unitPrice, listingId);
    }

    public void deleteListing(long listingId) {
        update("DELETE FROM listings WHERE id=?", listingId);
    }

    public Optional<Listing> listing(long id) {
        return one("SELECT * FROM listings WHERE id=?", ShopStore::listingRow, id);
    }

    public List<Listing> listings(long stallId) {
        return many("SELECT * FROM listings WHERE stall_id=? ORDER BY slot", ShopStore::listingRow, stallId);
    }

    public List<SearchHit> search(SearchQuery query) {
        StringBuilder sql = new StringBuilder("SELECT l.*, s.id AS s_id, s.kind AS s_kind, s.owner AS s_owner, "
                + "s.grp AS s_grp, s.world AS s_world, s.x AS s_x, s.y AS s_y, s.z AS s_z, s.name AS s_name, "
                + "s.rent_until AS s_rent_until, s.notice_stage AS s_notice_stage, s.created_at AS s_created_at "
                + "FROM listings l JOIN stalls s ON s.id = l.stall_id WHERE l.stock > 0 AND s.owner IS NOT NULL");
        List<Object> args = new ArrayList<>();
        if (query.text() != null && !query.text().isBlank()) {
            sql.append(" AND (l.name LIKE ? ESCAPE '\\' OR l.item_key LIKE ? ESCAPE '\\')");
            String like = "%" + query.text().strip().replace("\\", "\\\\").replace("%", "\\%")
                    .replace("_", "\\_") + "%";
            args.add(like);
            args.add(like);
        }
        if (query.category() != null) {
            sql.append(" AND l.category=?");
            args.add(query.category().name());
        }
        if (query.grade() != null) {
            sql.append(" AND l.grade=?");
            args.add(query.grade());
        }
        sql.append(switch (query.sort()) {
            case PRICE_ASC -> " ORDER BY l.unit_price ASC, l.id ASC";
            case PRICE_DESC -> " ORDER BY l.unit_price DESC, l.id ASC";
            case NEWEST -> " ORDER BY l.created_at DESC, l.id DESC";
        });
        sql.append(" LIMIT ? OFFSET ?");
        args.add(query.limit());
        args.add(query.offset());
        return many(sql.toString(), rs -> new SearchHit(listingRow(rs), new Stall(rs.getLong("s_id"),
                StallKind.valueOf(rs.getString("s_kind")), uuid(rs.getString("s_owner")), rs.getString("s_grp"),
                rs.getString("s_world"), rs.getInt("s_x"), rs.getInt("s_y"), rs.getInt("s_z"),
                rs.getString("s_name"), rs.getLong("s_rent_until"), rs.getInt("s_notice_stage"),
                rs.getLong("s_created_at"))), args.toArray());
    }

    // ---------------------------------------------------------------- 수령함

    public MailItem insertMail(UUID owner, ListingItem item, int amount, String reason, long now) {
        long id = insert("INSERT INTO mail (owner, item, item_key, grade, category, name, amount, reason, created_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)", owner.toString(), item.bytes(), item.itemKey(), item.grade(),
                item.category().name(), item.name(), amount, reason, now);
        return new MailItem(id, owner, item, amount, reason, now);
    }

    public List<MailItem> mail(UUID owner) {
        return many("SELECT * FROM mail WHERE owner=? ORDER BY id", ShopStore::mailRow, owner.toString());
    }

    public Optional<MailItem> mailItem(long id) {
        return one("SELECT * FROM mail WHERE id=?", ShopStore::mailRow, id);
    }

    public void setMailAmount(long id, int amount) {
        if (amount <= 0) {
            update("DELETE FROM mail WHERE id=?", id);
        } else {
            update("UPDATE mail SET amount=? WHERE id=?", amount, id);
        }
    }

    public int mailCount(UUID owner) {
        return count("SELECT COUNT(*) FROM mail WHERE owner=?", owner.toString());
    }

    // ---------------------------------------------------------------- 거래 기록

    public Trade insertTrade(long time, UUID seller, UUID buyer, long stallId, ListingItem item, int amount,
                             long unitPrice, long total, long fee) {
        long id = insert("INSERT INTO trades (time, seller, buyer, stall_id, item_key, grade, name, amount, "
                        + "unit_price, total, fee) VALUES (?,?,?,?,?,?,?,?,?,?,?)", time, seller.toString(),
                buyer.toString(), stallId, item.itemKey(), item.grade(), item.name(), amount, unitPrice, total, fee);
        return new Trade(id, time, seller, buyer, stallId, item.itemKey(), item.grade(), item.name(), amount,
                unitPrice, total, fee);
    }

    /** 판매자나 구매자로 참여한 거래, 최신순. */
    public List<Trade> tradesOf(UUID player, int offset, int limit) {
        return many("SELECT * FROM trades WHERE seller=? OR buyer=? ORDER BY time DESC, id DESC LIMIT ? OFFSET ?",
                ShopStore::tradeRow, player.toString(), player.toString(), limit, offset);
    }

    public List<Trade> recentTrades(int offset, int limit) {
        return many("SELECT * FROM trades ORDER BY time DESC, id DESC LIMIT ? OFFSET ?", ShopStore::tradeRow,
                limit, offset);
    }

    /** 기간 안의 평균 거래가 (개당). 거래가 없으면 빈 값. */
    public Optional<Long> averagePrice(String itemKey, int grade, long since) {
        return one("SELECT SUM(total) AS t, SUM(amount) AS a FROM trades WHERE item_key=? AND grade=? AND time>=?",
                rs -> {
                    long amount = rs.getLong("a");
                    return amount == 0 ? null : rs.getLong("t") / amount;
                }, itemKey, grade, since);
    }

    public SalesSummary unseenSales(UUID seller) {
        return one("SELECT COUNT(*) AS n, COALESCE(SUM(amount),0) AS a, COALESCE(SUM(total - fee),0) AS i "
                        + "FROM trades WHERE seller=? AND seen=0",
                rs -> new SalesSummary(rs.getInt("n"), rs.getInt("a"), rs.getLong("i")), seller.toString())
                .orElse(new SalesSummary(0, 0, 0));
    }

    public void markSalesSeen(UUID seller) {
        update("UPDATE trades SET seen=1 WHERE seller=? AND seen=0", seller.toString());
    }

    public int deleteTradesBefore(long time) {
        return update("DELETE FROM trades WHERE time<?", time);
    }

    // ---------------------------------------------------------------- 거래 정지

    public void ban(UUID player, String reason, long now) {
        update("INSERT OR REPLACE INTO bans (player, reason, time) VALUES (?,?,?)", player.toString(), reason, now);
    }

    public boolean unban(UUID player) {
        return update("DELETE FROM bans WHERE player=?", player.toString()) > 0;
    }

    public boolean banned(UUID player) {
        return count("SELECT COUNT(*) FROM bans WHERE player=?", player.toString()) > 0;
    }

    // ---------------------------------------------------------------- 내장 테스트 지갑

    public long balance(UUID player) {
        return one("SELECT balance FROM wallet WHERE player=?", rs -> rs.getLong(1), player.toString()).orElse(0L);
    }

    public void setBalance(UUID player, long balance) {
        update("INSERT OR REPLACE INTO wallet (player, balance) VALUES (?,?)", player.toString(), balance);
    }

    // ---------------------------------------------------------------- 행 읽기

    private static Stall stallRow(ResultSet rs) throws SQLException {
        return new Stall(rs.getLong("id"), StallKind.valueOf(rs.getString("kind")), uuid(rs.getString("owner")),
                rs.getString("grp"), rs.getString("world"), rs.getInt("x"), rs.getInt("y"), rs.getInt("z"),
                rs.getString("name"), rs.getLong("rent_until"), rs.getInt("notice_stage"), rs.getLong("created_at"));
    }

    private static ListingItem itemRow(ResultSet rs) throws SQLException {
        return new ListingItem(rs.getBytes("item"), rs.getString("item_key"), rs.getInt("grade"),
                Category.parse(rs.getString("category")), rs.getString("name"));
    }

    private static Listing listingRow(ResultSet rs) throws SQLException {
        return new Listing(rs.getLong("id"), rs.getLong("stall_id"), rs.getInt("slot"), itemRow(rs),
                rs.getLong("unit_price"), rs.getInt("stock"), rs.getLong("created_at"));
    }

    private static MailItem mailRow(ResultSet rs) throws SQLException {
        return new MailItem(rs.getLong("id"), uuid(rs.getString("owner")), itemRow(rs), rs.getInt("amount"),
                rs.getString("reason"), rs.getLong("created_at"));
    }

    private static Trade tradeRow(ResultSet rs) throws SQLException {
        return new Trade(rs.getLong("id"), rs.getLong("time"), uuid(rs.getString("seller")),
                uuid(rs.getString("buyer")), rs.getLong("stall_id"), rs.getString("item_key"), rs.getInt("grade"),
                rs.getString("name"), rs.getInt("amount"), rs.getLong("unit_price"), rs.getLong("total"),
                rs.getLong("fee"));
    }

    // ---------------------------------------------------------------- JDBC 도우미

    private interface Row<T> {
        T read(ResultSet rs) throws SQLException;
    }

    private PreparedStatement prepare(String sql, Object[] args, boolean keys) throws SQLException {
        PreparedStatement ps = keys ? db.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS) : db.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg == null) {
                ps.setNull(i + 1, Types.NULL);
            } else if (arg instanceof byte[] bytes) {
                ps.setBytes(i + 1, bytes);
            } else {
                ps.setObject(i + 1, arg);
            }
        }
        return ps;
    }

    private long insert(String sql, Object... args) {
        try (PreparedStatement ps = prepare(sql, args, true)) {
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException ex) {
            throw failure(ex);
        }
    }

    private int update(String sql, Object... args) {
        try (PreparedStatement ps = prepare(sql, args, false)) {
            return ps.executeUpdate();
        } catch (SQLException ex) {
            throw failure(ex);
        }
    }

    private <T> Optional<T> one(String sql, Row<T> row, Object... args) {
        try (PreparedStatement ps = prepare(sql, args, false); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.ofNullable(row.read(rs)) : Optional.empty();
        } catch (SQLException ex) {
            throw failure(ex);
        }
    }

    private <T> List<T> many(String sql, Row<T> row, Object... args) {
        try (PreparedStatement ps = prepare(sql, args, false); ResultSet rs = ps.executeQuery()) {
            List<T> list = new ArrayList<>();
            while (rs.next()) {
                list.add(row.read(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw failure(ex);
        }
    }

    private int count(String sql, Object... args) {
        return one(sql, rs -> rs.getInt(1), args).orElse(0);
    }

    private static RuntimeException failure(SQLException ex) {
        if (ex.getErrorCode() == 19 || String.valueOf(ex.getMessage()).contains("UNIQUE")) {
            return new ShopException(ShopException.Reason.LOCATION_TAKEN);
        }
        return new IllegalStateException("유저상점 저장소 오류: " + ex.getMessage(), ex);
    }

    private static String str(UUID id) {
        return id == null ? null : id.toString();
    }

    private static UUID uuid(String text) {
        return text == null ? null : UUID.fromString(text);
    }
}
