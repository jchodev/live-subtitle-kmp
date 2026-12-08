# LiveSubtitle

即時字幕 Mac app（Kotlin Multiplatform + Swift helper）。

**要求：Apple silicon Mac + macOS 26 或以上。Intel 暫時唔支援。**
另外要有 Xcode 或 Command Line Tools（用嚟 compile Swift）。

## 開 app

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

## 進度

- [x] 步驟 1：收系統聲（音量條）
- [x] 步驟 2：英文字幕
- [x] 步驟 3：Ollama 翻譯
- [x] 步驟 4：Apple FM + NVIDIA NIM
- [ ] 步驟 5：設定 Import / Export
- [ ] 步驟 6：打包

## 測試

```bash
./gradlew :shared:jvmTest
```
