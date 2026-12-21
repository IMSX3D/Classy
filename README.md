<p align="center"><img src="readme/logo.png" width="72" alt="Classy 图标"></p>

<h1 align="center">Classy</h1>
<p align="center"><strong>从下一节课到一整周，一目了然。</strong></p>
<p align="center">免费开源的 Android 课表 · 无广告 · 离线可查</p>

<p align="center">
  <a href="https://github.com/IMSX3D/Classy/releases"><strong>下载</strong></a> · <a href="#安装与换版">换版须知</a> · <a href="https://github.com/IMSX3D/Classy/issues">反馈</a> · <a href="readme/README.en.md">English</a>
</p>
<p align="center"><small>0.1.x 可与新版并存，请保留旧版和数据。<a href="#安装与换版">新版需重新导入课表</a>。</small></p>

<p align="center">
  <img src="readme/preview/overview.png" width="100%" alt="平板上的整周课表与手机上的高等数学课程详情">
</p>

## 查课表，连 Classy 都不用打开

出门前，桌面上就有下一节课的时间和教室。想知道明天能不能睡个懒觉？把今天和明天并排放。

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/widget_preview_twoday.png" width="460" alt="两日组件，今天八点上高等数学，明天十点上大学英语">
</p>

- **临时停课**　点开那节课，选「仅删除本次」。下周的课还在。
- **教务调课**　先对照学校的更新和自己的修改，再决定保存哪些变化。
- **换教室要走十分钟**　把课前提醒往前调，给自己留出赶路的时间。

桌面组件提供「今日·小」「今日」「两日」三种尺寸。完整周课表可在应用内查看。提醒和每日摘要的送达受系统权限及省电设置影响。

## 把课表带进来，也能带走

**第一次用 Classy**，从学校教务系统、文件或文本导入，或者直接手动建课。预览时先核对开学日期、周次和作息。收到课表二维码，也可以用兼容的扫码应用取出文本，再导入 Classy。

教务适配涵盖正方、强智、青果、超星、金智等系统。学校入口、登录方式和验证码可能变化，实际支持情况以应用内列表和导入结果为准。

**换手机前**，可以导出课表和作息。Classy、ICS、CSV、WakeUp 文本 / JSON、HTML 等格式各有用途，具体导入和导出范围见 **我的 → 使用指南**。

课表保存在设备上，断网也能查。教务登录和课程解析在本机完成，课程无需经过 Classy 的服务器中转。教务导入、节假日数据和更新检查需要联网。

## 安装与换版

支持 Android 8.0 及以上的手机和平板，提供简体中文和英语。

> **0.1.x 和新版可以同时保留。无需卸载旧版，请勿清除旧版数据。**
>
> 原签名密钥已丢失。从 0.2.0-preview.3 起，预览版和正式版统一使用新签名和新包名 `com.imsx3d.classy.app`。从旧版下载后安装，会多出一个独立的 Classy。0.1.1 没有备份功能，请保留旧版以便对照。
>
> 认准新版曜石黑图标，也可到 **我的 → 关于** 核对版本。新版从默认设置开始，不自动迁移课表和设置。请重新导入课表，核对手动调课和备注，重新设置提醒并添加新版桌面组件。确认新版提醒正常后，关闭旧版提醒，避免重复通知。今后新版之间可覆盖升级，课表和设置会保留。

在[版本列表](https://github.com/IMSX3D/Classy/releases)核对预发布标记、已知问题和附件。多数手机和平板下载 `app-arm64-v8a-release.apk`，32 位 ARM 设备下载 `app-armeabi-v7a-release.apk`，x86_64 设备下载 `app-x86_64-release.apk`。可用同一版本的 `SHA256SUMS.txt` 核对下载文件。同包名、同签名的后续版本可覆盖安装，升级前仍建议导出备份。

在 **我的 → 关于 → 更新渠道** 中，「正式版」只接收更高的正式版，「预览版」同时接收更高的预览版和正式版。首次打开时默认跟随安装版本，之后升级会保留选择。切换渠道不会降级，也不会打开自动检查。下载时请选择对应架构的 `app-<abi>-release.apk`。

## 一起改进 Classy

可以加入 QQ 群 **1108507659** 或在 [GitHub 提交问题](https://github.com/IMSX3D/Classy/issues)。请勿在群聊或公开 Issue 中上传诊断包或含个人信息的附件。

如果一节课排错了，最有帮助的反馈是「原本应该在哪一周、哪一节，Classy 显示成了什么」。如果某一步让你反复点了好几次，也欢迎告诉我们。

[提交问题或建议](https://github.com/IMSX3D/Classy/issues)前，请遮住姓名、学号、账号、课程和通知中的个人信息。不要附上密码、验证码、Cookie 或令牌。涉及安全问题请按[安全政策](SECURITY.md)私下报告。

## 从源码构建

使用 JDK 17 或更高版本、Android SDK Platform 37.0 和项目 Gradle Wrapper。在项目根目录运行以下命令，SDK 路径按本机配置。

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

本地验收用 `./gradlew :app:assemblePreview`，使用独立测试包名、调试签名和发布优化。官方预览版使用 `assembleRelease` 和正式签名。

`assembleRelease` 会核对 Classy 官方签名证书。自行编译体验请用 Debug 或 Preview，个人签名无法通过官方证书校验。

## 起点与致谢

Classy 从 lingion 的 [Sleepy](https://github.com/lingion/sleepy) 起步。感谢 lingion 和每一位 Sleepy 贡献者为课表、教务协议和解析器打下基础。如今，Classy 由自己的维护者和社区决定产品方向、设计与发布节奏。

Classy 包含对 Sleepy 的修改，采用 [GNU GPL 第 3 版](LICENSE)。你可以使用、研究和修改本软件。向他人分发时，请按许可要求保留署名、传递许可并提供对应源码。原作者和贡献者保留各自作品的权利，第三方作品适用各自的条款。

| 来源 | 使用与致谢 |
| --- | --- |
| [YZune](https://github.com/YZune) 的 WakeUp 与 [dIT8Zv / WakeupSchedule_BUPT](https://github.com/dIT8Zv/WakeupSchedule_BUPT) | 课程模型、教务解析器和学校入口数据（Apache-2.0） |
| [XingHeYuZhuan / shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse) | 武汉理工节次映射表（MIT）及协议参考 |
| Nevodev（Nevoit）的 [Cresto](https://github.com/Nevodev/Cresto) 与 [Pear Wall](https://github.com/Nevodev/Pear-Wall) | Glasense 组件和色调曲线（Apache-2.0），以及布光参考 |
| Kyant0 的 [shapes](https://github.com/kyant0/shapes) 与 [backdrop](https://github.com/Kyant0/AndroidLiquidGlass) | 形状与背景效果库（Apache-2.0），以及折射算法参考 |
| [Google / Material Color Utilities](app/src/main/java/com/imsx3d/classy/util/hct/README.md) | HCT 颜色计算（Apache-2.0） |
| [chen08209 / FlClash](https://github.com/concord-net/FlClash) | 黏连几何、动效与面板吸附参考 |

感谢贡献代码、协助验证导入和整理教务协议的每一位朋友。可在 **我的 → 关于 → 开源许可与致谢** 中查看贡献者、各校适配致谢并离线阅读许可原文。

[来源与修改说明](app/src/main/assets/notices/sources.txt) · [教务解析清单](app/src/main/assets/PARSERS_NOTICE.json) · [运行依赖](app/src/main/assets/notices/runtime.txt) · [许可与声明](app/src/main/assets/notices)

[参与贡献](CONTRIBUTING.md) · [行为准则](CODE_OF_CONDUCT.md) · [许可证](LICENSE)
