# TVDesk
本程序AI编写， 为离线电视提供简易电视桌面、时间显示、 时间翻页时钟屏保 、可以设置闹钟、快捷播放视频
一个极简的 Android TV 桌面（Launcher），面向电视遥控器操作设计。

当前版本：**v2.9**（Android 4.4 / API 19 及以上；另提供 Android 4.3 / API 18 兼容包）

## 功能

- 翻页时钟屏保（支持秒显、增强翻页动画）、农历显示
- 时间来源：系统时间 / SNTP 网络时间 / 自定义时间与日期
- 开机自启、空闲自动屏保
- 信号源选择（运行时探测电视系统入口）
- 定时播放音乐，最多 5 组，内置《渔舟唱晚》MP3
- 独立定时播放设置页
- 本地视频播放器：多磁盘 / U 盘扫描，选片全屏播放，播完自动退出；「全部应用」首位提供「本地视频」快捷入口
- 局域网共享视频：扫描局域网文件共享服务（SMB2/3 / DLNA，按服务器去重）、SMB 手动连接（支持用户名密码）、连接历史一键重连（长按删除），凭据 AES 加密保存到本地；从扫描结果进入时手机扫码免填服务器地址，也支持屏幕字符键盘输入；支持 H.265 以外常见编码
- 自动更新：检查 GitHub 最新版本并下载安装，优先使用 gh-proxy.com 加速镜像、失败回退直连，下载后校验 APK 签名
- 桌面图标显示 / 隐藏 / 移动排序管理（长按图标可移动位置或隐藏）
- 主页守护：按遥控器「桌面」键拉回 TVDesk（TCL 等固件适用，已适配宾馆模式）
- 配置本地 JSON 备份，断电 / 清数据后自动恢复

## 发布包

所有编译好的 APK 都放在 [GitHub Releases](https://github.com/junjie-888/TVDesk/releases) 里，可直接下载，不存放在 `main` 分支。

| 文件 | 说明 |
| --- | --- |
| `TVDesk-v2.9.apk` | 通用包，声明 HOME 入口，适用于允许第三方桌面的设备（Android 4.4+） |
| `TVDesk-v2.9-tcl.apk` | TCL 专用包，不声明 HOME，配合「主页守护」使用（Android 4.4+） |
| `TVDesk-v2.9-4.3.apk` | Android 4.3（API 18）兼容通用包，供 MiTV2 等 4.3 老电视使用 |
| `TVDesk-v2.9-4.3-tcl.apk` | Android 4.3 兼容 TCL 专用包，不声明 HOME |

四个包均为自签名，包名 `com.tvdesk.desk`。

## 真机测试截图（小米电视2 / TCL 电视）

在小米电视2 上实测 v2.7-4.3 包：隐藏用户安装的 6 个第三方应用图标（电视直播 Pro、小草助手TV版、影视仓V3、云视听极光、fnOSTV、NewTV极光），桌面由 17 个应用降为 11 个系统应用，并验证「管理桌面图标」恢复/再隐藏可逆、配置备份 `config_backup.json` 正常写入。

| 截图 | 说明 |
| --- | --- |
| ![管理页已隐藏](screenshots/02-icon-manager-hidden.png) | 管理桌面图标页，显示 11/17，第三方应用标记为「已隐藏」 |
| ![隐藏后首页](screenshots/03-home-after-hide.png) | 隐藏后首页，共 11 个应用，仅剩系统应用 |
| ![管理页正常](screenshots/04-icon-manager-ok.png) | 管理桌面图标页正常打开（显示 17/17） |

### 屏保（小米电视2）

| 截图 | 说明 |
| --- | --- |
| ![翻页时钟屏保](screenshots/05-mi-screensaver.png) | 翻页时钟屏保，含日期、农历与技术支持信息 |

### TCL 电视（Amlogic p34a5 / Android 5.1.1，v2.7 TCL 专用包）

升级到 v2.7 TCL 专用包后隐藏 10 个用户安装的第三方应用，桌面由 11 个应用降为 1 个系统「设置」应用。

| 截图 | 说明 |
| --- | --- |
| ![隐藏后首页](screenshots/07-tcl-after-hide.png) | 隐藏后首页，共 1 个应用（仅系统设置） |

## 目录结构

```
tvdesk/                 Android 项目源码与构建脚本
  AndroidManifest.xml
  build.bat             一键构建脚本（需 JDK 17 + Android SDK）
  src/                  Java 源码
  res/                  布局、图片、内置音乐
  preview.py            界面效果预览生成脚本
安装TVDesk.bat          一键安装 / 授权 / 启动脚本
使用说明.md             完整功能说明、真机验证记录、装机验证清单
```

## 构建

需要 JDK 17、Android SDK（build-tools 30.0.3 + platform android-30）。
修改 `tvdesk/build.bat` 顶部的 `SDK` / `JAVA_HOME` / `PYTHON` 路径后，在 `tvdesk/` 下执行：

```bat
build.bat
```

构建流程：`aapt2 compile → aapt2 link → javac → d8 → 打包 classes.dex → zipalign → apksigner`。

## 安装

Windows 上直接双击 `安装TVDesk.bat`，或按 `使用说明.md` 中的手动步骤操作。
注意：仓库不包含 adb 工具，脚本默认使用 `%~dp0.tools\platform-tools\adb.exe`；
请自行准备 adb 并修改脚本中的 `ADB` 路径，或换成 PATH 中的 adb。
从旧版本升级时，若签名不同需要先卸载旧版。

## 已知限制

- 小米 MIUI 将默认桌面写死在系统层，无法设为默认桌面
- TCL 固件拒绝安装任何声明 HOME 的应用，因此提供专用包 + 无障碍守护方案
- v2.7 起重新支持 Android 4.4（API 19）及以上
# 电视桌面 TVDesk v2.9

一个极简的 Android TV 桌面（Launcher），带翻页时钟屏保（支持秒显、增强翻页动画）、**农历**、信号源选择、时间来源切换（系统/网络/自定义）、自定义日期、定时播放音乐、**本地视频播放器 + 局域网共享（SMB/DLNA/扫码）**、**自动更新**、桌面图标显示/隐藏/移动排序管理、配置本地备份、开机时间未同步保护，支持开机自启。

- **v2.9**：局域网共享升级到 **SMB2/3**（私有命名空间打包 jcifs-ng，规避小米电视2 系统内置 SMB1 库冲突），新增**扫描局域网文件共享服务**（按 IP 去重）、**连接历史**（一键重连 / 长按删除，密码 AES 加密）、**扫码免填服务器地址**、修复 SMB 地址规范化 bug

- **v2.8**：新增**自动更新**（检查 GitHub Releases，优先 `gh-proxy.com` 加速镜像、失败回退直连，下载后校验 APK 签名）；本地视频新增**局域网共享**（DLNA 自动扫描、SMB 手动连接与用户名密码、AES 加密保存凭据、手机扫码/屏幕字符键盘输入）、**多磁盘 / U 盘扫描**；「全部应用」首位加入「本地视频」快捷图标；增强翻页时钟屏保翻页动画；适配 Android 4.3（API 18）兼容包

> **支持 Android 4.4（API 19）及以上系统**（minSdk / targetSdk = 19 / 19）。v2.4~v2.6 曾把基线抬高到 5.0 / 7.0，v2.7 撤销该限制，重新向下兼容到 4.4。

- 通用包：`TVDesk-v2.7.apk`（约 1.2 MB，含主屏幕入口；内置正式录音版《渔舟唱晚》MP3）
- TCL 专用包：`TVDesk-v2.7-tcl.apk`（同功能，**不声明 HOME**；TCL 固件只认这个）
- TCL 包名 `com.tvdesk.desk`，小米包名 `com.tvdesk.launcher`（见第十二、十三节）
- **v2.5**：minSdk / targetSdk 提升到 **24 / 24**（Android 7.0+）；新增**本地视频播放器**（扫盘选片、全屏播放、播完自动退出）、**桌面图标显示/隐藏**（长按图标隐藏，菜单里「管理桌面图标」恢复）、**主页守护快捷开关**（MENU 一键切换）+「守护始终回主页」策略、**定时播放独立设置弹窗**、**配置本地 JSON 备份**（断电/清数据后自动恢复）
- **v2.4**：minSdk / targetSdk 从 18 / 19 提升到 21 / 21，全面转向 Android 5.0+
- **v2.3**：内置曲目换成正式录音版《渔舟唱晚》（MP3 / 70 秒），替换掉之前合成的 WAV；旧版残留的 `builtin_yuzhou.wav` 缓存会自动清理
- **v2.2**：屏保日期字号放大（23sp→40sp）、新增 `POWER BY JUNJIE` 署名、新增**桌面键守护**（TCL 上按遥控器「桌面」键能回到本应用，见第十四节）
- v2.1 内置《渔舟唱晚》+ 定时播放支持 1~5 组；v2.0 修复设置页首个焦点与试听页返回键；v1.8 新增农历显示；v1.7 新增主屏幕入口，可出现在系统「主屏幕切换」列表里（见第二节）
- v1.3 起网络时间功能需要联网权限（INTERNET），仅在使用「网络时间」时才会发起 NTP 请求
- v1.6 起读取音乐文件需要 `READ_EXTERNAL_STORAGE`（安装时自动授予，Android 6 以下无运行时弹窗）
- 源码与构建脚本：`tvdesk/`

---

## 一、真机验证结果

> 以下是 **v2.3 及更早版本在 Android 4.3 上的历史验证记录**，仅作参考。
> v2.7 起重新支持 Android 4.4（API 19）及以上；4.3（API 18）仍不在支持范围内。

已在 **小米电视2 49 英寸（MiTV2-49，Android 4.3 / API 18 / 320dpi）** 上通过 `adb` 安装并实测：

| 项目             | 结果                    |
| -------------- | --------------------- |
| 安装             | ✅ Success             |
| 桌面启动、应用列表、焦点移动 | ✅ 正常，读到 15 个应用        |
| MENU 菜单        | ✅ 正常                  |
| 翻页时钟屏保         | ✅ 正常，按任意键返回桌面         |
| 设置页            | ✅ 正常                  |
| 运行日志           | ✅ 无 FATAL EXCEPTION   |
| 设为默认桌面         | ❌ 系统不允许（见下节）          |
| 信号源选择（v1.2）    | ⏳ 已实现并编译通过，等电视开机后装机实测 |

> v1.2 在 v1.1 基础上只新增了「信号源」，其余功能代码未改动。

**v1.4 已在 TCL 55V2（<电视IP>，Android 5.1.1）实测通过：**

| 项目 | 结果 |
| --- | --- |
| 翻页时钟显示秒（HH:MM:SS，冒号随秒闪烁） | ✅ 桌面与屏保均正常 |
| 时间来源 → 网络时间（SNTP 同步） | ✅ 同步成功，行内显示「已同步」 |
| 时间来源 → 自定义时间（时/分调整） | ✅ 调整后桌面/屏保时钟同步变化 |
| 切回系统时间 | ✅ 恢复正常走时 |

**v1.5 新增：开机时间未同步保护（TCL 55V2 实测）**

这台电视没有电池 RTC，冷启动时系统时间会短暂回到 **1970-01-01 08:00**，桌面原本会把这个错误时间直接显示出来。

v1.5 的处理：

- `TimeSource.isValid()`：小于 2020-01-01 的时间一律视为「未同步」
- 时间无效时：桌面/屏保隐藏翻页时钟，顶栏显示「同步中…」，不再出现 1970 或 1 月 1 日
- 同时每 10 秒重试一次 SNTP（网络时间），同步成功后立刻恢复正确显示
- 已缓存的网络时间会在下次开机时优先使用（若缓存本身仍有效）
- 时间恢复正常后自动切回原本的「时间来源」设置，不影响用户选择

| 项目 | 结果 |
| --- | --- |
| 正常开机（时间已同步） | ✅ 08:47:25 / 10月24日 正常显示 |
| 时间无效时的显示 | ✅ 隐藏时钟 + 「同步中…」，无 1970 日期 |
| 电视系统时间格式 | ✅ 已 `settings put system time_12_24 24` 固定 24 小时制 |

**v1.6 新增：自定义日期 + 定时播放音乐**

| 项目 | 结果 |
| --- | --- |
| 自定义日期（年/月/日） | ✅ 实测：改到 2026-02-17 显示「农历正月初一」 |
| 定时播放音乐（选文件 / 定时 / 时长 / 试听） | ✅ 实测全流程通过（见六附三） |
| 桌面日期显示改为带年份 | ✅ 代码已改（`2026年10月24日`） |

> 本版本改动集中在设置页与两个新页面，旧功能代码未动；电视当前不在线（`<电视IP>` ping 不通），
> 装机后按第十节末尾的验证清单逐项确认即可。

**v1.7 新增：主屏幕切换支持**

| 项目 | 结果 |
| --- | --- |
| `HomeEntryActivity` 声明 `MAIN + HOME` | ✅ 已编译进包（`aapt dump xmltree` 已确认） |
| 与 `LAUNCHER` 分离，规避 TCL 安装校验 | ✅ 小米电视安装 Success；TCL 待确认 |
| 设置页「设为默认桌面」显示当前状态 | ✅ 已是默认桌面 / 未设为默认 · 共 N 个可选 / 不支持 |
| 跳转系统「主屏幕」设置页 | ✅ 三级回退（标准入口 → 扫设置应用 → HOME 选择器） |

**v1.8 新增：农历显示**

| 项目 | 结果 |
| --- | --- |
| `Lunar.java`（1900-2100 农历换算，纯 Java 无依赖） | ✅ 与参考实现逐日比对 **4018 天零差异** |
| 桌面左下角农历行 | ✅ 代码已改（`农历九月十九`） |
| 屏保日期行农历 | ✅ 代码已改（`2026年10月28日 ｜ 星期三 ｜ 农历九月十九`） |
| 设置页「显示农历」开关 | ✅ 默认开启，可关闭 |
| 真机显示 | ✅ 桌面/屏保均正常显示农历 |

**v2.2 新增：桌面键守护 + 屏保字号 + 署名（TCL 55V2 实测）**

TCL 55V2（Amlogic p34a5 / Android 5.1.1 / `AOSP on p34a5`）本次全部实测通过：

| 项目 | 结果 |
| --- | --- |
| 屏保日期字号（23sp → 40sp） | ✅ `2026年10月28日` 明显放大，星期/农历同步放大到 28sp |
| `POWER BY JUNJIE` 署名 | ✅ 屏保左下角（TV DESK 下方）、桌面底栏右侧均有显示 |
| 按遥控器「桌面」键回到本应用 | ✅ 1 秒内拉回（见第十四节） |
| 定时音乐播放中按「桌面」键 | ✅ 拉回播放页，音乐不中断 |
| 屏保中按「桌面」键 | ✅ 退出屏保回到桌面 |
| 设置页「桌面键守护」开关 | ✅ 显示「已开启」，关掉后按桌面键确实回到 TCL 桌面 |
| 内置《渔舟唱晚》播放 | ✅ 标题/「正在播放」/倒计时正常，无解码错误 |
| 升级安装（v1.5 → v2.2） | ⚠️ 需先卸载旧版，见第十三节 |

**v2.3：内置曲目换成正式录音（未上机测试）**

之前内置的《渔舟唱晚》是脚本合成的古筝音色（116 秒 WAV / 4.9 MB），v2.3 换成用户提供的
正式录音版（MP3 / 128kbps / 44.1kHz / 立体声 / 70.5 秒 / 1.1 MB），APK 体积从 5.25 MB 降到 1.21 MB。

| 项目 | 状态 |
| --- | --- |
| 替换 `res/raw/yuzhou.wav` → `res/raw/yuzhou.mp3` | ✅ 已替换，aapt2 按 STORED 打包（`compress_type=0`，1152799 字节） |
| `R.raw.yuzhou` 资源项 | ✅ 仍指向 `res/raw/yuzhou.mp3`，源码无需改引用名 |
| `MusicSource.BUILTIN_FILE` / `BUILTIN_SIZE` | ✅ 改为 `builtin_yuzhou.mp3` / `1152799L`（dex 里 `const-wide/32` 已核对） |
| 旧版 `builtin_yuzhou.wav` 缓存 | ✅ `ensureBuiltin()` 里自动删除，省回约 5 MB |
| 实际播放效果 | ⏳ 按要求**未上机测试** |

## 二、主屏幕切换（v1.7 新增）

### 2.1 为什么之前「主屏幕切换列表」里看不到

v1.2 为了让 TCL 固件能装上，把 `android.intent.category.HOME` 从 manifest 里**删掉**了。
后果是系统认为本应用不是桌面，`queryIntentActivities(MAIN + HOME)` 枚举不到它，
所以电视的「设置 → 主屏幕 / 桌面」列表里只有 TCL 自带桌面。

### 2.2 v1.7 的做法

新增一个**独立**的 `HomeEntryActivity`（继承 `HomeActivity`，界面逻辑零重复），
只在它上面声明 `MAIN + HOME`，`LAUNCHER` 仍然留在 `HomeActivity` 上：

```xml
<!-- 普通应用入口 -->
<activity android:name=".HomeActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>

<!-- 主屏幕入口：只有 HOME，没有 LAUNCHER -->
<activity android:name=".HomeEntryActivity" ...>
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.HOME" />
    </intent-filter>
</activity>
```

- 拆成两个 Activity 是为了避开 v1.2 踩到的坑：**HOME 与 LAUNCHER 写在同一个 intent-filter 里时，
  TCL 固件会拒绝安装**（报 `INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES`，错误码有误导性）
- 应用列表里仍然只有一个「电视桌面」图标（只有带 LAUNCHER 的组件才会出现在桌面图标里）
- 系统按 HOME 时启动的是 `HomeEntryActivity`，界面与 `HomeActivity` 完全一致

### 2.3 怎么切换

1. **电视侧**：设置 → 主屏幕 / 桌面 / 默认应用 → 选择「电视桌面」
2. **TVDesk 侧**：设置页「设为默认桌面」行，行尾会显示当前状态
   - `已是默认桌面` / `未设为默认 · 共 N 个可选` / `不支持`
   - 点击后会依次尝试：系统「主屏幕设置」页 → 扫描设置类应用里名字带 home/launcher/desktop 的页面 → HOME 选择器

### 2.4 固件限制（重要）

| 设备 | 能否设为默认桌面 |
| --- | --- |
| 小米电视2（MIUI） | ❌ 桌面写死在系统层，`mHomeProcess` 恒为 `com.mitv.tvhome`，无 root 改不了 |
| TCL 55V2（Amlogic） | ❌ 固件直接拒绝安装任何声明了 HOME 的包（v2.2 已改用「桌面键守护」绕过，见第十四节） |

TCL 的安装校验会拦带 HOME 的应用，`activity-alias` 声明同样被拦，报的都是
`INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES`（错误码有误导性，与证书无关）。
v2.2 起 `安装TVDesk.bat` 会先试通用包、失败自动改装 `TVDesk-v2.5-tcl.apk`，
再用 adb 授权无障碍服务来实现「按桌面键回本应用」，不会导致应用不可用。

> 结论：能不能切换，最终取决于固件策略。应用侧已经把能做的都做了（声明入口 + 状态显示 + 跳转入口）。

## 二附、小米电视的默认桌面限制（历史记录）

这台小米电视把桌面**写死在系统层**，第三方桌面无法设为默认：

- `mHomeProcess` 恒为 `com.mitv.tvhome`（小米电视桌面）
- 「应用信息 → 默认启动」显示 **「无默认设置」**，且「清除默认设置」按钮是**灰色不可点**
- 设备无 root（`ro.secure=1`，无 su），无法用 `pm` 命令修改

**结论：按遥控器 HOME 键会一直回到小米桌面，这是 MIUI 的限制，不是本应用的问题。**

因此「开机自动运行」只能靠开机广播实现，见下节。

## 三、安装

**推荐直接双击 `安装TVDesk.bat`**，它会依次完成：安装（通用包失败自动换 TCL 包）→ 授权桌面键守护 → 推送测试音乐 → 启动桌面。

手动安装（TCL 55V2）：

```bash
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v2.5-tcl.apk      # TCL 必须用这个包
adb shell settings put secure enabled_accessibility_services \
    com.tvdesk.desk/com.tvdesk.desk.HomeGuardService
adb shell settings put secure accessibility_enabled 1
```

若在**允许第三方桌面**的设备（如小米部分型号、AOSP 盒子）上，装 `TVDesk-v2.5.apk` 即可，
不需要授权无障碍。

> **升级注意**：TCL 上如果之前装过 v1.5 或更早版本，直接 `install -r` 会报
> `INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES`（老包的签名和现在的不一致），
> 需要先 `adb uninstall com.tvdesk.desk` 再装。卸载会清掉设置页里的配置。

或把 APK 拷到 U 盘，插到电视上用文件管理器安装（TCL 上请用 `-tcl` 包）。

装好后从**应用列表**里打开「电视桌面」（图标是深色翻页时钟）。

## 四、开机自启机制

1. 监听 `BOOT_COMPLETED` / `QUICKBOOT_POWERON` 广播，收到后拉起桌面
2. **开机后 8 秒、20 秒各重试一次**（部分定制系统会吞掉开机瞬间的 Activity 启动）
3. 重试带安全判断：**只有当前停留在桌面类应用上时才接管**，如果你已经在看视频/播放器，绝不会把你拽出来

如果开机后没有自动进入本桌面，说明 MIUI 拦截了第三方应用的开机自启，可检查：  
`小米电视设置 → 通用设置 → 应用/自启动管理`（不同版本路径不同），看是否有本应用的自启动开关。

## 五、遥控器按键

| 按键   | 桌面                              | 屏保   |
| ---- | ------------------------------- | ---- |
| 方向键  | 移动焦点                            | 退出屏保 |
| OK   | 打开应用 / 确认                       | 退出屏保 |
| MENU | 打开菜单（信号源 / 屏保 / 设置 / 默认桌面 / 刷新） | 退出屏保 |
| BACK | 不响应（防误退出）                       | 退出屏保 |
| HOME | 由系统接管，回小米桌面                     | 退出屏保 |

长按 OK：打开该应用的系统「应用信息」页。

顶部右上角新增 **「信号源」** 按钮，一键进信号源选择页，见第七节。

## 六、设置项

| 项目       | 说明                              |
| -------- | ------------------------------- |
| 开机自动启动   | 关闭后不响应开机广播                      |
| 空闲自动进入屏保 | 开关                              |
| 屏保等待时间   | 1 / 3 / 5 / 10 / 20 / 30 分钟循环切换 |
| 显示秒数     | 开启后翻页时钟显示 HH:MM:SS 六位，冒号随秒闪烁；关闭为 HH:MM |
| 显示农历     | 桌面左下角与屏保显示农历月日（默认开启，见六附四） |
| 时间来源     | 系统时间 / 网络时间 / 自定义时间 循环切换（见第七节） |
| 自定义时间·时/分 | 仅「自定义时间」模式出现，左右键 ∓1，OK +1 |
| 自定义日期·年/月/日 | 仅「自定义时间」模式出现，左右键 ∓1 年/月/日，OK +1 |
| 定时播放音乐   | 开关；开启后出现「定时组数 / 播放时长 / 立即试听」+ 每组的「时 / 分 / 音乐」（见六附三） |
| 播放时间·时/分 | 每天在这个时刻自动播放 |
| 播放时长     | 1 / 3 / 5 / 10 / 15 / 30 / 60 分钟循环切换 |
| 选择音乐     | 打开音乐选择页，扫描电视存储与 U 盘中的音频文件 |
| 桌面键守护（v2.2） | 无障碍服务开关；开启后按遥控器「桌面」键会被拉回本应用，显示「已开启 / 已关闭 / 需要授权」（见第十四节） |
| 立即试听     | 立刻按设定时长播放一次，按任意键停止 |
| 立即进入屏保   | 手动预览屏保                          |
| 设为默认桌面   | 跳转系统默认桌面设置（本机无效，见第二节）           |
| 关于       | 版本信息                            |

设置页按键：**左右键** 调节行是 −1 / +1，开关行直接切换；**OK** 递增 / 确认。

## 六附、时间来源（v1.4 新增）

「时间来源」在设置页按 OK 循环切换，共三档：

| 模式   | 行为                                             |
| ---- | ---------------------------------------------- |
| 系统时间 | 直接用系统时钟（默认）                                    |
| 网络时间 | 通过 SNTP（cn.pool.ntp.org / ntp.aliyun.com / pool.ntp.org / time.windows.com）同步，成功后每 30 分钟自动重同步；同步失败自动回退系统时间，行内会显示「已同步 / 回退系统」 |
| 自定义时间 | 以当前时刻为基准，用「自定义时间·时 / 分」两行调出目标时间，之后时钟从该时刻继续正常走动 |

三种模式下桌面顶栏时间、翻页时钟、屏保时钟统一走 `TimeSource`，实时生效。

## 六附二、自定义日期（v1.6 新增）

「时间来源」切到 **自定义时间** 后，设置页会出现 5 行可调项：

| 行 | 左右键 | OK |
| --- | --- | --- |
| 自定义时间 · 时 | −1 / +1 小时 | +1 小时 |
| 自定义时间 · 分 | −1 / +1 分钟 | +1 分钟 |
| 自定义日期 · 年 | −1 / +1 年 | +1 年 |
| 自定义日期 · 月 | −1 / +1 月 | +1 月 |
| 自定义日期 · 日 | −1 / +1 天 | +1 天 |

- 实现方式是保存「相对系统时间的偏移量」（`custom_offset_millis`），所以改完日期后时间仍然正常走动
- 年/月/日/时/分共用同一个偏移量，调整任意一项都会立刻反映到桌面、顶栏、屏保
- 月末/闰年由 `Calendar.add()` 自动收敛（例如 1 月 31 日 +1 月 → 2 月 28/29 日）
- 桌面顶栏与左下角日期已改为带年份显示（`2026年10月24日`），方便确认自定义日期是否生效

> 想恢复真实时间：把「时间来源」再按一次切回「系统时间」即可，自定义偏移量会保留但不生效。

## 六附三、定时播放音乐（v1.6 新增，v2.1 起支持多组 + 内置曲目）

设置页「定时播放音乐」按 OK 开启后，展开以下行：

| 行 | 说明 |
| --- | --- |
| 定时组数 | 1 ~ 5 组，左右键增减；每组一个独立闹钟 |
| 播放时长（全部组） | 1 / 3 / 5 / 10 / 15 / 30 / 60 分钟，默认 10 分钟，所有组共用 |
| 立即试听 | 播放第一个已选曲的组 |
| 第 N 组 · 时 / 分 | 这一组每天触发时刻，左右键 ±1 |
| 第 N 组 · 音乐 | 这一组用哪首曲子，进入选择页 |

> 开启开关时会自动给还没选曲的组填上内置的《渔舟唱晚》，不用每组都手动选一遍。

**多组的实现要点（v2.1）**

- 每组一个独立的 `PendingIntent`，靠 `requestCode`（`20261024 + 组号`）区分。
  注意 extras 不参与 `PendingIntent` 的身份判断，只靠 extras 区分会让多组互相覆盖、最后只剩一个闹钟。
- `MusicScheduler.schedule()` 先取消全部 5 个组的闹钟再按当前组数重排，减组后不会残留旧闹钟。
- 闹钟触发后 `MusicAlarmReceiver` 只重排**这一组**（`scheduleGroup`），不打扰其他组。
- 配置里第 0 组沿用老键名（`music_hour` / `music_path` …），第 1~4 组用带后缀的键名，
  老用户升级后原来那组配置自动延续。

**内置曲目（v2.3 换成正式录音）**

- 《渔舟唱晚》已打进 APK：`res/raw/yuzhou.mp3`（1.1 MB，MP3 / 128kbps / 44.1kHz / 立体声 / 70.5 秒）。
- 选择页最上面固定是「渔舟唱晚（内置曲目）」，不依赖 U 盘或外部存储。
- 播放时优先用 `openRawResourceFd()` 拿 fd 直接播——`res/raw` 里的 mp3 是 STORED（不压缩）的，
  能拿到偏移量，不用先把文件解到磁盘，播放页启动不会卡。
  万一哪天资源被压成 DEFLATE，会自动退回「解压到私有目录再播」的兜底路径。
- 配置里只存标记 `builtin:yuzhou`，不存绝对路径，所以覆盖安装、清缓存都不会失效。
- 换音频后必须同步改 `MusicSource.BUILTIN_SIZE`（当前 `1152799`），否则每次播放都会重解一遍。

**真机实测（小米电视2，v2.0 单组版）**

| 项目 | 结果 |
| --- | --- |
| 开关开启后展开各行 | ✅ |
| 未选文件时开启 → 提示「请先选择音乐文件」 | ✅ |
| 选择音乐页列出 `/sdcard/Music/test_music.wav` | ✅ |
| 选中后标题行更新 | ✅ |
| 立即试听：全屏页 + 倒计时（09:56 → 09:36） | ✅ |
| 播放期间音频焦点占用 1，结束后归 0 | ✅ |
| 到时长自动停止并退出（1 分钟档实测） | ✅ |
| **定时触发**：设 19:23 → 19:23:00 从桌面自动弹出播放页 | ✅ |
| 试听页按 BACK 回到设置页（v2.0 修复） | ✅ |

> v2.1 的内置曲目播放已在 TCL 55V2（Android 5.1.1）实测通过：
> 「立即试听」后显示「正在播放」、倒计时从 09:55 正常递减，说明 `openRawResourceFd()`
> 拿 STORED 资源直接喂 MediaPlayer 这条路在 Android 5.1 上可用。
> 多组定时调度（两组错开触发）仍未在真机验证。
>
> v2.3 只是把资源从 wav 换成 mp3，走的是同一条 fd 路径；MP3 解码在 Android 5.1 上比 WAV 更成熟，
> 但按用户要求本次未上机复测。

**实现要点**

- 用 `AlarmManager.setExact(RTC_WAKEUP)` 每天定时，触发后由 `MusicAlarmReceiver` 拉起 `MusicPlayActivity`
- 时间基准走 `TimeSource`：如果桌面显示的是「自定义时间」，就按显示的时钟触发
- 播放页全屏显示曲目名与剩余时间，**按任意键停止**；到时长自动停止并退出
- 播放期间申请音频焦点（`STREAM_MUSIC`），结束后释放
- 重启后闹钟会被系统清空，`BootReceiver` 收到开机广播时会自动重排全部组

**选择音乐页**

- 最上面固定是内置曲目，其余优先用 `MediaStore` 查询（已入库的音频），查不到则直接递归扫描 `/sdcard` 与 `/storage/*`（深度 4 层，最多 500 个）
- 支持 `mp3 / m4a / aac / wav / flac / ogg / ape / wma`
- 选中后自动把「定时播放音乐」置为开启，并立刻重排闹钟
- 外部文件显示的是**绝对路径**，直接交给 `MediaPlayer.setDataSource(path)`，不依赖文件选择器权限

> 测试用音频：`tvconfig/test_music.wav`（40 秒合成旋律），推送到 `/sdcard/Music/` 即可用于试听。
> 注意：`adb push` 到中文文件名在 Windows 下会被截断，要先推成 ASCII 名再用 `adb shell mv` 改名。

## 六附四、农历显示（v1.8 新增）

桌面左下角与屏保日期行都会显示农历：

| 位置 | 效果 |
| --- | --- |
| 桌面 | `2026年10月28日` / `星期三` / **`农历九月十九`**（独立一行，15sp） |
| 屏保 | `2026年10月28日 ｜ 星期三 ｜ 农历九月十九` |
| 设置页 | 「显示农历」开关，默认开启；关闭后农历行自动隐藏（屏保的分隔线一起隐藏） |

**实现要点**

- 纯 Java 实现（`Lunar.java`），无第三方依赖，兼容 Android 4.3
- 数据表覆盖 **1900-2100** 年，每项 20 位：12 个月大小月 + 闰月月份 + 闰月天数
- 公历→儒略日（JDN）用纯整数运算，不受时区和夏令时影响
- 闰月显示为「闰六月初一」这种形式；月名用「正月 / 冬月 / 腊月」
- 按「年月日」缓存结果，每秒刷新的时钟不会重复做农历换算
- 额外提供 `ganZhi()`（丙午）、`zodiac()`（马）、`full()`（丙午年九月十九），当前 UI 只用月日

**正确性验证**

用同一套算法写了 Python 参考实现，把 `Lunar.java` 单独编译（它不依赖 Android），
对 **2020-01-01 ~ 2030-12-31 共 4018 天**逐日比对，月/日/闰月/干支/中文写法**零差异**。
另外核对了 2020-2030 年全部春节（均为正月初一）、2025/2026 中秋（八月十五）、2026 端午（五月初五）。

## 七、信号源选择（v1.2 新增）

电视桌面上多了 **「信号源」** 按钮（顶栏右上，设置按钮左边），MENU 菜单第一项也是它。  
按 OK 进入信号源页，用方向键选，OK 进入。

### 为什么不是「HDMI1 / HDMI2 / AV」写死的按钮

Android 4.3 **没有** `TvInputManager`（那是 5.0 才有的），系统不告诉应用有哪些输入口，  
各厂商的切换界面也各写各的。所以本应用改用**运行时探测**：

1. 先试 Android TV 标准入口 `com.android.tv.action.VIEW_INPUTS`
2. 再扫所有带图标的启动项，按类名/包名/显示名里的关键词打分  
   （`source` / `input` / `hdmi` / `信号源` / `输入源` / `信源` …）
3. 再试一批已知厂商的固定入口（小米、海信、创维、TCL、长虹、AOSP TV）
4. 以上都没结果时，自动跑一次**全 Activity 深度扫描**，连没有图标的系统内部页也捞出来

探测到的每一条都是「能打开信号源界面的入口」，点进去由电视自己弹源列表，这样不依赖具体机型。

### 页面上的东西

| 位置     | 说明                           |
| ------ | ---------------------------- |
| 列表     | 探测到的入口，按可信度排序；上次用过的排最前并标「上次」 |
| 「标准」标签 | 走的是 Android TV 标准 action     |
| 「推荐」标签 | 命中厂商固定入口                     |
| 重新探测   | 插拔设备或换输入后重扫一遍                |
| 打开系统设置 | 部分电视的输入源开关藏在系统设置里，兜底用        |

**按 MENU 键** 打开「信号源诊断」，会列出设备型号、系统版本、标准入口是否可用、  
以及每个探测到的入口的完整包名 + Activity 名 —— 万一某个入口点了没反应，把这个截图发我就能精准修。

### 注意

- 如果电视的源切换是**遥控器上的实体「信号源」键**直接唤起、系统里没有独立界面，  
  那么探测结果可能是空的。这种情况本应用没法凭空造一个入口，页面会提示你按遥控器那个键。
- 本应用**不申请任何危险权限**，也不发送模拟按键（普通应用没有 `INJECT_EVENTS` 权限，  
  发了也无效），所有切换都通过启动系统已有界面完成。

## 八、技术参数

| 项目               | 值                                                             |
| ---------------- | ------------------------------------------------------------- |
| minSdkVersion    | 19（Android 4.4 KitKat）—— v2.7 起支持 4.4 及以上                |
| targetSdkVersion | 19                                                            |
| 编译 SDK           | android-30                                                    |
| dex 格式           | 035（Dalvik 可加载）                                               |
| 屏幕适配             | 运行时把密度归一化到 320dpi（1080p→960×540dp，720p→853×480dp），两套分辨率共用同一布局 |
| 翻页动画             | 自定义 View 纯 Canvas 绘制，上下半页缩放翻折 + 阴影渐变，无第三方库；v1.3 起支持 6 位（HH:MM:SS）排版，超宽自动整体缩放 |
| 时间来源             | `TimeSource` 统一取时：系统 / SNTP 网络（30 分钟重同步，失败回退系统）/ 自定义偏移 |
| 自定义日期            | 与时间共用 `custom_offset_millis` 偏移量，`Calendar.add()` 处理月末/闰年收敛 |
| 定时音乐             | `AlarmManager.setExact` 每日触发 → `MusicAlarmReceiver` → `MusicPlayActivity`（MediaPlayer + 音频焦点），重启后由开机广播重排 |
| 主屏幕入口            | `<activity-alias>` 声明 `MAIN + HOME`，指向 `HomeActivity`；与 `LAUNCHER` 分离以规避部分固件的安装校验；TCL 专用包连这个也去掉，改用桌面键守护 |
| 内置曲目             | `res/raw/yuzhou.mp3`（MP3 / 128kbps / 44.1kHz / 立体声 / 70.5 秒 / 1152799 字节），aapt2 按 STORED 打包，播放时 `openRawResourceFd()` 直接喂 MediaPlayer；配置只存标记 `builtin:yuzhou` |
| 桌面键守护（v2.2）       | `HomeGuardService`（`AccessibilityService`）监听 `TYPE_WINDOW_STATE_CHANGED`，命中系统桌面就用 `PendingIntent.send()` 拉回；实测 1 秒内生效 |
| 农历               | `Lunar.java` 纯 Java 实现，1900-2100 数据表 + 儒略日换算，无第三方依赖；按天缓存 |
| 签名               | 自签名 v1(JAR)+v2，密钥 `tvdesk/keystore.jks`，口令（自设，不公开）        |

## 九、重新编译

需要 JDK 17、Android SDK（build-tools 30.0.3 + platform android-30），然后：

```bat
cd tvdesk
build.bat
```

路径在 `build.bat` 顶部可改（`SDK`、`JAVA_HOME`、`PYTHON`）。流程：  
`aapt2 compile → aapt2 link → javac → d8 → 打包 classes.dex → zipalign → apksigner`。

改界面后可运行 `python preview.py` 重新生成效果预览图。

## 十、已知限制

1. **默认桌面受固件限制**：小米 MIUI 硬编码、无 root，改不了；TCL 会拦带 HOME 的应用安装，
   v1.7 用「HOME/LAUNCHER 分离」规避，需装机确认（见第二节）
2. 开机自启能否生效取决于 MIUI 是否放行第三方开机广播，需重启实测
3. 桌面不响应 BACK 键，防止误退出；退出请按 HOME
4. 屏保保持屏幕常亮（用于看时间），不会自动息屏
5. 应用按拼音排序，不支持自定义排序
6. **信号源功能依赖电视系统里有可启动的入口**，若某个机型完全靠遥控器实体键唤起、系统无独立界面，则探测不到（见第七节）
7. **定时音乐到点时会全屏弹出播放页**，正在看视频时也会被打断（这是闹钟语义）；按任意键即可关闭
8. 音乐文件被移动/删除后播放会提示「音乐文件已不存在」，需重新选择

### v2.5 装机验证清单（本次未测试，下次上机按此逐项确认）

v2.5 抬高了 SDK 基线并新增四项功能，改动面较大，请逐项确认。

```bash
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v2.5-tcl.apk
adb shell dumpsys package com.tvdesk.desk | grep -E "versionName|targetSdk"
```

| 步骤 | 预期 |
| --- | --- |
| 安装（Android 4.4+） | 装得上；`versionName=2.7`、`targetSdk=19` |
| 安装（Android 4.3 及以下） | 报 `INSTALL_FAILED_OLDER_SDK`，明确拒绝（预期行为） |
| 设置页版本号 | 右上角显示 `v2.7`；关于页有「支持 Android 4.4+」 |
| **本地视频** | 桌面 MENU →「本地视频」，能扫出 U 盘/存储里的 mp4；选一个全屏播放，播完自动退回桌面 |
| 视频播放中按桌面键 | 守护触发时回到播放页（除非开了「守护始终回主页」） |
| **图标隐藏** | 桌面长按某应用 →「隐藏此图标」，图标消失；MENU →「管理桌面图标」能把它切回显示 |
| **主页守护切换** | 桌面 MENU →「主页守护：已开启/已关闭」一键切换；关掉后按桌面键回电视自带桌面 |
| 守护回主页策略 | 设置页「守护始终回主页」开启后，音乐/视频播放中按桌面键也直接回桌面 |
| **定时弹窗** | 设置页「定时播放音乐 · 设置」进入独立页，组数/时长/立即试听都在这一页 |
| **配置备份** | 改任意设置后，`/sdcard/Android/data/com.tvdesk.desk/files/config_backup.json` 会更新；清除应用数据后重启，配置自动恢复 |
| 原有功能 | 桌面键守护仍需无障碍授权（安装脚本自动开）；内置《渔舟唱晚》能播 |

### v2.2 装机验证清单（TCL 55V2 已全部通过）

```bash
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v2.5-tcl.apk          # TCL 只认这个；通用包会被固件拒绝
adb shell settings put secure enabled_accessibility_services \
    com.tvdesk.desk/com.tvdesk.desk.HomeGuardService
adb shell settings put secure accessibility_enabled 1
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 | 实测 |
| --- | --- | --- |
| 设置页版本号 | 右上角显示 `v2.2` | ✅ |
| 屏保日期 | `2026年10月28日` 明显放大（40sp），星期/农历 28sp | ✅ |
| 屏保左下角 | `TV DESK` 下方多一行 `POWER BY JUNJIE` | ✅ |
| 桌面底栏右侧 | 也有一行 `POWER BY JUNJIE` | ✅ |
| 设置页「桌面键守护」 | 显示「已开启」 | ✅ |
| 按遥控器「桌面」键 | 1 秒内回到本应用桌面 | ✅ |
| 定时音乐播放中按「桌面」键 | 回到播放页，音乐不中断 | ✅ |
| 屏保中按「桌面」键 | 退出屏保回桌面 | ✅ |
| 关掉「桌面键守护」再按「桌面」键 | 回到 TCL 自带桌面 | ✅ |
| 重新开启守护 | 又变回 1 秒拉回 | ✅ |
| 立即试听内置曲目 | 显示「正在播放」，倒计时递减 | ✅ |
| 冷启动电视 | 直接进入本应用（酒店模式 `persist.hotel.userapp`） | ✅ |

### v2.1 装机验证清单（小米电视未实测；TCL 上已验证内置曲目可播）

```bash
adb connect <电视IP>:5555
adb install -r TVDesk-v2.1.apk
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 |
| --- | --- |
| 设置页版本号 | 右上角显示 `v2.1` |
| 开启「定时播放音乐」 | 自动填入内置曲目，主行显示 `已启用 1 组 · 10 分钟` |
| 展开的行 | 定时组数 / 播放时长（全部组）/ 立即试听 / 第1组·时 / 第1组·分 / 第1组·音乐 |
| 「定时组数」按右键 | 变成 `2 组`，下面多出第2组的时/分/音乐三行 |
| 第2组·音乐 | 显示「渔舟唱晚」（自动填入内置曲目） |
| 立即试听 | 全屏页能出声，倒计时递减；内置曲目应从 `res/raw` 直接播，无卡顿 |
| 选择音乐页 | 第一项是「渔舟唱晚 / 内置曲目 · 已随应用打包」 |
| 把两组设成相差 2 分钟 | 两个时刻各弹出一次播放页，互不吞掉 |
| 组数改回 1 | 第2组的三行消失；等过原定时刻不应再触发 |
| 关机重启 | `BootReceiver` 重排后，所有组仍按时触发 |
| 检查闹钟 | `adb shell dumpsys alarm \| grep tvdesk` 应看到多条 `com.tvdesk.desk` |

### v2.0 装机验证清单（小米电视2 已全部通过）

```bash
adb connect <电视IP>:5555
adb install -r TVDesk-v2.1.apk
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 | 实测 |
| --- | --- | --- |
| 进入设置页 | 第一行「开机自动启动」带蓝色焦点框 | ✅ |
| 设置页版本号 | 右上角显示 `v2.0` | ✅ |
| 开启定时播放音乐 | 展开 5 行（时/分/时长/选择/试听） | ✅ |
| 选择音乐 → 选 `test_music.wav` | 标题行变 `07:00 · 10 分钟` | ✅ |
| 立即试听 | 全屏页，倒计时递减 | ✅ |
| 试听页按 BACK | **回到设置页**（v1.9 会直接退回桌面，v2.0 已修） | ✅ |
| 定时设为 19:23 | 19:23:00 自动弹出播放页 | ✅ |
| 播放满时长 | 自动关闭，音频焦点释放 | ✅ |

> v2.0 的两处修复：
> 1. **设置页首个焦点**：`focusFirstRowLater()` 用 `post` + `postDelayed(150/450ms)` 三次重试，确保列表渲染完成后第一行拿到焦点（v1.8 会出现焦点不在第一行、按键导航错位）。
> 2. **试听页返回键穿透**：原来在 `ACTION_DOWN` 就 `finish()`，随后的 `ACTION_UP` 落到恢复出来的设置页，而 Activity 默认在 `onKeyUp` 处理返回键，导致设置页被一起关掉。改为按下只停止播放、抬起才退出。

### v1.8 装机验证清单（电视上线后逐项确认）

```bash
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v2.1.apk          # 被拒则改用 TVDesk-v2.1-nohome.apk
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 |
| --- | --- |
| 桌面左下角 | 日期下方出现「农历九月十九」 |
| 屏保 | 日期行末尾出现「农历九月十九」 |
| 设置 → 显示农历 → 关闭 | 桌面与屏保的农历一起消失，屏保分隔线也隐藏 |
| 再次开启 | 农历恢复显示 |
| 自定义日期改成 2026-02-17 | 农历应显示「正月初一」 |
| 自定义日期改成 2026-09-25 | 农历应显示「八月十五」 |

### v1.7 装机验证清单（电视上线后逐项确认）

```bash
# 1) 安装（脚本会自动在 v1.7 失败时回退 v1.6）
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v1.7.apk

# 2) 确认本应用已进入系统桌面列表
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
#   期望输出里能看到 com.tvdesk.desk/.HomeEntryActivity

# 3) 启动
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 |
| --- | --- |
| 安装 v1.7 | `Success`；若报 `INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES` 说明固件仍拦 HOME，用 v1.6 |
| 桌面列表查询 | 输出包含 `com.tvdesk.desk/.HomeEntryActivity` |
| 电视「设置 → 主屏幕」 | 列表里出现「电视桌面」 |
| 选中并回到首页 | 按 HOME 进入 TVDesk 而不是 TCL 桌面 |
| TVDesk 设置页「设为默认桌面」行 | 显示 `已是默认桌面` |
| 应用列表图标 | 仍然只有一个「电视桌面」 |

### v1.6 装机验证清单（电视上线后逐项确认）

```bash
# 1) 安装
adb connect <电视IP>:5555
adb shell setprop persist.tcl.debug.installapk 1
adb install -r TVDesk-v1.6.apk

# 2) 放一首测试音乐
adb shell mkdir -p /sdcard/Music
adb push tvconfig/test_music.wav /sdcard/Music/

# 3) 启动
adb shell am start -n com.tvdesk.desk/.HomeActivity
```

| 步骤 | 预期 |
| --- | --- |
| 桌面 | 日期显示为 `2026年10月24日` 形式 |
| MENU → 设置 → 时间来源（按两次 OK） | 出现 5 行自定义时间/日期 |
| 调「年」左右键 | 桌面日期年份跟着变 |
| 调「月/日」 | 日期与星期同步变化 |
| 定时播放音乐 开启 | 出现播放时间/时长/选择音乐/立即试听 4 行 |
| 选择音乐 | 列表里能看到 `test_music.wav`，选中后行内显示文件名 |
| 立即试听 | 全屏播放页出现，能听到旋律，按任意键停止 |
| 把播放时间设为 2 分钟后 | 到点自动弹出播放页并出声 |
| 重启电视 | 开机后定时音乐闹钟仍然有效 |

---

---

## 十二、已适配设备清单

| 设备                        | 系统                     | 安装 | 信号源    | 默认桌面      |
| ------------------------- | ---------------------- | -- | ------ | --------- |
| 小米电视2 49寸（<电视IP>） | Android 4.3 (API 18)   | ✅  | 未实测    | ❌ MIUI 写死 |
| TCL 55V2（<电视IP>）  | Android 5.1.1 (API 22) | ✅  | ✅ 实测可用 | ❌ 固件禁止，用「桌面键守护」绕过（见十四） |

> **两台设备的包名不同**：小米机上用 `com.tvdesk.launcher`，TCL 机上用 `com.tvdesk.desk`
> （TCL 固件拒绝安装带 `CATEGORY_HOME` 的应用，详见下节）。

## 十三、TCL 电视安装注意事项

在 TCL 55V2 这类固件上，需要两步：

**1. 打开安装开关**（否则报 `install apk has be disabled from pm by system default!`）

```bash
adb shell setprop persist.tcl.debug.installapk 1
```

**2. 安装包不能带 `CATEGORY_HOME`**

TCL 固件会检测 HOME category 并拒绝安装，报  
`INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES`（错误码有误导性，与签名无关）。  
因此交付给 TCL 的版本移除了 HOME category，只能从应用列表启动，  
不能替代系统桌面（固件锁定 `com.tcl.cyberui`，也无法设为默认桌面）。

**信号源已实测可用**：`am startservice -a com.tcl.insrc.SHOW_WINDOW
-n com.tcl.sourcemananger/com.tcl.insrc.ShowWindowService --ez show true`  
（注意固件包名拼成了 `sourcemananger`，多一个 n）

## 十四、桌面键守护（v2.2 新增）

### 14.1 问题

TCL 55V2 的固件（Amlogic p34a5 / Android 5.1.1）**不允许任何第三方应用注册成系统桌面**：

| 试过的写法 | 结果 |
| --- | --- |
| `<activity>` 上声明 `MAIN + DEFAULT + HOME` | ❌ 安装报 `INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES` |
| 拆成独立 `HomeEntryActivity` 声明 HOME | ❌ 同样被拒 |
| 改用 `<activity-alias>` 指向 `HomeActivity` 声明 HOME | ❌ 同样被拒 |
| 去掉 HOME 声明（`TVDesk-v2.5-tcl.apk`） | ✅ 装得上，但按桌面键只能回 TCL 桌面 |

`pm set-home-activity` 在 Android 5.1 上不存在，`pm` 也没有其它改默认桌面的命令；
设备 `userdebug` 但 `adb root` 不可用，`/data/system/users/0/package-restrictions.xml` 改不了。

结论：**manifest 这条路走不通，只能从运行时想办法。**

### 14.2 做法：无障碍服务监听窗口变化

`HomeGuardService`（`AccessibilityService`）监听 `TYPE_WINDOW_STATE_CHANGED`：

1. 收到窗口变化事件，取包名
2. 用 `queryIntentActivities(MAIN + HOME)` 拿到系统里所有桌面应用（缓存 60 秒），
   判断当前前台是不是其中某一个
3. 是的话立刻把本应用拉回前台

拉回时有两个细节很关键：

| 细节 | 原因 |
| --- | --- |
| 用 `PendingIntent.send()` 而不是直接 `startActivity()` | 实测直接 start 从 cyberui 切回要 **5 秒**（系统对后台启动限流）；改用 PendingIntent 后 **1 秒内** |
| 拉回哪个页面由 `BaseActivity.lastScreen` 决定 | 正在放定时音乐就拉回 `MusicPlayActivity`（音乐不中断、继续显示播放页）；其余情况回 `HomeActivity`（屏保中按桌面键等于退出屏保） |

`FLAG_ACTIVITY_REORDER_TO_FRONT | SINGLE_TOP` 保证不会重建页面，切回来状态还在。

### 14.3 授权

TCL 固件把「辅助功能 / 无障碍」设置页整个删掉了（`dumpsys package com.tcl.settings`
里搜不到任何 accessibility 页面），所以**没法在电视上用遥控器开**，只能用 adb 写：

```bash
adb shell settings put secure enabled_accessibility_services \
    com.tvdesk.desk/com.tvdesk.desk.HomeGuardService
adb shell settings put secure accessibility_enabled 1
```

`安装TVDesk.bat` 已经把这步做进去了，安装完自动授权。

> 注意：重装 APK 后系统不会自动重新绑定无障碍服务，必须把上面两条再执行一遍
> （脚本里是先写空值再写回，强制触发重连）。

### 14.4 怎么临时回到 TCL 桌面

设置页 → 「桌面键守护」→ 点一下变成「已关闭」，之后按桌面键就是正常的 TCL 桌面。
再点一下恢复。

### 14.5 已知代价

- 按桌面键会先闪一下 TCL 桌面（约 1 秒）再切回来 —— 因为 HOME 键由固件直接处理，
  不派发给应用，无法拦截
- 想彻底没有这一下，只能把电视 root 掉改 `package-restrictions.xml`，或者换一台
  允许第三方桌面的电视

---

## 十五、v2.5 新增功能

### 15.1 本地视频播放器

桌面按 MENU →「本地视频」，进入选片页：

- 自动扫描内置存储与 U 盘（`/storage` 下除 emulated/self 外的目录）里的视频文件，
  支持 mp4 / mkv / avi / mov / rmvb / flv / wmv / ts / m4v 等常见格式，最多 500 个。
- 优先读 MediaStore 媒体库，没收录时回退到逐个目录扫描。
- 方向键选片、OK 播放；播放页全屏，按任意键退出，**播完自动退回桌面**。
- 走 `VideoView.setVideoPath(绝对路径)`，不用 `file://` Uri，符合 Android 7.0 的
  `FileUriExposedException` 限制，无需 FileProvider。

### 15.2 桌面图标显示 / 隐藏

- 桌面**长按**任意应用图标 → 弹窗选「隐藏此图标」，图标即从桌面移除（应用本身没卸载）。
- 想恢复：桌面 MENU →「管理桌面图标」，列出全部应用，每项显示「显示中 / 已隐藏」，
  按 OK 切换。顶部计数显示「显示 X / 总数」。
- 隐藏名单存 SharedPreferences，重启后保留。

### 15.3 主页守护快捷开关 + 回主页策略

- 桌面 MENU →「主页守护：已开启 / 已关闭 / 待授权」一键切换，不用再进设置页。
- 设置页新增「守护始终回主页」：
  - 关闭（默认）：守护触发时，正在放音乐/视频就回播放页，其余回桌面。
  - 开启：无论当时在哪个页面，一律回桌面主页。

### 15.4 定时播放独立设置弹窗

v2.5 起，定时音乐的所有设置（开关、组数、时长、立即试听、每组的时/分/音乐）
从主设置页拆出来，集中到独立页：设置页 →「定时播放音乐 · 设置」。
配置项、闹钟调度逻辑与 v2.4 完全一致，只是界面归拢，主设置页更清爽。

### 15.5 配置本地备份（防断电 / 防误清）

- 每次修改配置，除写入 SharedPreferences 外，还会把全部配置镜像导出成一份 JSON：
  `/sdcard/Android/data/com.tvdesk.desk/files/config_backup.json`
  （这是应用私有外部目录，卸载应用才会删）。
- 开机自启和桌面启动时都会检查：若 SharedPreferences 被清空但备份文件还在，
  自动从备份恢复，闹钟也跟着重排。
- 断电、系统升级、个别固件抽风导致配置丢失时都能兜回来。
更详细的功能说明、验证记录和注意事项见 [`使用说明.md`](使用说明.md)。
