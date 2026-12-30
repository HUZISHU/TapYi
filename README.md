# TapYi · 点译

轻点悬浮球，识别屏幕英文并显示中英对照。支持复制译文。

**版本 1.0** · ARM 32/64 位 · 已通过构建和英文筛选测试，尚未完成真机验证。

Android 8.0 及以上手机，英语转简体中文。点按一次翻译当前画面，翻页后需重新点按。不会自动滚动或持续翻译。

## 使用

1. 打开点译，点击“准备翻译模型”。首次下载建议使用 Wi-Fi，网络须能连接 Google 的 ML Kit 模型服务。下载失败时本版本无法翻译。模型就绪后可断网使用。
2. 在系统设置中允许点译显示在其他应用上层，返回点译，点击“开启屏幕翻译”。如需跨应用使用，选择共享整个屏幕。
3. 先在首页轻点“译”，确认测试句出现中英对照，再切换到目标页面。拖动悬浮球可避开按钮。点击“复制中文”会将译文写入系统剪贴板。
4. 点击“收起”后可继续使用。长按悬浮球松开、点击结果面板的“停止”或返回首页停止共享。

## 权限与限制

应用使用 MediaProjection 前台服务，在授权期间维持系统共享会话。每次点按临时接入图像接收器，获取一帧后断开。截图不写入相册，不上传到翻译服务器。模型下载和第三方 SDK 运行可能使用网络。无需无障碍服务、相册、麦克风或相机权限。请勿在密码、付款或私密页面使用。

禁止截屏的页面可能是空白。部分系统会隐藏悬浮窗或限制后台运行。多栏页面、艺术字和低清画面的识别顺序及翻译可能有误。使用 Google ML Kit 拉丁文字识别和设备端翻译。

## 构建与检查

用 Android Studio 打开本目录，使用 JDK 17、Android SDK 35、Build Tools 35.0.0，确保能访问 Google Maven、Maven Central 和 Gradle 下载服务。运行 `sh gradlew assembleDebug`（Windows 使用 `gradlew.bat assembleDebug`），输出位于 app/build/outputs/apk/debug/。签名密钥不在源码内，自行构建的不同签名版本需先卸载旧版，卸载会清除本地模型。

可独立执行英文筛选测试：
```sh
javac -d out app/src/main/java/cn/tap/yi/English.java checks/EnglishCheck.java
java -cp out cn.tap.yi.EnglishCheck
```

真机验收建议依次测试首次下载、取消授权、首页样句、跨应用重复点按、横竖屏切换、离线翻译、系统停止共享和应用内停止。

## 开源协议

本仓库的原创代码采用 [Apache License 2.0](LICENSE)。Gradle Wrapper 来自 Gradle 项目。Google ML Kit 及其模型适用各自的使用条款，模型不随仓库分发。请参阅 [ML Kit 翻译使用指南](https://developers.google.com/ml-kit/language/translation/translation-terms)。
