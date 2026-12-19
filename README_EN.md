<div align="center">

# LinkChoice

**Open links and act on copied share text — on your terms**

<p>
  <a href="https://github.com/lp9258/LinkChoice/releases">
    <img src="https://img.shields.io/github/v/release/lp9258/LinkChoice?label=Release&color=6366f1" alt="Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.1+" />
  <img src="https://img.shields.io/badge/LSPosed-API%20101--102-7c3aed" alt="LSPosed API 101-102" />
  <a href="https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice">
    <img src="https://img.shields.io/badge/LSPosed%20Repo-LinkChoice-10b981" alt="LSPosed Module Repo" />
  </a>
</p>

<p>
  <b>English</b> | <a href="https://github.com/lp9258/LinkChoice/blob/main/README.md">简体中文</a>
</p>

<p>
  Stop getting trapped inside slow in-app browsers in QQ, WeChat, Telegram, and more.<br/>
  Copy full share text with passcodes intact and jump straight to the target app in one tap.
</p>

</div>

**[Download the v1.8 APK](https://github.com/lp9258/LinkChoice/releases/download/v1.8/LinkChoice-1.8.apk)** · [Release notes](https://github.com/lp9258/LinkChoice/releases/tag/v1.8)

> **Upgrading from v1.7?** Install over the existing version, then restart the apps in scope.<br/>
> **Upgrading from v1.6 or earlier?** The package name changed to `io.github.lp9258.linkchoice`. Keep a copy of your custom rules, disable the old module in LSPosed, enable the new one and select your apps again. Settings do not migrate automatically.

### What’s new in v1.8

- **Link menu** opens at the line you tap, even when a link wraps. The glass bubble fades as it returns to the link.
- **Target icon preview** in **Settings → Copy popup** updates as you resize the icon. Release the X or Y slider to check its position. The preview follows your chosen duration. Tap **Save** to apply your changes.
- **Glass navigation** works with both floating and fixed bottom bars. New installs start with the Ocean accent, and the LSPosed module icon is now blue.
- **Settings → Contributors** shows who worked on each feature. Tap an entry to open their Coolapk profile.

---

## Preview

### Interactions

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/click-menu.jpg" alt="Liquid Glass Link Menu" width="240" /><br/>
      <sub><b>Liquid Glass Link Menu</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/copy-island.jpg" alt="Copy Jump · Xiaomi HyperIsland" width="240" /><br/>
      <sub><b>Copy Jump · Xiaomi HyperIsland</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/copy-icon.jpg" alt="Copy Jump · Floating Target Icon" width="240" /><br/>
      <sub><b>Copy Jump · Floating Target Icon</b></sub>
    </td>
  </tr>
</table>

### App Interface

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/home.jpg?v=2" alt="Home" width="240" /><br/>
      <sub><b>Home</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/apps-page.jpg?v=2" alt="Scope & Apps" width="240" /><br/>
      <sub><b>Scope & Apps</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/rules-page.jpg?v=2" alt="Rule Manager" width="240" /><br/>
      <sub><b>Rule Manager</b></sub>
    </td>
  </tr>
</table>

---

## Key Features

- **Liquid Glass Link Menu**: Expands smoothly right where you tap a link, featuring background blur, specular highlights, elastic drag-to-select interaction, and automatic light/dark matching with the host app (including QQ's standalone dark mode).
- **Direct Native Deep-Linking**: Resolves popular share links and short URLs (such as NetEase Cloud Music `163cn.tv`, Bilibili, Xiaohongshu, etc.) to jump straight to the target content page, with automatic fallback when no reliable native entry exists.
- **One-Tap Copy Jump**: Independent rules for tap and copy triggers, supporting multi-keyword ` && ` matching across multiple lines while keeping the full copied text and passcodes untouched on your clipboard.
- **Dual Lightweight Prompts**: Choose between a customizable **Floating Target Icon** (adjustable position, size, and duration) or **Xiaomi HyperIsland** (compact pill to expand, large island to open, plus pull-down freeform window on supported devices), with support for Xiaomi's native copy suggestion component (`com.xiaomi.aicr`).
- **Cloud & Custom Rules Separated**: One-tap cloud rule sync via GitHub or accelerated mirror (`gh-proxy.com`), preserving your local custom rules and toggle states, plus per-app domain exclusions.
- **Local-First & Customizable**: Matches copied text locally in the foreground without clipboard polling or text uploads. Supports English/Chinese UI, light/dark modes, 8 accent themes (synced with launcher icons), floating or fixed bottom bar, and hiding the launcher icon.

---

## Quick Start

> **Requirements**: Android 8.1+ and a modern Xposed framework supporting API 101+ (built for API 102; devices on legacy Xposed APIs can check earlier releases in [Releases](https://github.com/lp9258/LinkChoice/releases)).

1. Install the APK from [Releases](https://github.com/lp9258/LinkChoice/releases) or the **LSPosed Module Repository** below.
2. Enable **LinkChoice** in LSPosed and select only the **source apps** where you want to intercept link clicks or copied text (e.g., QQ, WeChat, Telegram; on Xiaomi devices, also enable `com.xiaomi.aicr`).
3. Open LinkChoice and tap **Home → Sync Cloud Rules** (seeing `0/0` on first launch is expected — no rules are bundled in the APK), or create your own rules.
4. **Restart the scoped source apps** so the module takes effect (also restart them after updating the APK). You can test rule matching and menu previews anytime in **Settings → Link Playground**.

### Source Apps vs. Target Apps

Target apps only need to be installed on your device — do **not** add them to the LSPosed scope unless you also want to intercept links or copies *inside* them.

| Goal | Where to Configure |
| :--- | :--- |
| Show the link menu when tapping links in QQ | **Apps** → Add QQ to scope |
| Offer GitHub when tapping GitHub links | **Rules → Tap** → Add `github.com` under GitHub |
| Prompt to open 115 when copying share text with a passcode | **Rules → Copy** → Add `115cdn.com && 访问码` under 115 |
| Let QQ handle QQ Channel links natively | **Apps → QQ** → Add excluded domain `pd.qq.com` (click only) |

---

## Advanced Usage & Privacy

- **Custom Menu Order**: The menu includes *Open here*, *Open in browser*, *Copy link*, and matched target apps. Reorder them in **Settings → Popup Item Order**.
- **Multi-Keyword Copy Rules**: Separate keywords with two spaces or ` && ` (with spaces on both sides). All keywords must match in any order, even across line breaks.
- **Reload the module** by long-pressing an app in **Apps** and selecting **Restart**. You can also use the Home screen to stop multiple apps, then reopen them manually. Both actions require root. Save any drafts first.
- **Copied text stays on your device** and is matched locally while a scoped app is in the foreground. LinkChoice does not poll the clipboard, store copied text or upload it. Rule sync, update checks and supported short-link lookups contact the corresponding services. Opening **Contributors** requests public names and avatars from Coolapk. Cached or bundled details appear if the request fails.

<details>
<summary><b>Build from Source</b> (JDK 17 · Android SDK 35 · Build Tools 35.0.0)</summary>

On the first run, the build script downloads and verifies the Kotlin 2.0.21 compiler and its dependencies.

Open the project directly in Android Studio, or build a signed APK via `build_local.py` (set your keystore password in the `LINKCHOICE_KEY_PASSWORD` environment variable):

```bash
python build_local.py \
  --android-jar <path-to-android.jar> \
  --build-tools <build-tools-dir> \
  --jdk <jdk-dir> \
  --keystore <keystore-file> \
  --alias <key-alias> \
  --output LinkChoice.apk
```

</details>

---

## Feedback & Credits

Report bugs or suggest features via **Settings → Feedback** on [GitHub Issues](https://github.com/lp9258/LinkChoice/issues) or [Coolapk](https://www.coolapk.com/u/3766788) (please include your OS, framework, source/target app versions, and a reproducible public link — remove any private chats or passcodes). If you find LinkChoice helpful, voluntary support is available in **Settings → Support Development**.

Thanks to [女娲获奖作品](https://www.coolapk.com/u/22673085) for the liquid glass effects and spring animations.

LinkChoice builds on the work of these open-source projects.

- [expo-glass-custom-menu](https://github.com/rit3zh/expo-glass-custom-menu) · Menu placement, spring animations and drag gestures
- [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) · Glass lens, refraction and highlights ([third-party licenses](https://github.com/lp9258/LinkChoice/tree/main/app/src/main/assets/licenses))

- [1812z / HyperCopy](https://github.com/1812z/HyperCopy) · Copy-text recognition and quick-jump interaction ideas
- [1812z / HyperIsland](https://github.com/1812z/HyperIsland) · Xiaomi focus notification and HyperIsland adaptation
- [ssuper1 / superMi](https://github.com/ssuper1/superMi) · Floating icon quick-jump interaction reference
- [SoL01St / exlinkdev](https://github.com/SoL01St/exlinkdev) · Link routing rules and app-jump design reference
- [LSPosed](https://github.com/LSPosed/LSPosed) & [libxposed](https://github.com/libxposed/api) · Module framework and modern Xposed API

---

## Repositories

Cloud Rules: [lp9258/LinkChoice/rules/linkchoice.json](https://github.com/lp9258/LinkChoice/blob/main/rules/linkchoice.json)

Available on the LSPosed Module Repository — search `LinkChoice`: [Xposed-Modules-Repo/io.github.lp9258.linkchoice](https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice)
