<div align="center">

# 链选 · LinkChoice

**点开链接，复制文案，去哪由你决定**

<p>
  <img src="https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.1+" />
  <img src="https://img.shields.io/badge/LSPosed-API%20101%2B-7c3aed" alt="LSPosed API 101+" />
  <a href="https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice">
    <img src="https://img.shields.io/badge/LSPosed%20Repo-LinkChoice-10b981" alt="LSPosed Module Repo" />
  </a>
</p>

<p>
  <a href="https://github.com/lp9258/LinkChoice/blob/main/README_EN.md">English</a> | <b>简体中文</b>
</p>

<p>
  链选是一款 LSPosed 模块。在 QQ、微信、Telegram 等应用里点链接时，选择用哪个应用打开。<br/>
  复制分享文案后，轻点去向图标或通知就能跳转，访问码仍留在剪贴板里。
</p>

</div>

## 效果与界面预览

### 交互效果

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E7%82%B9%E5%87%BB%E5%BC%B9%E5%87%BA%E9%A1%B9.jpg?v=2" alt="液态玻璃链接菜单" width="240" /><br/>
      <sub><b>液态玻璃链接菜单</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E5%A4%8D%E5%88%B6%E8%B7%B3%E8%BD%AC-%E5%A4%A7%E5%B2%9B.jpg" alt="复制跳转 · 原生岛" width="240" /><br/>
      <sub><b>复制跳转 · 原生岛</b></sub>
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
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E9%A6%96%E9%A1%B5UI.jpg?v=2" alt="模块首页" width="240" /><br/>
      <sub><b>模块首页</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E5%BA%94%E7%94%A8%E8%AE%BE%E7%BD%AE%E9%A1%B5.jpg?v=2" alt="应用管理" width="240" /><br/>
      <sub><b>应用管理</b></sub>
    </td>
    <td align="center" width="33.3%">
      <img src="https://raw.githubusercontent.com/lp9258/LinkChoice/main/.github/assets/%E8%A7%84%E5%88%99%E8%AE%BE%E7%BD%AE%E9%A1%B5.jpg?v=2" alt="目标应用与规则管理" width="240" /><br/>
      <sub><b>规则管理</b></sub>
    </td>
  </tr>
</table>

---

## 核心功能

- **点击链接**　液态玻璃菜单从链接处展开，跟随来源应用的深浅模式。点选或滑动选择目标应用、内置打开、默认浏览器打开或复制链接。
- **直达内容页**　选择目标应用后，链选会尝试解析分享链接，直接打开歌曲、视频或笔记。支持的短链包括网易云音乐的 `163cn.tv` 和哔哩哔哩的 `b23.tv`。无法直达时，仍可用目标应用打开原链接。
- **复制跳转**　复制带链接和访问码的整段文案，匹配规则后轻点提示即可打开目标应用。原文和访问码保留在剪贴板里。
- **按应用排除**　可以让某个应用自行处理特定域名或含指定关键词的链接。排除只影响点击，复制时仍按复制规则匹配。
- **外观**　提供 12 套主题色，默认使用「北境极光」。桌面图标随主题色切换，LSPosed 模块图标始终使用「北境极光」。底栏可悬浮或固定。

## 快速上手

需要 Android 8.1 或更高版本，以及支持现代 Xposed API 101 或更高版本的框架。链选面向 API 102 构建。

1. 安装链选，在 LSPosed 中启用模块。只将需要识别点击或复制操作的应用（如 QQ、微信）加入作用域。也可以在链选「应用」页打开对应开关，再到 LSPosed 通知中确认。
2. 在 **首页 → 同步云端规则** 获取规则，或自行新建点击、复制规则。安装包不内置跳转规则，首次打开时「启用规则」显示 `0/0` 属于正常现象。
3. 重启刚加入作用域的来源应用。更新模块后也请重启来源应用。可在 **设置 → 链接试验台** 检查匹配结果和菜单。

例如，从 QQ 打开 GitHub 链接时，QQ 是**来源应用**，需要加入作用域。GitHub 是**目标应用**，安装好并配置规则即可。

| 想要的效果 | 配置方法 |
| :--- | :--- |
| 点击 GitHub 链接时可以选择 GitHub | 在 **规则 → 点击跳转** 为 GitHub 添加 `github.com` |
| 复制含访问码的分享文案时提示打开 115 生活 | 在 **规则 → 复制跳转** 为 115 生活添加 `115cdn.com && 访问码` |
| QQ 频道链接仍由 QQ 处理 | 在 **应用 → QQ** 添加排除域名 `pd.qq.com` |
| 调整「复制链接」等选项的位置 | 打开 **设置 → 弹出项排列顺序** |

## 复制后如何提示

在 **设置 → 点击与复制 → 弹出方式选择** 中可以看到当前设备支持的选项。去向图标和普通通知都可选，系统支持时还会显示原生岛或实时通知中的一种。

| 方式 | 使用体验 |
| :--- | :--- |
| 去向图标 | 默认显示在前摄下方，无法识别前摄位置时在顶部居中。可调整大小和显示时长，选择「自定义」后以屏幕中心为原点调整位置，支持贴边定位和实时预览。 |
| 普通通知 | 点通知打开目标应用，超时自动收起。 |
| 原生岛 | 适用于支持相应焦点通知协议的小米澎湃系统。轻点打开应用，部分机型支持下拉打开小窗。 |
| 实时通知 | 适用于支持实时通知的 Android 16 及以上设备。倒计时是否出现在状态栏由系统决定，未开启实时通知权限时使用普通通知。 |

使用通知类提示时，请在弹出方式下方的「原生岛权限」或「复制通知权限」中按提示检查通知、焦点通知或后台自启动。小米用户如需同时使用系统复制建议，可在「应用」页开启「小米复制建议」（`com.xiaomi.aicr`）。

## 规则与隐私

- **云端同步**　手动同步会新增、更新和移除云端规则及相应的点击排除项。自定义规则独立保存，云端规则的匹配条件不变时保留原开关状态。在 **设置 → 云端规则源** 可选择 GitHub 或国内加速源（`gh-proxy.com`）。
- **组合匹配**　复制规则中用两个空格或两侧带空格的 ` && ` 分隔关键词。所有关键词都要出现，顺序不限，可以跨行。
- **重启应用**　在「应用」页长按来源应用，选择「重启」即可在后台重启。首页「一键刷新」会批量停止你确认的应用，之后需手动打开。这两项操作需要 Root，请先保存草稿。
- **隐私**　链选只在作用域应用位于前台时匹配复制内容，跳过标记为敏感的内容。匹配在本机完成，不轮询剪贴板，不保存或上传复制原文。同步规则、检查更新及解析部分短链会访问相应服务。打开「贡献者」时会向酷安请求公开昵称和头像，失败时显示缓存或随包资料。

<details>
<summary><b>从源码构建</b>（JDK 17 · Android SDK 35 · Build Tools 35.0.0）</summary>

可以用 Android Studio 打开项目，也可以在根目录运行 `build_local.py` 构建签名 APK。脚本首次运行时会下载并校验 Kotlin 2.0.21 编译工具及依赖。运行前请将签名口令写入环境变量 `LINKCHOICE_KEY_PASSWORD`。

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
- [1812z / HyperIsland](https://github.com/1812z/HyperIsland) · 小米焦点通知与原生岛适配思路
- [ssuper1 / superMi](https://github.com/ssuper1/superMi)（复制Mi达） · 悬浮图标快捷跳转交互参考
- [SoL01St / exlinkdev](https://github.com/SoL01St/exlinkdev) · 链接规则与应用跳转设计参考
- [LSPosed](https://github.com/LSPosed/LSPosed) & [libxposed](https://github.com/libxposed/api) · 模块框架与现代 Xposed API

## 项目资源

[项目源码](https://github.com/lp9258/LinkChoice) · [云端规则](https://github.com/lp9258/LinkChoice/blob/main/rules/linkchoice.json) · [LSPosed 模块仓库](https://github.com/Xposed-Modules-Repo/io.github.lp9258.linkchoice)
