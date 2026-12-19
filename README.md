<div align="center">

# 链选 · LinkChoice

**点开链接，复制文案，去哪由你决定**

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
  <a href="https://github.com/lp9258/LinkChoice/blob/main/README_EN.md">English</a> | <b>简体中文</b>
</p>

<p>
  在 QQ、微信、Telegram 等应用里点击链接，自己选择打开方式。<br/>
  复制一整段带访问码的分享文案时，完整保留原文，一键直达目标应用。
</p>

</div>

**[下载 v1.8 APK](https://github.com/lp9258/LinkChoice/releases/download/v1.8/LinkChoice-1.8.apk)** · [更新说明](https://github.com/lp9258/LinkChoice/releases/tag/v1.8)

> **从 v1.7 升级**可直接覆盖安装，随后重启作用域内正在使用的应用。<br/>
> **从 v1.6 或更早版本升级**时，包名已变更为 `io.github.lp9258.linkchoice`。请先记下自定义规则，在 LSPosed 中停用旧模块，启用新版并重新勾选作用域。旧数据不会自动迁移。

### v1.8 新变化

- **链接菜单**从点中的那一行展开，跨行链接也能定位。收回时气泡逐渐淡出，减少停在链接上的透明残影。
- **去向图标**支持边调边看。进入「设置 → 弹出方式选择」，拖动大小滑块可实时预览，松开 X、Y 滑块可查看位置。预览按选定时长消失，点「保存」后生效。
- **外观**新增玻璃底栏，支持悬浮和固定样式。新装默认使用海蓝主题，LSPosed 模块图标同步换为海蓝色。
- **设置 → 贡献者**可查看贡献内容，点按条目直达酷安主页。

---

## 效果与界面预览

### 交互效果

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E7%82%B9%E5%87%BB%E5%BC%B9%E5%87%BA%E9%A1%B9.jpg" alt="液态玻璃链接菜单" width="240" /><br/>
      <sub><b>液态玻璃链接菜单</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E5%A4%8D%E5%88%B6%E8%B7%B3%E8%BD%AC-%E5%A4%A7%E5%B2%9B.jpg" alt="复制跳转 · 小米超级岛" width="240" /><br/>
      <sub><b>复制跳转 · 小米超级岛</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E5%A4%8D%E5%88%B6%E8%B7%B3%E8%BD%AC-%E5%9B%BE%E6%A0%87.jpg" alt="复制跳转 · 去向图标" width="240" /><br/>
      <sub><b>复制跳转 · 去向图标</b></sub>
    </td>
  </tr>
</table>

### 应用界面

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E9%A6%96%E9%A1%B5UI.jpg" alt="模块首页" width="240" /><br/>
      <sub><b>模块首页</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E5%BA%94%E7%94%A8%E8%AE%BE%E7%BD%AE%E9%A1%B5.jpg" alt="作用域与应用管理" width="240" /><br/>
      <sub><b>作用域与应用管理</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E8%A7%84%E5%88%99%E8%AE%BE%E7%BD%AE%E9%A1%B5.jpg" alt="目标应用与规则管理" width="240" /><br/>
      <sub><b>规则管理</b></sub>
    </td>
  </tr>
</table>

---

## 核心特性

- **液态玻璃链接菜单**：点击链接时于原位流畅展开，支持背景模糊、玻璃高光、弹性拖拽与跟手滑动选择，自动跟随来源应用深浅模式（含 QQ 独立夜间模式）。
- **直达原生内容页**：支持解析常见短链与分享页（如网易云音乐 `163cn.tv`、哔哩哔哩、小红书等），优先直达对应视频、笔记或歌单，无可靠原生入口时自动回退。
- **复制文案快捷跳转**：点击与复制各自独立规则，支持 ` && ` 多词组合跨行匹配；复制后保留完整文案与访问码，不会破坏剪贴板内容。
- **双模式轻量提示**：支持**去向图标**（可调位置、大小与时长）与**小米超级岛**（小岛展开、大岛直达，部分机型支持下拉小窗打开），并兼容小米原生复制建议（`com.xiaomi.aicr`）。
- **云端规则与自定义分离**：支持 GitHub 与国内加速源（`gh-proxy.com`）一键同步，完整保留本地自定义规则与启用状态；支持按来源应用配置排除域名。
- **本地优先与高度自定义**：前景识别、本机匹配、不轮询剪贴板、不上传原文；支持中英文、深浅色、8 种主题色（同步桌面图标）、悬浮/固定底栏与隐藏桌面入口。

---

## 快速上手

> **环境要求**：Android 8.1+，以及支持现代 Xposed API 101+ 的框架（面向 API 102；旧接口设备可在 [Releases](https://github.com/lp9258/LinkChoice/releases) 中寻找早期兼容版本）。

1. 前往 [Releases](https://github.com/lp9258/LinkChoice/releases) 或底部 **LSPosed 模块仓库**安装 APK。
2. 在 LSPosed 中启用 **链选（LinkChoice）**，仅勾选需要识别链接或复制动作的**来源应用**（如 QQ、微信、Telegram；小米设备推荐一并勾选 `com.xiaomi.aicr`）。
3. 打开 LinkChoice，点击 **首页 → 同步云端规则**（首次安装显示 `0/0` 属正常现象，安装包不内置规则），或按需添加自定义规则。
4. **重启对应的来源应用**使模块生效（更新版本后同样需要重启来源应用），可在 **设置 → 链接试验台** 先行测试匹配与菜单效果。

### 分清「来源应用」与「目标应用」

目标应用只需安装在手机上，无需加入作用域；只有希望在某应用内触发拦截或复制识别时，才将它加入作用域。

| 使用场景 | 配置位置 |
| :--- | :--- |
| 在 QQ 里点链接时弹出选择菜单 | **应用** → 将 QQ 加入作用域 |
| 点到 GitHub 链接时提供 GitHub 打开 | **规则 → 点击跳转** → 为 GitHub 添加 `github.com` |
| 复制带访问码的分享文案时提示 115 生活 | **规则 → 复制跳转** → 为 115 生活添加 `115cdn.com && 访问码` |
| 让 QQ 频道链接继续由 QQ 自己处理 | **应用 → QQ** → 添加排除域名 `pd.qq.com`（仅影响点击） |

---

## 进阶用法与隐私

- **弹出项排序**：菜单默认包含「内置打开」「默认浏览器打开」「复制链接」及命中的目标应用，可在 **设置 → 弹出项排列顺序** 自定义顺序。
- **复制组合规则**：多个关键词用两个空格或两侧带空格的 ` && ` 分隔，全部命中即触发，不限顺序、可跨行。
- **重新加载模块**时，可在「应用」页长按单个应用选择「重启」，或在首页用「一键刷新」批量停止已确认的应用，再手动打开。两项操作都需要 Root，请先保存草稿。
- **隐私说明**　复制识别在作用域应用的前台进行，内容在本机匹配，不轮询剪贴板，不保存或上传复制原文。同步规则、检查更新和解析受支持的短链时会访问对应服务。打开「贡献者」时会向酷安请求公开昵称和头像，加载失败时显示缓存或随包资料。

<details>
<summary><b>从源码构建</b>（JDK 17 · Android SDK 35 · Build Tools 35.0.0）</summary>

首次运行构建脚本会下载并校验 Kotlin 2.0.21 编译工具及依赖。可直接使用 Android Studio 打开项目，或通过根目录的 `build_local.py` 脚本构建签名 APK（将签名口令放入环境变量 `LINKCHOICE_KEY_PASSWORD`）：

```bash
python build_local.py \
  --android-jar <android.jar路径> \
  --build-tools <Build-Tools目录> \
  --jdk <JDK目录> \
  --keystore <签名文件> \
  --alias <密钥别名> \
  --output LinkChoice.apk
```

</details>

---

## 反馈与致敬

遇到问题可通过 **设置 → 反馈建议** 前往 [GitHub Issues](https://github.com/lp9258/LinkChoice/issues) 或 [酷安](https://www.coolapk.com/u/3766788) 反馈（请附带系统、框架、来源与目标应用版本及可复现的公开链接，注意隐去隐私与访问码）。如果 LinkChoice 帮到了你，也可以在 **设置 → 支持开发** 自愿赞赏支持。

感谢 [女娲获奖作品](https://www.coolapk.com/u/22673085) 为液态玻璃效果与弹簧动效作出的贡献。

感谢以下开源项目的作者与贡献者。

- [expo-glass-custom-menu](https://github.com/rit3zh/expo-glass-custom-menu) · 菜单定位、弹簧动效与拖动交互
- [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) · 玻璃透镜、折射与高光效果（[第三方许可](https://github.com/lp9258/LinkChoice/tree/main/app/src/main/assets/licenses)）

- [1812z / HyperCopy](https://github.com/1812z/HyperCopy) · 复制文案识别与快捷跳转交互思路
- [1812z / HyperIsland](https://github.com/1812z/HyperIsland) · 小米焦点通知与超级岛适配思路
- [ssuper1 / superMi](https://github.com/ssuper1/superMi)（复制Mi达） · 悬浮图标快捷跳转交互参考
- [SoL01St / exlinkdev](https://github.com/SoL01St/exlinkdev) · 链接规则与应用跳转设计参考
- [LSPosed](https://github.com/LSPosed/LSPosed) & [libxposed](https://github.com/libxposed/api) · 模块框架与现代 Xposed API

## 仓库

云端规则：[lp9258/LinkChoice/rules/linkchoice.json](https://github.com/lp9258/LinkChoice/blob/main/rules/linkchoice.json)

本项目已上传 LSPosed 仓库，搜索 `LinkChoice`：[Xposed-Modules-Repo/io.github.lp9258.linkchoice](https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice)
