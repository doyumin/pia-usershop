# 유저상점 연동 가이드

유저상점을 가져가서 섬·경제·NPC 상점 등과 연결하는 분을 위한 문서다.
유저상점은 연결이 없어도 혼자 돌아간다. 연결 지점을 구현해서 등록하면 그 구현을 쓴다.

## 1. 준비

1. `plugin.yml` 에 `depend: [PiaUserShop]` (유저상점이 없어도 켜져야 하면 `softdepend`).
2. 컴파일 의존성: 이 저장소에서 `./gradlew jar` 로 만든 jar 를 `compileOnly(files("libs/pia-usershop-0.1.0-SNAPSHOT.jar"))` 로 넣는다. 내 jar 안에 넣지(shade) 않는다.
3. 등록은 `onEnable` 에서 Bukkit `ServicesManager` 로 한다. 유저상점은 부를 때마다 등록된 구현을 찾으므로 켜지는 순서는 상관없다.

구현은 서버 메인 스레드에서 자주 불린다. 빨라야 하고 예외를 던지지 않아야 한다.

## 2. 섬: `pia.usershop.hook.StallHook`

모든 메서드에 기본 구현이 있으므로 필요한 것만 덮어쓴다.

| 메서드 | 뜻 | 기본값 |
|---|---|---|
| `canPlaceStall(Player, Block)` | 이 자리에 섬 노점을 설치·철거할 수 있는지 (섬장·부섬장 등) | true |
| `stallLimit(Player, Block, int configured)` | 이 섬에 둘 수 있는 섬 노점 수 (섬 업그레이드 등) | config 의 `stall.island-limit` (2) |
| `stallGroup(Block)` | 노점 수를 셀 묶음, 보통 섬 ID. null 이면 설치한 사람 기준 | null |
| `canVisit(Player, Location)` | 이 노점까지 갈 수 있는지. false 면 검색에 나오지 않고 이동 버튼도 막힌다 | true |

```java
getServer().getServicesManager().register(StallHook.class, new StallHook() {
    @Override
    public boolean canPlaceStall(Player player, Block block) {
        Island island = islands.at(block.getLocation());
        return island != null && island.isLeaderOrSubLeader(player.getUniqueId());
    }

    @Override
    public String stallGroup(Block block) {
        Island island = islands.at(block.getLocation());
        return island == null ? null : island.id().toString();
    }

    @Override
    public boolean canVisit(Player player, Location stall) {
        Island island = islands.at(stall);
        return island == null || island.isPublic() || island.isMember(player.getUniqueId());
    }
}, this, ServicePriority.Normal);
```

광장 상가 칸(관리자가 만든 칸)은 `canPlaceStall`·`stallLimit` 을 묻지 않는다. `canVisit` 은 묻는다.

## 3. 경제: `pia.usershop.hook.WalletHook`

등록이 없으면 유저상점 저장소의 **내장 테스트 지갑**을 쓴다 (`/ushop admin money ...` 로 돈 지급). 등록하면 관리자 돈 명령어는 꺼진다.

| 메서드 | 뜻 |
|---|---|
| `balance(UUID)` | 잔액 |
| `withdraw(UUID, long)` | 출금. 잔액이 모자라면 아무것도 하지 않고 false |
| `deposit(UUID, long)` | 입금. 접속하지 않은 플레이어에게도 들어가야 한다 |
| `format(long)` | 금액 표시. 기본 `"1,000원"` |

금액은 0 이상의 정수(long)다. Vault 를 쓰면 이렇게 넘기면 된다.

```java
Economy economy = getServer().getServicesManager().load(Economy.class);
getServer().getServicesManager().register(WalletHook.class, new WalletHook() {
    public long balance(UUID id) { return (long) Math.floor(economy.getBalance(Bukkit.getOfflinePlayer(id))); }
    public boolean withdraw(UUID id, long amount) {
        return economy.withdrawPlayer(Bukkit.getOfflinePlayer(id), amount).transactionSuccess();
    }
    public void deposit(UUID id, long amount) { economy.depositPlayer(Bukkit.getOfflinePlayer(id), amount); }
    public String format(long amount) { return economy.format(amount); }
}, this, ServicePriority.Normal);
```

돈이 빠지는 곳: 구매(구매자), 광장 임대·연장(세입자). 들어가는 곳: 판매(판매자, 수수료를 뺀 금액). 수수료와 임대료는 어디에도 입금하지 않는다 (화폐 회수).

## 4. 이벤트

| 이벤트 | 언제 | 취소 | 내용 |
|---|---|---|---|
| `pia.usershop.api.StallCreateEvent` | 섬 노점 설치, 광장 칸 임대 직전 | 가능 | `player()`, `block()`, `kind()` (`ISLAND`, `PLAZA`) |
| `pia.usershop.api.UserShopPurchaseEvent` | 구매가 끝난 뒤 | 불가 | `buyer()`, `sellerId()`, `item()` (개수 포함 사본), `trade()` (개수, 개당 가격, 합계, 수수료) |

퀘스트 예시: "다른 플레이어에게 요리 5개 팔기" 는 `UserShopPurchaseEvent` 에서 `trade().itemKey()` 가 `food:` 로 시작하는지 보고 `sellerId()` 에게 진행도를 준다.

## 5. NPC 상점: 노점 개설권

개설권은 아이템 PDC `pia:item_id = shop:stall_permit` 으로 알아본다. NPC 상점에서 팔 때는 유저상점이 만든 아이템을 그대로 쓰는 게 안전하다.

```java
UserShopPlugin shop = (UserShopPlugin) Bukkit.getPluginManager().getPlugin("PiaUserShop");
ItemStack permit = shop.items().permit(shop.settings().permitMaterial(), 1);
```

## 6. 아이템 형식

요리 플러그인과 같은 `pia:item_id`(STRING), `pia:grade`(INTEGER 1~5)를 읽는다. 검색 분류는 ID 앞부분으로 나눈다: `food:*` → 요리, `farm:*` → 농작물. 새 분류가 생기면 `core/Category` 에 추가한다.
