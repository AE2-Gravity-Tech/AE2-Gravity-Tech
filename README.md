# AE2 : Gravity Tech

[繁體中文](#繁體中文) | [简体中文](#简体中文)

A gravity-themed addon for [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2): black and white holes, a gravity processing factory, a fusion generator, upgradeable anti-gravity armor, and a twin-star crafting hub.

## Which branch?

| Branch | Minecraft | State |
|---|---|---|
| [`1.21.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.21.1) | 1.21.1 (NeoForge) | beta, the whole mod |
| [`1.20.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.20.1) | 1.20.1 (Forge) | beta, the whole mod |
| `multiver` (this one) | 1.7.10, 1.12.2, 1.20.1, 1.21.1, 26.1.2, 26.4.1 | in development, **not for playing yet** |

**To play, use the `1.21.1` or `1.20.1` branch.** This branch builds every Minecraft version from one folder, with the content written once. So far it has only the Twin-Star Hub: its blocks, structure, screen, crafting and effects. The aim is the whole mod on every version.

![The Twin-Star Hub on all six versions](docs/特效六版.png)

## Building

Gradle runs on JDK 25; it fetches that and the other Java versions it needs by itself if they are missing, so any JDK 17 or newer is enough to start it. The first build sets up six Minecraft versions, which takes a while and several GB.

```sh
git clone -b multiver https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech.git
cd AE2-Gravity-Tech
./gradlew assemble
```

One version only: `./gradlew :bridge:modern:1.21.1:assemble` (1.20.1 and newer) or `./gradlew :bridge:legacy:1.7.10:assemble` (1.7.10 and 1.12.2). The jars are in `bridge/<modern or legacy>/versions/<version>/build/libs/`.

How it is made, and how to work on it: [docs/開發說明.md](docs/開發說明.md) (Traditional Chinese).

## License

All Rights Reserved, see [`LICENSE`](LICENSE).

---

## 繁體中文

以重力為主題的 [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2) 附屬模組：黑白洞、引力加工工廠、核融合發生器、可升級的反重力裝甲，以及雙星合成中樞。

### 該用哪個分支？

| 分支 | Minecraft | 狀態 |
|---|---|---|
| [`1.21.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.21.1) | 1.21.1（NeoForge） | 測試版，內容完整 |
| [`1.20.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.20.1) | 1.20.1（Forge） | 測試版，內容完整 |
| `multiver`（這裡） | 1.7.10、1.12.2、1.20.1、1.21.1、26.1.2、26.4.1 | 開發中，**還不能拿來玩** |

**想玩請用 `1.21.1` 或 `1.20.1` 分支。** 這個分支用一個資料夾編出所有 Minecraft 版本，內容只寫一份。目前只有雙星中樞：方塊、結構、畫面、合成和特效。目標是每一版都有完整的模組。

### 建置

Gradle 用 JDK 25 執行；缺少的 Java 版本會自動下載，所以有 JDK 17 以上就能啟動。第一次建置要準備六個 Minecraft 版本，會花一些時間和好幾 GB 空間。

```sh
git clone -b multiver https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech.git
cd AE2-Gravity-Tech
./gradlew assemble
```

只建置一個版本：`./gradlew :bridge:modern:1.21.1:assemble`（1.20.1 以後）或 `./gradlew :bridge:legacy:1.7.10:assemble`（1.7.10、1.12.2）。jar 在 `bridge/<modern 或 legacy>/versions/<版本>/build/libs/`。

架構和開發方式見 [docs/開發說明.md](docs/開發說明.md)。

### 授權

保留所有權利（All Rights Reserved），見 [`LICENSE`](LICENSE)。

---

## 简体中文

以重力为主题的 [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2) 附属模组：黑白洞、引力加工工厂、核聚变发生器、可升级的反重力装甲，以及双星合成中枢。

### 该用哪个分支？

| 分支 | Minecraft | 状态 |
|---|---|---|
| [`1.21.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.21.1) | 1.21.1（NeoForge） | 测试版，内容完整 |
| [`1.20.1`](https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech/tree/1.20.1) | 1.20.1（Forge） | 测试版，内容完整 |
| `multiver`（这里） | 1.7.10、1.12.2、1.20.1、1.21.1、26.1.2、26.4.1 | 开发中，**还不能拿来玩** |

**想玩请用 `1.21.1` 或 `1.20.1` 分支。** 这个分支用一个文件夹编译出所有 Minecraft 版本，内容只写一份。目前只有双星中枢：方块、结构、界面、合成和特效。目标是每一版都有完整的模组。

### 构建

Gradle 用 JDK 25 运行；缺少的 Java 版本会自动下载，所以有 JDK 17 以上就能启动。第一次构建要准备六个 Minecraft 版本，会花一些时间和好几 GB 空间。

```sh
git clone -b multiver https://github.com/AE2-Gravity-Tech/AE2-Gravity-Tech.git
cd AE2-Gravity-Tech
./gradlew assemble
```

只构建一个版本：`./gradlew :bridge:modern:1.21.1:assemble`（1.20.1 以后）或 `./gradlew :bridge:legacy:1.7.10:assemble`（1.7.10、1.12.2）。jar 在 `bridge/<modern 或 legacy>/versions/<版本>/build/libs/`。

架构和开发方式见 [docs/開發說明.md](docs/開發說明.md)（繁体中文）。

### 授权

保留所有权利（All Rights Reserved），见 [`LICENSE`](LICENSE)。
