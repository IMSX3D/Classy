# 广西机电职业技术学院（gxcme）适配调研归档 · 2026-12-04

> 采集方式：App 内「导出排查全量包」原生导出（session 20261204-225350，OnePlus PLK110 / Android 17 / WebView 149）；证据包 `gxcme-adapt-evidence-2026-12-04.zip`（已脱敏：姓名/学号/VPN 票据/csrftoken）。
> 本文件说明"页面上的哪个元素 → 代码里的哪条规则"，供 review 对照。

## 入口链路

```
学生手机 → sec.gxcme.edu.cn/frontend_static/frontend/login/index.html#/login
        → 统一身份认证（学号 + 密码 / 企业微信）
        → 门户里手动点「教务系统」
        → sec.gxcme.edu.cn/webvpn/<b64>/[...]/jwglxt/xtgl/index_initMenu.html
```

- 正方自带登录页 `jwxt.gxcme.edu.cn/jwglxt/xtgl/login_slogin.html` 存在（`zftal-ui-v5-1.0.2`、
  `DLSFBXYZM=0` 未开验证码），但**学生没有该校方账号**，实际不用。
- 木云 WebVPN 把教务改写成 `/webvpn/<b64>/[...]/jwglxt/...`：
  取数前缀必须保留这段，硬拼 `/jwglxt` 会被网关挡掉。

## 课表接口

| 用途 | 请求 | 结果 |
|---|---|---|
| 个人课表（桌面版） | `POST /jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151` | 200，body `"没有访问权限!"`（学生角色无权限） |
| 移动端课表（按周次） | `GET /jwglxt/kbcx/xskbcxMobile_cxXsKb.html?gnmkdm=N2154&xnm=2026&xqm=3`（**不带 zs**） | 200，110,571 B，76 行 `kbList`，覆盖第 2–17 周 |
| 同上，带 `zs=13` | `...&zs=13` | 200，22,462 B，15 行（仅第 13 周） |

结论：整学期靠"不带 `zs`"一次拿全；带 `zs` 反而退化成单周。

## 字段映射（`kbList[]` → `JwCourse`，走现有 `JwNewZfParser`）

| 页面字段 | 含义 | 解析器读取 |
|---|---|---|
| `kcmc` | 课程名 | 是 |
| `xqj` / `xqjmc` | 星期（1–7） | 是 |
| `jcs`（如 `1-2`）、`jc`（如 `1-2节`）、`jcor`（合并块，如 `1-5`） | 节次 | 是（优先 `jcs`） |
| `zcd`（如 `2-3周,7-16周`） | 周次 | 是 |
| `cdmc` + `xqmc` | 教室 + 校区 | 是 |
| `xm` | 教师 | 是 |

## 节次时间

「按周次」页行首格 `innerText` 是**无分隔符紧凑串**：

```
108:00:0008:40:00   → 第1节 08:00–08:40
1017:10:0017:50:00  → 第10节 17:10–17:50
```

通用规则 `第N节 08:00-08:40` 匹配不到，需要在 `ok()` 里做紧凑格式兜底
（`^(\d{1,2})(\d{2}):(\d{2})(?::\d{2})?(\d{2}):(\d{2})(?::\d{2})?$`）。

## 三个坑（PR 里分别修掉）

1. **WebVPN 覆写 `Array.prototype.filter`**：实测 `rows.filter(...)` 恒返回 `[]`，76 条排课被过滤成 0，
   App 显示"本学期无课"。取数脚本内所有数组方法改为手写循环。
2. **桌面接口 403**：`"没有访问权限!"` → 移动端兜底。
3. **诊断文案格式化崩溃**：`jw_diag_unknown_empty` 两个占位符只传一个，抛
   `Format specifier '%2$s'`，盖住了真实错误。

## 原生采集包（app 内导出，已脱敏）

`gxcme-adapt-evidence-2026-12-04.zip`，session `20261204-225350`，
OnePlus PLK110 / Android 17 (SDK 37) / WebView 149.0.7827.159，Classy 0.1.1-debug。

| 文件 | 内容 |
|---|---|
| `4-net-live/5.body` | `"没有访问权限!"`（桌面 `xskbcx_cxXsgrkb.html` 响应体） |
| `4-net-live/3.body` | 节次时间 JSON（`jcmc`/`qssj`/`jssj`） |
| `4-net-live/2.body` | 周次表 |
| `4-net-live/1.body` | 第 13 周 kbList（15 行，带 `zs` 的单周结果） |
| `4-net-live/6.body` | 整学期 kbList 76 行（2026-2027 / 动漫2503） |
| `frames/0-_top_.html` | 课表页 DOM 原文 |
| `6-logs/capture.har`、`netlog.txt` | 全程请求/响应与重定向 |

脱敏：姓名 → 测试学生、学号 → 20250000000000、
`my_client_ticket`/`my_vpn_ticket` → `<redacted>`、`csrftoken` → `<redacted>`。

## 真机验收（2026-12-04）

导入确认页显示 **86 导入课程**；课程列表 **18 张卡**（按「课名 + 教师」分组）、
**16 个不同课名**、**86 条上课安排**，与 `kbList` 按周次段拆分结果一致。

| 课程 / 教师 | 安排 | 课程 / 教师 | 安排 |
|---|---|---|---|
| 漫画插画设计A / 林锐 | 11 | 大学美育A / 曾庆溪 | 5 |
| 引擎动画与特效技术 / 黄志锋 | 9 | 社会主义发展史 / 刘秀婉 | 5 |
| 大学语文A / 黄嵘 | 7 | 武术Ⅱ(太极拳) / 丁亚磊 | 3 |
| 三维角色制作技术B / 邓颖虹 | 7 | 艺术史 / 张建德 | 3 |
| 引擎动画与特效技术实训 / 谢富来 | 7 | 大学美育A / 张建德 | 3 |
| 三维角色制作技术课程设计 / 邓颖虹 | 6 | 职业素养提升 / 韦冬梅 | 2 |
| 三维游戏美术设计实训 / 黄建新 | 5 | 艺术史 / 李毅 | 1 |
| 漫画插画设计实训A / 谢富来 | 5 | 安全教育Ⅲ / 徐宗萍 | 1 |
| 三维游戏美术 / 梁栩侨 | 5 | 形势与政策 / 乐其顺 | 1 |
