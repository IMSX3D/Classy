# Classy

一款适用于 Android 手机和平板的开源课表应用。可以从教务系统或文件导入课表，按周查看课程，设置上课提醒，也可以把课表放到桌面小组件。

[下载最新版](https://github.com/IMSX3D/Classy/releases/latest) · [报告问题或提出建议](https://github.com/IMSX3D/Classy/issues/new/choose) · [参与贡献](CONTRIBUTING.md)

## 从源码运行

需要 JDK 17 或 21、Android SDK Platform 37 和 Android 8.0 及以上的设备或模拟器。用 Android Studio 打开仓库根目录，选择 app 的 debug 构建，也可以在配置好 Android SDK 后运行以下命令。

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Windows 下使用 `gradlew.bat`。调试包输出到 `app/build/outputs/apk/debug/`。本地调试无需正式版签名。

## 贡献与安全

请先查找[已有讨论](https://github.com/IMSX3D/Classy/issues)。提交界面改动前请参阅[设计指南](DESIGN.md)。教务适配请使用合成样例，避免上传登录页面、个人课表或包含凭据的日志。安全问题请按[安全策略](SECURITY.md)私下报告。

## 许可与致谢

Classy 基于 [lingion/sleepy](https://github.com/lingion/sleepy) 开发，采用 [GPL-3.0](LICENSE)。感谢上游项目及所有贡献者。

- [Cresto](https://github.com/Nevodev/Cresto) 和 [Pear Wall](https://github.com/Nevodev/Pear-Wall) 提供 Glasense 设计体系，见[许可声明](glasense-ui/NOTICE)。
- [shapes](https://github.com/kyant0/shapes) 和 [backdrop](https://github.com/kyant0/backdrop) 提供形状与背景效果。
- 部分教务解析算法与学校地址表来自 [WakeupSchedule_BUPT](https://github.com/dIT8Zv/WakeupSchedule_BUPT)。各解析器的来源和许可见[声明文件](app/src/main/assets/PARSERS_NOTICE.json)。
