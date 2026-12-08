# LiveSubtitle

即時字幕 Mac app（Kotlin Multiplatform / Compose Desktop + Swift helper）。
撳 Start，電腦播緊嘅英文聲會即時出字幕，再翻譯做繁中或簡中。

> **呢個係自用 project，我冇時間做 maintenance。有問題或者想改功能，請自行 fork。**

## 功能

- 直接收系統聲，唔使裝虛擬音訊裝置
- 英文辨識用 Apple 內置 SpeechAnalyzer（on-device）
- 翻譯引擎三揀一：Ollama（本機）、Apple FM（本機）、NVIDIA NIM（雲端，要 API key）
- 英文同中文即時更新，中文更新速度可以調（自動／2／3／5 秒）
- 設定可以匯入／匯出（JSON）
- 唔儲字幕紀錄，閂 app 就清

## 要求

- **Apple silicon Mac + macOS 26 或以上**（Intel 唔支援）
- Xcode 或 Command Line Tools（compile Swift 用）
- JDK（冇設 `JAVA_HOME` 嘅話，script 會用 Android Studio 內置嗰個）
- 翻譯引擎（至少一個）：
  - [Ollama](https://ollama.com)：開住佢，並 pull 咗一個 model
  - Apple FM：要開咗 Apple Intelligence
  - NVIDIA NIM：自己嘅 API key

## Demo
https://github.com/user-attachments/assets/c2735737-f5bb-449a-8a49-333faf591985

  

## 安裝

```bash
git clone <repo-url>
cd live-subtitle-kmp
./scripts/install.sh
```

裝入 Applications，之後 double-click `LiveSubtitle` 就開到。改咗 code 再 run 一次就更新。
刪除：先喺 app 撳「清除設定」，再將 `LiveSubtitle.app` 拉去 Trash。

## 用法

1. 開 app，撳右上角 ⚙，揀翻譯引擎、model、繁中／簡中
2. 撳 **Start**，第一次會問權限，撳 Allow
3. 播片／開會，字幕會出（最新喺最上面）
4. 撳 **Stop** 停

只收電腦播出嚟嘅聲，**唔收咪**。中途轉咗輸出裝置（例如插耳機），撳 Stop 再 Start。

## 開發時開 app

```bash
./scripts/run.sh
```

唔好喺 IDE 撳 Run 嚟測試收聲：helper 同權限只喺打包好嘅 `.app` 入面有。

## NVIDIA NIM

建議用 `nvidia/riva-translate-4b-instruct-v2`（專用翻譯 model，app 會自動揀）。
「中文更新」建議揀 3 秒或以上，因為免費版有次數限制。

## 設定

自動儲喺 `~/Library/Application Support/LiveSubtitle/settings.json`。
可以用 app 入面嘅「匯入／匯出」備份或搬機，「清除」會刪除設定同 API key。

**注意：檔案入面嘅 NVIDIA API key 係明文，唔好 commit 或 share。**

字幕紀錄唔會儲。

## 之後可能做

- 浮動字幕條
- 自訂 app icon
- Windows 版

## 測試

```bash
./gradlew :shared:jvmTest
```

## Credits

多謝以下兩個 project：

- [Cicada](https://github.com/wquguru/cicada)（Apache-2.0）：收系統聲同語音辨識部分參考並改寫自佢，詳見 [NOTICE](NOTICE)
- [聽攏有 tinglongwu](https://github.com/sunososobro-hub/tinglongwu/)：輕型、唔儲嘢、接 Apple FM 嘅做法啟發咗呢個 app
