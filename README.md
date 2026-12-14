# 掌上键位 (StreamKeypad)

安卓端的串流按键映射工具。通过 Sunshine 接收电脑串流，在手机屏幕上摆放触控键，将输入回传给电脑。它基于 [Moonlight Android v12.2](https://github.com/moonlight-stream/moonlight-android/tree/v12.2)，是非官方衍生项目，与 Moonlight、Sunshine 官方团队无隶属关系。

## 下载与源码

完整 Android 工程可直接在本仓库浏览。

- [下载 v1.0 已签名 APK](https://github.com/blancaxu777/streamkeypad/releases/download/v1.0/StreamKeypad-v1.0.apk)（安卓非 Root 版）
- [在线浏览触控映射实现](app/src/main/java/com/limelight/ui)：界面叠层、控件、键位、方案和多指输入追踪。
- [v1.0 发布说明、完整对应源码和校验值](https://github.com/blancaxu777/streamkeypad/releases/tag/v1.0)。直接解压源码附件，即可得到完整 Android 工程和构建说明。
- [旧版 12.2-rhythm.5 源码压缩包](StreamKeypad-12.2-rhythm.5-source.tar.gz)（[校验值](SHA256SUMS.txt)）

## 功能

- 从屏幕键盘选键，把圆形触控区摆到画面中的任意合适位置，同一个键可布置多处。
- 每个键可选小、中、大；可以隐藏外观，保留触控区。
- 按游戏保存多套方案并切换，未保存的改动可以还原。
- 支持多指和长按；摆放模式不向电脑发送按键。内置六键布局只是示例，可以按不同游戏或应用另建方案。
- 触控方案面板默认英文，可切换简体中文并记住设置。

## 界面预览

以下是根据触控面板绘制的界面示意，背景不是实际游戏画面。

![触控布局：串流画面上的六个圆形示例按键](preview-touch-layout.png)

![方案与语言：多套方案的切换入口，以及语言按钮](preview-profiles.png)

![方案详情：显示按键开关、摆放和添加入口、每个按键的大小设置](preview-profile-detail.png)

![全屏摆放：收起设置浮窗后，直接拖动圆键](preview-placement.png)

## 开始使用

1. 在电脑上安装并启动 [Sunshine](https://github.com/LizardByte/Sunshine)。安卓手机安装非 Root 版，先与电脑连上同一个局域网。
2. 在手机上选择发现的电脑；没发现时，手动输入电脑的局域网 IP 地址。
3. 手机显示配对 PIN 后，在电脑的 Sunshine 管理网页输入该 PIN。配对后在手机上打开 `Desktop`。
4. 进入桌面串流后，点右上角齿轮配置触控按键。先用 Windows 记事本或键盘事件查看器验证；具体游戏是否接收输入需实际测试。

本项目与 Moonlight 官方版及早期 Rhythm 测试版可以分别安装。正式版不覆盖早期测试版；旧的配对和键位不会自动迁移。

## 构建

需要 JDK 21、Android SDK 37.0、Build Tools 36.0.0 和 NDK 29.0.14206865。克隆本仓库或解压完整源码附件后，在工程根目录运行：

```sh
./gradlew :app:assembleNonRootDebug
```

要生成非 Root 发布候选 APK，请用 `./gradlew :app:assembleNonRootRelease`；本仓库不包含发布签名。更多测试说明见[构建与测试说明](docs/BUILD-RHYTHM.md)。

## 开源许可证

见 [GPL-3.0](LICENSE.txt) 及[上游项目说明](README-UPSTREAM.md)。对应源码、构建文件及第三方许可应随发布版一起提供。
