<div align="center">

# LinkChoice

**Choose where links and copied messages take you**

<p>
  <img src="https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.1+" />
  <img src="https://img.shields.io/badge/LSPosed-API%20101%2B-7c3aed" alt="LSPosed API 101+" />
  <a href="https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice">
    <img src="https://img.shields.io/badge/LSPosed%20Repo-LinkChoice-10b981" alt="LSPosed Module Repo" />
  </a>
</p>

<p>
  <b>English</b> | <a href="https://github.com/lp9258/LinkChoice/blob/main/README.md">简体中文</a>
</p>

<p>
  LinkChoice is an LSPosed module that lets you choose how to open links in QQ, WeChat, Telegram, and other apps.<br/>
  Copy a message and tap the icon or notification to open the matching app. The access code stays on your clipboard.
</p>

</div>

## Preview

### Interactions

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/click-menu.jpg?v=2" alt="Liquid Glass Link Menu" width="240" /><br/>
      <sub><b>Liquid Glass Link Menu</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/copy-island.jpg" alt="Copy Jump · Native Island" width="240" /><br/>
      <sub><b>Copy Jump · Native Island</b></sub>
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
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/home.jpg?v=3" alt="Home" width="240" /><br/>
      <sub><b>Home</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/apps-page.jpg?v=3" alt="Scope & Apps" width="240" /><br/>
      <sub><b>Scope & Apps</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/en/rules-page.jpg?v=3" alt="Rule Manager" width="240" /><br/>
      <sub><b>Rule Manager</b></sub>
    </td>
  </tr>
</table>

---

## Features

- **Choose how links open.** The liquid glass menu expands from the link and follows the source app’s light or dark mode. Tap or slide to choose a matching app, open the link in place, use your default browser, or copy the URL.
- **Go straight to the content.** LinkChoice can open supported links directly on a song, video, or post. Examples include NetEase Cloud Music’s `163cn.tv` and Bilibili’s `b23.tv`. If a direct route is unavailable, the target app can still open the original URL.
- **Open an app after copying.** Copy a whole message, including its link and access code. When a rule matches, tap the prompt to open the target app. The original message stays on your clipboard.
- **Exclude links per app.** Let a source app handle specific domains or links containing a keyword. Exclusions apply only to taps. Copy rules still work.
- **Customize the interface.** Choose from 12 themes and a floating or fixed tab bar. The launcher icon follows your theme. The LSPosed icon keeps the default Nordic Aurora colors.

## Quick start

LinkChoice requires Android 8.1 or later and a framework supporting modern Xposed API 101 or later. It targets API 102.

1. Install LinkChoice and enable the module in LSPosed. Select the **source apps** where you tap links or copy text. You can also turn on an app in **Apps** and approve the LSPosed notification.
2. Choose **Home → Sync cloud rules** or create your own tap and copy rules. A fresh installation shows `0/0` enabled rules because the APK ships without routing rules.
3. Restart the newly scoped apps. Restart them again after updating the module. Use **Settings → Link tester** to check matches and preview the menu.

For example, to open GitHub links from QQ, add QQ to the scope. GitHub is the **target app**. It only needs to be installed and have a matching rule.

| Goal | Where to configure it |
| :--- | :--- |
| Offer GitHub when tapping a GitHub link | Add `github.com` for GitHub under **Rules → Tap** |
| Offer 115 when copying a message containing an access code | Add `115cdn.com && 访问码` for 115 under **Rules → Copy** |
| Keep QQ Channels links in QQ | Exclude `pd.qq.com` under **Apps → QQ** |
| Move *Copy link* or another menu item | Open **Settings → Menu order** |

## Prompts after copying

Open **Settings → Tap & copy → Copy popup**. You can always choose a target icon or a standard notification. Compatible devices also offer either a native island or Android Live Updates.

| Option | What happens |
| :--- | :--- |
| Target icon | The icon appears below the front camera or at the top center if the camera position is unknown. Adjust its size and duration, or choose **Custom** to preview offsets from the screen center and snap to an edge. |
| Notification | Tap to open the target app. The notification expires automatically. |
| Native island | Available on Xiaomi HyperOS devices with compatible focus notifications. Tap to open the app or swipe down for a floating window on supported models. |
| Live | Available on compatible devices running Android 16 or later. Android controls whether the countdown appears in the status bar. If Live Updates are disabled, LinkChoice uses a standard notification. |

For notification options, open **Native island permissions** or **Copy notification access** below **Copy popup**. Follow the prompts to check notification access, focus notifications, or background autostart as needed. On Xiaomi devices, you can also enable **Xiaomi copy suggestions** (`com.xiaomi.aicr`) under **Apps**.

## Rules and privacy

- **Cloud sync.** Manual sync adds, updates, and removes cloud rules and related tap exclusions. Custom rules are stored separately. Cloud rules with the same match condition keep their enabled or disabled state. Choose GitHub or the China mirror (`gh-proxy.com`) under **Settings → Cloud rule source**.
- **Multiple keywords.** Separate keywords in a copy rule with two spaces or ` && ` with spaces on both sides. All keywords must appear, in any order, even across lines.
- **Restarting apps.** Long-press a source app in **Apps** and choose **Restart** to restart it in the background. **Refresh** on the home screen stops the apps you confirm. Reopen them manually. Both actions require root, so save any drafts first.
- **Privacy.** LinkChoice matches copied text locally while a scoped app is in the foreground and skips items marked sensitive. It does not poll the clipboard, store copied messages, or upload them. Rule sync, update checks, and some short-link lookups contact the relevant services. Opening **Contributors** requests public names and avatars from Coolapk, with cached or bundled details available offline.

<details>
<summary><b>Build from Source</b> (JDK 17 · Android SDK 35 · Build Tools 35.0.0)</summary>

On the first run, the build script downloads and verifies the Kotlin 2.0.21 compiler and its dependencies.

Open the project in Android Studio or use `build_local.py` to build a signed APK. Set your keystore password in the `LINKCHOICE_KEY_PASSWORD` environment variable before running the script.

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

Report bugs or suggest features via **Settings → Send feedback** on [GitHub Issues](https://github.com/lp9258/LinkChoice/issues) or [Coolapk](https://www.coolapk.com/u/3766788) (please include your OS, framework, source/target app versions, and a reproducible public link — remove any private chats or passcodes). If you find LinkChoice helpful, voluntary support is available in **Settings → Support development**.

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

## Project resources

[Source code](https://github.com/lp9258/LinkChoice) · [Cloud rules](https://github.com/lp9258/LinkChoice/blob/main/rules/linkchoice.json) · [LSPosed module repository](https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice)
