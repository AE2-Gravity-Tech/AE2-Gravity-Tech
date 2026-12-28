# 引力科技：多版本專案（骨架）

一個資料夾編出 Minecraft 1.7.10 到 26.4 的所有版本。目標是**每一版都有完整的模組**，而且**內容只寫一份**。

目前只有骨架：每版都是「引擎＋一個最小的模組」。正式內容仍在 `../1.20.1` 和 `../1.21.1`，這裡只讀不寫。

## 分層

箭頭是「依賴」。只有最底下的 bridge 知道 Minecraft、AE2 和其他模組的版本。

```text
gvt ──> plugins ──> twinstar-core / multiblock ──> twinstar-api ──> corelib ──> bridge
```

| 位置 | 放什麼 | 寫幾份 |
|---|---|---|
| `shared/bridge/` | 中立型別（`Key`、`Pos`…）、各版要實作的介面和共用的判斷邏輯（`port/`） | 一份 |
| `shared/corelib/`、`twinstar-api/`、`twinstar-core/`、`multiblock/` | 基礎設施、引擎、多方塊 | 一份 |
| `shared/twinstar/` | 引擎在 ME 網路上的服務：收樣板、規劃、開工、存檔 | 一份 |
| `shared/gvt/` | 引力科技的內容：機器、配方、畫面、特效 | 一份 |
| `bridge/modern/` | 把中立介面接到 1.20.1、1.21.1、26.x | 新版一份 |
| `bridge/legacy/` | 把中立介面接到 1.7.10、1.12.2 | 舊版一份 |

`plugins` 還沒建。

## 規則

- 跟版本有關的東西，不論是 Minecraft、AE2 還是其他模組，都由 bridge 包裝。
- `shared/` 編譯時看不到 Minecraft 和任何模組，寫了 `import net.minecraft…` 或 `import appeng…` 就編不過。
- 內容需要的功能 bridge 還沒有時，先在 `shared/bridge/` 加中立介面，再到 `bridge/modern/` 和 `bridge/legacy/` 實作，不要繞過去。
- `shared/` 不可以依版本決定行為。
- `shared/` 和 `bridge/legacy/` 用 Java 17 的寫法。1.7.10 和 1.12.2 的成品會自動降成 Java 8。

- 不要用 `Key.id()` 判斷兩樣東西是不是同一種，要用 `Key.variety()` 或 `sameVariety()`。1.13 以前很多東西共用一個 id，只差編號。
- `bridge/modern/` 和 `bridge/legacy/` 只看得到 `shared/bridge/`，不可以 import 上層。上層由 `META-INF/services/com.lumina.bridge.ModContent` 登記，bridge 啟動時自己找到。
- `Object host`、`Object pattern` 這類參數只能原樣傳回 bridge，上層不可以看裡面是什麼。

## 世界與 AE2 的接線

引擎透過 `com.lumina.bridge.port` 看遊戲：`World`、`MachineStorage`（機器的容器）、`WorldActions`（像玩家一樣操作）、`PatternSites`（誰收樣板）、`Power`。

判斷邏輯在 `ContainerStorage` 和 `PlayerActions`，所有版本共用。各版只實作最基本的動作，行為才會一致：

| 介面 | 各版要做的 |
|---|---|
| `Containers`、`ItemSlots`、`FluidTanks`、`Contents` | 讀某一格、放進某一格、拿出某一格 |
| `PlayerHands` | 點一下方塊、開 GUI 並操作格子 |
| `Cells` | 看地上有什麼、丟東西、放方塊、拆方塊 |

ME 網路在 `com.lumina.bridge.network`：

| 介面 | 是什麼 | 誰實作 |
|---|---|---|
| `Network` | 網路上的樣板、倉庫、能源、存檔用的物品轉換 | 各版的 `Ae2Grid` |
| `NetworkHost` | 中樞方塊提供的資訊：並行、容量、裡面的樣板、寄放的工作 | 內容層的 `TwinStarHub` |
| `NetworkService` | 引擎接手的入口 | `shared/twinstar` 的 `NetworkEngine` |
| `NetworkNode` | 我們的方塊在網路裡的位置，用 `Site.node(…)` 在 `Machine.started` 時建立 | 各版的 `Ae2Node` |
| `HostNode` | 會帶來引擎的那一種，用 `Site.host(…)` 建立 | 各版的 `Ae2Host` |

中樞同時是網路裡最優先的倉庫，只收工作在等的東西，所以機器的產物會先給工作，多的才進硬碟。這樣不需要 mixin。

### 中樞怎麼接上網路

線纜接在**中樞接口**，控制器自己不能接線。成形時控制器每秒找一次接口並連上；接口要有頻道，兩種單元都放了，引擎才接手，否則由 AE2 自己的 CPU 合成。

接口要放在下錨柱上，取代任一根石柱，至少一個。

區塊卸載或關服時，工作跟著控制器存檔；打掉控制器時，工作結束，材料退回網路，放不下的掉在地上。

### 多方塊

結構的判定核心是 `lumina-multiblock` 的 `com.lumina.lmb.core`，原樣使用。`shared/multiblock/` 的 `Multiblocks` 替每個世界開一份核心並存檔；各版只要在 `Structures` 回答「這格是什麼方塊」，並通知方塊變動和區塊載入。

中樞的結構在 `HubStructure`，形狀 `HubShape` 直接取自 1.21.1：外框 235×121×235，實際約 16,500 個方塊。少一塊、放錯種類、半磚放錯半邊都不算成形；控制器每秒確認一次。

| 指令 | 作用 |
|---|---|
| `/gvt hub build` | 在你站的位置蓋出整座中樞，控制器朝南，上方是一個接口 |
| `/gvt hub clear` | 拆掉最近的一座 |

各版怎麼知道方塊變了：

| 版本 | 做法 |
|---|---|
| 1.20.1、1.21.1、26.x | mixin `LevelChunkMixin`，所有變動都會經過 |
| 1.7.10、1.12.2 | 遊戲通知玩家重畫方塊時順便收到；不通知玩家的改動，等區塊下次載入才發現 |

成形後的外觀只換畫面，不改世界裡的方塊；少一塊就全部變回原樣。伺服器只告訴玩家「哪座結構成形了、朝哪邊」，玩家的電腦用同一份結構定義算出每格該畫什麼：

| 部分 | 寫在哪裡 |
|---|---|
| 哪些方塊會變、用哪張圖、接口借用誰的外觀 | `Hub` 裡的 `withFormedLook`、`withJoinedLook`、`standingIn` |
| 相鄰方塊怎麼連成一片、每面用貼圖的哪一塊 | `shared/bridge` 的 `look/Joined`、`look/Dress` |
| 哪座結構成形了 | `shared/multiblock` 的 `Seen` |
| 把算好的面畫出來 | 各版 bridge 的 `DressedModel` |

### 特效

成形的中樞會畫出黑洞、白洞、噴流、蟲洞橋和資料弧線。它是一批頂點加一支著色器，兩者都只寫一份：

| 部分 | 寫在哪裡 |
|---|---|
| 形狀和動作 | `HubEffect`，形狀取自 1.21.1 的 `HexagramHubRenderer` |
| 著色器的內容 | 1.21.1 的 `voxel_core_fx.fsh`；`effects.txt` 列出要取哪些 |
| 著色器的開頭 | `bridge/shaders/`，每代一份，編譯時接上內容 |
| 送進遊戲 | 各版 bridge 的 `EffectRenderer` |

中樞畫面左側的星形按鈕可以開關特效，只影響自己的畫面。設定存在 `config/ae2_gvt.properties`，裡面的 `hubDetail`（0 到 2）可以降低細緻度。

1.20.1 和 1.21.1 開著 Iris／Oculus 光影包時，特效會延到光影包畫完之後才畫；其他版本還沒處理光影包。

26.4 開啟「改良透明」時，光會多分三個階段畫，每種半透明的特效都要附上這些階段，否則遊戲會當機；做法見 `EffectRenderer` 和 `bridge/shaders/26.4/tail.fsh`。

只拍中樞和特效的測試：先設環境變數 `LOOK=effects`，再執行 `runLook`（舊版是 `runClient`）；26.4 加上 `LOOK_TRANSPARENCY=1` 會打開改良透明。

1.7.10 和 1.12.2 的 AE2 沒有平滑石英半磚，中樞在這兩版改用賽特斯石英半磚（`Structures.named`）。

### 從 AE2 的終端下單

網路上有運作中的中樞時，**玩家**從 AE2 終端下的單由引擎規劃和製作；介面、輸出匯流排等**機器**的請求仍由 AE2 自己的 CPU 處理。中樞會出現在 AE2 的 CPU 清單：一個永遠空閒的，加上每個工作各一個，所以 AE2 的合成狀態畫面可以看進度和取消。

中立的部分是 `NetworkOrder`（一張訂單）和 `NetworkJob`（一個工作）。各版接法不同：

| 版本 | 做法 |
|---|---|
| 1.20.1、1.21.1、26.x | mixin：`bridge/modern/…/mixin/`，只負責轉給 `Ae2Orders` |
| 1.12.2 | 用 `HubCrafting` 取代 AE2 的合成服務；`core/OpenCpu` 在載入時拿掉 AE2 CPU 類別的 `final` |
| 1.7.10 | 用 `HubCrafting` 取代 AE2 的合成服務 |

舊版因此不需要 mixin 載入器。新增 mixin 時寫進 `lumina_bridge.mixins.json`，並用 `remap = false`；目標若是 Minecraft 的方法，要同時寫 1.20.1 的正式名稱（例子見 `CraftingCPUMenuMixin`）。

還沒接上的：

- 中樞出現在 AE2 的樣板存取終端、幫其他 CPU 做合成台樣板。
- 中樞畫面左側的理論檢視器和用量紀錄；JEI／EMI 的查詢與收藏。
- 機器（合成卡）向中樞下單，以及完成時通知玩家。
- 機器接入接口（樣板直接送進機器）、節點圖、庫存請求。
- 無限元件、黑洞磁碟這類超過 long 的倉庫。
- 大量物品合併成一個掉落物、重複使用 AE2 的計數器（都要 mixin）、遠端紅石訊號。
- 樣板變動每秒檢查一次；現有版本是一有變動就更新。

## 方塊

內容層用 `BlockSpec` 寫方塊的資料，用 `Machine` 寫它放下去之後的行為，在 `ModContent.register` 登記。例子是 `shared/gvt/…/hub/` 的 `Hub` 和 `TwinStarHub`。註冊、方塊實體、存檔、漏斗、掉落、創造模式分頁都由 bridge 的 `Blocks`、`SpecBlock`、`MachineEntity`／`MachineTile` 處理。

模型、貼圖和名稱也只有一份，仍在 1.21.1 的資料夾。新增方塊時：

1. 把名稱加進 `shared/gvt/src/main/content/blocks.txt`，模型用到的檔案會自動一起帶過來。
2. 要用鎬子快速挖的，加進同一個資料夾的 `data/minecraft/tags/block/mineable/pickaxe.json`。
3. 1.21.1 沒有的新文字，寫在同一個資料夾的 `assets/ae2_gvt/lang/`，三種語言都要。

`bridge/content.gradle.kts` 在建置時轉成各版的格式：

| 版本 | 轉換 |
|---|---|
| 1.20.1 | 發光標記改名、標籤資料夾改名 |
| 26.x | 發光改寫在元件上，補物品定義檔 |
| 1.12.2 | 模型路徑、`.lang` 名稱檔、長條貼圖補成正方形；發光的面改成不加陰影，由 `DressedModel` 畫成全亮 |
| 1.7.10 | 發光改寫在元件上，`.lang` 名稱檔、長條貼圖補成正方形、補原版父模型；由 GTNHLib 繪製 |

1.21 以前的 AE2 沒有 `generics` 貼圖，改用 1.20.1 專案裡的替代貼圖。

## 畫面

內容層用三個東西寫一個畫面，在 `ModContent.register` 用 `Registrar.screen` 登記，機器在 `used` 裡用 `player.open(…)` 打開。例子是 `HubPanel` 和 `HubView`。

| 介面 | 在哪裡跑 | 做什麼 |
|---|---|---|
| `ScreenSpec` | 兩邊 | 大小、背景圖、各組格子的位置 |
| `Panel` | 伺服器 | 格子裡是什麼、要顯示的數值、回應按鈕和捲軸 |
| `View` | 玩家端 | 文字、按鈕、捲軸、提示 |

- 數值用 `Data` 傳，和上次不同才送。玩家端用 `controls.act(名稱, 數字)` 告訴伺服器，伺服器要自己檢查內容。
- 按鈕、捲軸和提示的畫法與操作都在共用的 `OpenView`；各版只提供畫圖的基本動作（`Canvas`），並轉送滑鼠事件。
- 很長的清單只開看得到的格子，捲動時由 `Panel.slots` 換成另一段。
- 各版都以 Minecraft 自己的容器畫面為底，不用 AE2 的畫面類別，所以 AE2 改寫畫面時不受影響。
- 背景圖要寫進 `shared/gvt/src/main/content/pictures.txt`，才會打包進去。

## 還沒搬過來的程式

`shared/` 各模組暫時讀 `gradle.properties` 的 `engine_root`（`../1.21.1`）。有三種處理：

- 大部分檔案原樣使用。
- 只差幾行的檔案（例如 `HubState`）在讀入時修正，規則在 `shared/module.gradle.kts` 的 `edits`。原檔的那幾行若改了，編譯會停下來。
- 差比較多的檔案在 `shared/<模組>/src/` 另寫一份，並在 `replaced.txt` 記下它根據的原檔。原檔之後若有修改，編譯會停下來，要比對後更新 `replaced.txt`。

## bridge 裡的小差異

同一組裡的版本差異用 Stonecutter 的註解標記，例子見 `bridge/modern/src/main/java/com/lumina/bridge/modern/ModernEntry.java`：

```java
//? if >=1.21 {
import net.neoforged.fml.common.Mod;
//?} else {
/*import net.minecraftforge.fml.common.Mod;
*///?}
```

IDE 一次以一個版本為主，其他版本的寫法會顯示成註解。提交前要切回預設版本（`modern` 是 1.21.1，`legacy` 是 1.12.2）。

## 指令

編譯並檢查單一版本：

```powershell
.\gradlew :bridge:legacy:1.7.10:check
```

編譯並檢查全部：

```powershell
.\gradlew check assemble
```

`check` 會做兩件事：拿成品 jar 在該版使用的 Java 上啟動模組內容、下單、存檔讀回、跑循環配方；再用該版真正的 Minecraft 類別檢查 bridge 的存檔資料、方向和封包轉換。成品在 `bridge/<組>/versions/<版本>/build/libs/`。

在真正的伺服器裡檢查接線（會自動開測試世界、檢查、關閉，結果在該版的 `run/worldcheck/result.txt`）：

```powershell
.\gradlew :bridge:modern:1.21.1:runWorldCheck
```

```powershell
.\gradlew :bridge:legacy:1.7.10:runServer
```

同一個世界重開後再檢查一次（確認存檔）：

```powershell
.\gradlew :bridge:modern:1.21.1:runWorldCheck -Pagain
```

用玩家的畫面打開那個世界，自動放下中樞、右鍵、截圖到 `run/look/screenshots/` 後關閉（舊版是 `runClient`）：

```powershell
.\gradlew :bridge:modern:1.21.1:runLook
```

一次跑一版。檢查內容在 `bridge/check/`，六版共用同一份，不會打包進成品。`WorldCheck` 檢查世界和機器，`OrderCheck` 蓋一個真的 ME 網路下單合成，包括操作 AE2 自己的確認畫面和合成狀態畫面；`BlockCheck` 放下中樞、裝單元和樣板、從畫面的格子放入和取出、打掉，並在重開後檢查內容；`HubCheck` 用指令蓋出整座中樞，用線纜接上真的 ME 網路，從終端下單，拆一塊、放錯一塊看它停下來，帶著工作重開，再打掉它。

Gradle 要用 Java 25 執行，已在 `gradle/gradle-daemon-jvm.properties` 指定。第一次編某一版要下載並反編譯 Minecraft，很吃記憶體，所以 `gradle.properties` 限制同時最多兩件工作，不要調高。
