# LiveSubtitle

即時字幕 Mac app（Kotlin Multiplatform + Swift helper）。

**要求：Apple silicon Mac + macOS 26 或以上。Intel 暫時唔支援。**
另外要有 Xcode 或 Command Line Tools（用嚟 compile Swift）。

## 開 app

```bash
./scripts/run.sh
```

唔好喺 IDE 撳 Run 嚟測試收聲：helper 同權限只喺打包好嘅 `.app` 入面有。

## 進度

- [x] 步驟 1：收系統聲（音量條）
- [ ] 步驟 2：英文字幕
- [ ] 步驟 3：Ollama 翻譯
- [ ] 步驟 4：Apple FM + NVIDIA NIM
- [ ] 步驟 5：設定 Import / Export
- [ ] 步驟 6：打包

## 測試

```bash
./gradlew :shared:jvmTest
```
