# TVDesk

一个极简的 Android TV 桌面（Launcher），面向电视遥控器操作设计。

当前版本：**v2.5**（Android 7.0 / API 24 及以上）

## 功能

- 翻页时钟屏保（支持秒显）、农历显示
- 时间来源：系统时间 / SNTP 网络时间 / 自定义时间与日期
- 开机自启、空闲自动屏保
- 信号源选择（运行时探测电视系统入口）
- 定时播放音乐，最多 5 组，内置《渔舟唱晚》MP3
- 独立定时播放设置页
- 本地视频播放器：扫描存储 / U 盘视频，选片全屏播放，播完自动退出
- 桌面图标显示 / 隐藏管理
- 主页守护：按遥控器「桌面」键拉回 TVDesk（TCL 等固件适用）
- 配置本地 JSON 备份，断电 / 清数据后自动恢复

## 发布包

| 文件 | 说明 |
| --- | --- |
| `TVDesk-v2.5.apk` | 通用包，声明 HOME 入口，适用于允许第三方桌面的设备 |
| `TVDesk-v2.5-tcl.apk` | TCL 专用包，不声明 HOME，配合「主页守护」使用 |

两个包均为自签名，包名 `com.tvdesk.desk`。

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
影视仓配置说明.md        影视仓 V3 在小米 / TCL 电视上的配置实录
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
- v2.5 起不再支持 Android 7.0 以下系统

更详细的功能说明、验证记录和注意事项见 [`使用说明.md`](使用说明.md)。
