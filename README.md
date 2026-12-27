<p align="center"><img src="readme/logo.png" width="52" alt="Classy 图标"></p>

<h1 align="center">Classy</h1>
<p align="center">
  <a href="https://github.com/IMSX3D/Classy/releases"><strong>下载 Android 版</strong></a> · <a href="#安装与迁移">安装与迁移</a> · <a href="https://github.com/IMSX3D/Classy/issues">反馈</a> · <a href="readme/README.en.md">English</a>
</p>

<p align="center"><img src="readme/preview/overview.png" width="100%" alt="第 16 周的课表，手机上展开了周一的高等数学，8:00 在明德楼 302 上课"></p>

<h2 align="center">一周的课，一眼看清。</h2>
<p align="center">整周摊开，课与课之间的空闲也看得见。<br>轻点一节课，时间、教室和任课老师，就在眼前。</p>
<p align="center">免费开源的 Android 课表 · 无广告 · 离线可查</p>

> **从 0.1.x 换到新版**　请保留旧版和数据。课表和设置不会自动迁移。[查看迁移说明](#安装与迁移)

## 查课表，连 Classy 都不用打开。

<p align="center"><img src="app/src/main/res/drawable-nodpi/widget_preview_today_small.png" width="42%" alt="最近一课，2×1，高等数学，二教 205"></p>

**最近一课 · 2×1**　上课前，告诉你去哪儿。上课后，告诉你几点下课。

<p align="center"><img src="app/src/main/res/drawable-nodpi/widget_preview_today.png" width="32%" alt="今日，2×2，已上 1 节，下午还有两节课"> <img src="app/src/main/res/drawable-nodpi/widget_preview_twoday.png" width="62%" alt="今明，4×2，并排查看两天的安排"></p>

**今日 · 2×2**　上完一节，列表就短一点。轻点「已上」，还能回看。把组件拉宽，日历也来了。

**今明 · 4×2**　今天和明天，肩并肩。滑到明天的最后一节，今天这一栏还停在原处。

长按桌面空白处，在小组件列表里找到 Classy。组件尺寸随桌面布局而变。

## 这周停一节，下周照常上。

临时停课，轻点「仅删除本次」，其他周的安排原样保留。学校调了课，也可以先把新课表和自己的修改放在一起比一比，再决定留下哪些。

两节课，隔了半个校园？把课前提醒调早十分钟，给自己多留点时间。

## 课表随身带，离线也能看。

从学校教务系统、文件或文本导入课表，或自己添上一节。保存前，先核对开学日期、周次和作息。

课表存在你的设备上。换手机时，课表和作息都能导出，支持的格式见「我的 → 使用指南」。

学校支持情况取决于教务系统及登录方式。教务导入、节假日数据和检查更新需要联网。系统权限和省电设置可能影响课前提醒与每日摘要。

## 安装与迁移

支持 Android 8.0 及以上的手机和平板，提供简体中文和英语。请从[版本列表](https://github.com/IMSX3D/Classy/releases)选择正式版或预览版。大多数设备使用 `app-arm64-v8a-release.apk`，其他架构和校验方法见对应版本说明。

- **从 0.1.x 换版**　认准黑底白色 C 的新版图标。新旧版可以同时安装，课表和设置不会自动迁移。请保留旧版和数据，重新导入课表，核对调课及备注，设置提醒并添加新版组件。确认新版提醒正常后再关闭旧版提醒。
- **从 Preview 3 更新**　同签名版本可覆盖安装。建议先导出课表。若提示签名不一致，请停止安装并保留原有数据。

在「我的 → 关于 → 更新渠道」选择「预览版」，可接收后续预览版和正式版。切回「正式版」不会降级。

## 一起改进 Classy

哪节课排错了，哪一步能少点一下，欢迎到 [GitHub](https://github.com/IMSX3D/Classy/issues) 或 QQ 群 **1108507659** 告诉我们。遇到排课问题，请写明预期和实际显示的周次、节次。

请遮住截图里的个人信息，勿公开诊断包、私人附件、密码、验证码、Cookie 或令牌。安全问题请按[安全政策](SECURITY.md)私下报告。

## 从源码构建

使用 JDK 21、Android SDK Platform 37.0 和项目 Gradle Wrapper。在项目根目录运行以下命令，SDK 路径按本机配置。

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
