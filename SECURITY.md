# Security Policy / 安全策略

## Supported Versions / 支持的版本

只有最新发布的版本接收安全修复。请先升级到最新版再报告。

Only the latest release receives security fixes. Please upgrade to the latest version before reporting.

## Reporting a Vulnerability / 报告漏洞

请通过 GitHub 的[私密漏洞报告](https://github.com/IMSX3D/Classy/security/advisories/new)提交受影响版本、复现步骤和影响评估。请先移除个人信息和登录凭据，勿在公开 Issue 或群聊中披露漏洞。维护者会在阅读后确认收到，无法承诺固定回复时间。

Use [GitHub private vulnerability reporting](https://github.com/IMSX3D/Classy/security/advisories/new). Include the affected version, steps to reproduce and impact. Remove personal information and login credentials before sending. Keep vulnerability details out of public issues and group chats. The maintainer will acknowledge reports when read, with no guaranteed response time.

## Scope / 范围

Classy 是本地课表应用，以下方面尤其值得关注：

- 导入解析路径的文件处理（外部打开 JSON/HTML/日历/CSV/XML 等 10 种 MIME、分享接收）
- WebView 教务直连的 JS 注入与凭据处理（Cookie 不出设备）
- 导出文件中的个人信息泄漏

Classy is a local timetable app. Areas of particular interest:

- File handling along the import/parse paths (10 MIME types opened externally — JSON, HTML, calendar, CSV, XML — plus share intents)
- JS injection and credential handling in the WebView academic-system connector (cookies never leave the device)
- Personal information leaking through exported files
