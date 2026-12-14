# 掌上键位 · 构建与测试

An unofficial Android test build based on [Moonlight Android v12.2](https://github.com/moonlight-stream/moonlight-android/tree/v12.2), commit `b48494cb96bff23d8886c4775cc4f39a1075495d`. See `LICENSE.txt` for the upstream GPL license. The non-root debug build uses `com.limelight.rhythm.debug`. The release candidate uses the separate ID `com.limelight.rhythm.unofficial`; it can coexist with previous test builds and stock Moonlight.

## v1.0

首个公开发布版本。沿用已验收的触控功能，正式发布包为「掌上键位」，采用横屏触控图标。

## 12.2-rhythm.5

触控方案浮窗支持 English 和简体中文。首次使用默认英文，语言菜单中文在第一项。设置独立于方案数据，不改变 Moonlight 原界面或触控输入。

## 12.2-rhythm.4

新增「摆放按键」：先收起浮窗和串流叠层，再直接拖动已放置的圆键。完成摆放回详情，位置只改草稿，仍需手动保存。

## 12.2-rhythm.3

修正右侧单选样式、列表分隔线与箭头位置、尺寸分段文字及显示开关样式。未改动原有布局存储与迁移规则。

## 更新与测试

- 保留旧测试版，无需卸载。独立发布版不会覆盖它，也不会自动导入它的配对和键位数据。Windows 可以继续使用现有 Sunshine。
- 串流画面点右上角齿轮。点方案名称进入详情；点右侧单选圆圈启用。新建留在列表，管理模式提供删除。
- 在详情选择键、点击小中大；需要移动已有按键时，点「摆放按键」直接拖动。新键从行左边的拖柄拖到串流画面。拖动时隐藏设置和其他叠层，松手后恢复设置。修改后才显示「还原 / 保存」，还原回到上次保存的状态。
- 可以添加两个映射到 A 的触控区。先在记事本试按住其中一个、再按另一个，松开任一个时其余手指仍保持 A 按下，直到都松开。再测 A + J 和退出或切换方案后不卡键。
- 「显示按键」仅控制外观，在试玩状态关闭后触控区仍有效。正常使用时设置关闭，按下即回传；编辑时触控不发键。
- 真机、特定游戏识别与端到端延迟需要设备实测；不包括自动打谱、宏和连发。

## Build and tests

Prepare JDK 21, Android SDK platform 37.0, Android build-tools 36.0.0 and Android NDK 29.0.14206865. The pinned upstream submodule contents are committed in this repository and included in the source archive. See [submodules.lock](submodules.lock) for the upstream revisions.

```sh
./gradlew :app:assembleNonRootDebug
out=$(mktemp -d)
base=app/src/main/java/com/limelight/ui
javac -d "$out" "$base/RhythmKeys.java" "$base/RhythmTouchTracker.java" tools/RhythmKeysTest.java tools/RhythmTouchTrackerTest.java
java -cp "$out" com.limelight.ui.RhythmKeysTest
java -cp "$out" com.limelight.ui.RhythmTouchTrackerTest
```
