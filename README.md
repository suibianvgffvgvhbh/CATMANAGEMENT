# 校喵守护 · 校园流浪猫守护小程序

SpringBoot 2.7 + 原生微信小程序 + MySQL 8 + Flyway + Docker Compose，前后端分离。

> 本文对应 **2026-11-09 功能补全版**，目标运行环境是「**本地开发者工具 + 局域网真机演示**」。
> 这一版把项目计划书里的核心业务全部打通并实测通过，同时把缺少外部凭证的能力**明确裁剪**，不放假 AppID / 假模板 ID / 假域名。

---

## 零、开始前必须知道的三件事

1. **V1 里那 3 条北京演示点位已被下架，现在展示的是沈阳理工大学内部的 3 个在用投喂点。**
   V1 初始化脚本里的 3 条点位坐标在北京（`39.98x, 116.30x`），既不是本校，也会让地图飘走、150m 打卡校验永远失败。
   `V2__fix_and_complete.sql` 已把它们标记为「已下线」（只改 `status`，不删记录，历史打卡引用仍完整）。
   当前库中已有 **3 个在用投喂点 + 3 条打卡动态**，以校园中心 `41.7148200, 123.4497200`（GCJ-02）为基准，
   距离分别 0m / 37m / 37m，全部落在校园内部、远小于 150m 打卡阈值，打开就能走完整流程。

2. **校园坐标统一配置在 `miniprogram/config/campus.js`，全项目只认这一处。**
   `CAMPUS_CENTER = { lat: 41.7148200, lng: 123.4497200 }` 是你明确提供并确认的
   沈阳理工大学（浑南校区）内部 GCJ-02 坐标，用作：首页地图初始中心、所有「选择位置」页的默认中心、
   演示点位生成 / 校准基准。
   首页顶部会显示**每次进入（含登录后）读取到的当前真实定位坐标**并支持复制，
   地图用 `includePoints` 把当前位置与所有点位一起框进视野；定位离校园超过 500m 时
   会自动对齐到校园点位并提示。换校区只改这一个文件。

3. **本期明确裁剪了依赖外部凭证的能力**（订阅消息、真实微信登录、真实内容安全、HTTPS/备案/COS），
   详见「第八节」。登录用 dev 模式的 `admin` / `user` 测试账号，能跑完整业务闭环，不需要真实 AppID。

---

## 一、项目结构

```
xiaomiao/
├── miniprogram/                 # 微信小程序（原生，微信开发者工具直接打开此目录）
│   ├── app.js / app.json / app.wxss
│   ├── config/
│   │   ├── env.js               # 后端地址：开发者工具 / 局域网真机 / 生产
│   │   └── campus.js            # 校园中心 GCJ-02 坐标（全项目唯一基准）、缩放、偏差阈值
│   ├── pages/                   # 主包 6 页：点位地图 / 打卡 / 打卡成功 / 图鉴 / 我的 / 登录
│   ├── packageDetail/           # 分包 6 页：点位详情 / 猫咪详情 / 档案表单 / 求助 / 我的记录 / 我的打卡
│   ├── packageAdmin/            # 分包 4 页：审核中心 / 点位管理 / 猫咪管理 / 数据看板
│   ├── components/              # 图片上传器 / 猫咪卡片 / 点位卡片 / 状态标签 / 空状态
│   ├── services/                # 7 个 API 模块：auth / point / checkin / cat / rescue / report / admin
│   ├── utils/                   # request / auth / location / upload / format
│   ├── store/                   # 预留目录（当前无全局状态库，状态在 app.globalData）
│   └── assets/                  # tabBar 图标
├── server/                      # SpringBoot 2.7（Java 11 + MyBatis-Plus + JWT + Flyway）
│   ├── Dockerfile / pom.xml
│   └── src/main/
│       ├── java/com/campuscat/  # 9 个 Controller / Service / DTO / VO / 拦截器 / 安全
│       └── resources/
│           ├── application.yml
│           └── db/migration/
│               ├── V1__init.sql                 # 初始 6 张表 + 演示数据（已执行，勿改）
│               └── V2__fix_and_complete.sql    # 求助字段补全 + 举报表 + 下架北京示例点位
├── docs/校园点位数据模板.md      # 真实校园点位数据填写说明（录入坐标前先读）
├── scripts/setup-lan.js         # 自动探测本机局域网 IP，写入 env.js
├── deploy/nginx.conf            # 生产 HTTPS 反向代理参考配置
├── docker-compose.yml           # 一键启动 MySQL(3307) + 后端(8080)
└── README.md
```

---

## 二、环境要求

| 工具 | 说明 |
|---|---|
| Docker + Docker Compose | 推荐，一键启动后端 |
| 或 JDK 11 + Maven 3.6+ + MySQL 8.0 | 本地直接跑后端 |
| 微信开发者工具（稳定版） | 运行小程序；**调试基础库必须与工具版本匹配**，见下方「基础库版本」 |
| Node.js（任意新版） | 仅真机预览时需要，用于 `scripts/setup-lan.js` |

---

## 三、快速启动（开发模式，无需微信 AppID）

后端默认 `wx.dev-mode=true`：不连微信服务器、不需要真实 appid/secret，内置测试账号。

### 第 1 步：启动后端

```bash
cd xiaomiao
docker compose up -d --build
```

验证：

```bash
curl http://localhost:8080/api/v1/points
# 期望：code=0，list 里有 3 个在用点位（图书馆东侧猫屋 / 宿舍区花坛投喂点 / 食堂后侧花园）
# 期望 3 个在用点位（距校园中心 0 / 37 / 37m）；若 list 为空说明数据卷被清过，见「五、点位数据」方式 A/B
```

本地方式（不用 Docker）：

```bash
mysql -uroot -proot123456 -e "CREATE DATABASE IF NOT EXISTS xiaomiao DEFAULT CHARSET utf8mb4;"
cd server && mvn spring-boot:run
```

### 第 2 步：启动小程序

1. 微信开发者工具 → 导入项目 → 目录选 `xiaomiao/miniprogram`
2. AppID 选「测试号」；`project.config.json` 已预置 `touristappid`，无需填写
3. 详情 → 本地设置 → 勾选 **「不校验合法域名、web-view、TLS 版本以及 HTTPS 证书」**
   （本地后端是 `http://127.0.0.1:8080`）
4. 编译运行（调试基础库会跟随工具自动选择，当前实测 `3.17.6` 正常）

> **基础库版本说明**：`project.config.json` 与 `project.private.config.json` 的 `libVersion` 保持一致
> （当前都是 `3.17.6`）。后者是个人本地配置，**会覆盖前者，改版本时两个文件都要改**，
> 且开发者工具退出时可能回写它，改完最好完全关闭工具再重开。
> 曾出现过 `(window.__global.getActiveAppWindow || ...) is not a function` 的注入脚本报错：
> 那是调试基础库与旧版工具（1.06.2504030）不匹配，工具自动更新到 3.17.6 后已消失。
> 若再次遇到，见「十二、常见问题」。本项目用到的 API 最高只要求基础库 2.20.1。

### 第 3 步：登录测试账号

dev 模式下 `code` 直接映射账号：

| 角色 | code | 可见能力 |
|---|---|---|
| 管理员 | `admin` | 「我的」页出现管理入口：审核中心 / 点位管理 / 猫咪管理 / 数据看板 |
| 普通用户 | `user` | 点位、打卡、图鉴、求助、举报、我的记录 |

其他任意 code 会自动创建一个独立测试账号。

---

## 四、局域网真机预览

真机上 `127.0.0.1` 指向手机自己，必须换成电脑的局域网 IP。项目提供脚本自动探测，避免手填或猜 IP：

```bash
# 项目根目录执行
node scripts/setup-lan.js
```

脚本会：

- 遍历本机网卡，优先 `192.168.*` / `10.*` / `172.16~31.*`，避开 Docker / WSL / VPN 虚拟网卡；
- 把结果写进 `miniprogram/config/env.js` 的 `LAN_IP`，并打印候选地址；
- 真机平台（iOS / Android）在 `env.js` 中自动把 `BASE_URL` 切到 `http://<IP>:8080`，
  开发者工具仍走 `127.0.0.1`，互不干扰。

然后：

1. 手机与电脑连**同一个 WiFi**；
2. 电脑防火墙放行 **8080** 端口；
3. 微信开发者工具点「预览」扫码；
4. 若脚本选中的 IP 不对，把 `env.js` 里 `LAN_IP` 改成打印出来的其他候选地址，重新编译。

> **图片为什么真机也能显示**：`UploadService` 不再写死 `localhost`。当 `UPLOAD_DOMAIN` 留空时，
> 后端按上传请求的 Host（含 `X-Forwarded-*`）动态生成图片 URL，
> 开发者工具返回 `http://127.0.0.1:8080/files/...`，真机返回 `http://<局域网IP>:8080/files/...`。

---

## 五、点位数据：开箱可用的演示数据，以及如何换成真实校园点位

**当前库里已经有数据**：3 个在用投喂点 + 3 条打卡动态，全部位于沈阳理工大学内部，
以校园中心 `41.7148200, 123.4497200`（GCJ-02）为基准，距离 0m / 37m / 37m，
都在 150m 打卡阈值内 —— 首页能看到点位，直接可以打卡。
V1 那 3 条北京点位仍保留在库里但 `status=1`，不参与展示，历史打卡引用也没断。

校园坐标的唯一来源是 `miniprogram/config/campus.js`
（`CAMPUS_CENTER` / `CAMPUS_NAME` / `MAP_SCALE` / `CAMPUS_RADIUS`）：
首页地图初始中心、选点页默认中心、点位校准按钮、命令行脚本都从这里读，**改一处全项目生效**。

换校区、换电脑或执行过 `docker compose down -v` 后，用下面任意一种方式重建：

**方式 A：小程序内一键校准（推荐，不用命令行）**

`admin` 登录 → 我的 → 点位管理 → 顶部「按校园中心校准 3 个点位」。
以 `campus.js` 的校园中心为基准：同名点位已存在但坐标偏离时执行更新（保留 id 与历史打卡引用），
不存在才新建；已对齐的自动跳过，可重复点。

**方式 B：命令行脚本（可复现、可批量）**

```bash
node scripts/seed-demo-points.js                            # 用 campus.js 的校园中心
node scripts/seed-demo-points.js --checkins false            # 只校准点位
node scripts/seed-demo-points.js --lat <纬度> --lng <经度>    # 临时覆盖中心
```

脚本用 dev 测试账号登录，校准 / 创建 3 个点位；仅在新建点位时顺带生成一条打卡动态，
让点位详情、我的打卡、数据看板都有内容。可选 `--host http://<局域网IP>:8080`。
按名称 + 5m 偏差去重，可重复执行；**不内置第二套学校坐标**，默认直接读 `campus.js`。

**方式 C：录入正式校园点位**

手动：点位管理 → 新增点位 → 地图选点（选点页默认中心就是校园，拿到的天然是 GCJ-02）。
批量：按 **`docs/校园点位数据模板.md`** 的格式提供数据，生成 `V3__campus_points.sql`
（只 `INSERT`，不动已执行的 V1/V2，避免 Flyway checksum 冲突），`docker compose restart app` 生效、不清库。

> ⚠️ 坐标系必须是 **GCJ-02（火星坐标）**。百度地图输出 BD-09、GPS 原始输出 WGS-84，
> 直接填会产生数百米偏移 —— 这正是「定位不准」「打卡永远提示距离过远」的根因。
> 小程序统一用 `wx.getLocation({ type: 'gcj02' })`，后端 Haversine 阈值 `app.checkin-max-distance: 150` 米。

---

## 六、功能清单（对照项目计划书逐条）

| 模块 | 功能 | 入口 |
|---|---|---|
| 登录权限 | dev 登录、JWT 双 token 自动续期、登录/管理员守卫、退出登录 | 登录页 / 我的 |
| 点位 | 地图展示、搜索、标记点击、点位详情、管理员增删改 | 首页 / 点位管理 |
| 打卡 | 选点位、真实定位、150m 防作弊、30 秒幂等、照片上传、备注、成功页 | 打卡页 |
| 打卡记录 | 我的打卡、点位动态流分页、删除自己的记录 | 我的打卡 / 点位详情 |
| 猫咪档案 | 图鉴列表、详情、登记/编辑、图片、状态流转、管理员审核 | 图鉴 / 档案表单 |
| 求助上报 | 定位/手动选点、紧急程度、照片、联系方式、关联点位、提交 | 求助页 / 猫咪详情 |
| 内容审核 | 求助 / 档案 / **举报** 三类审核，通过/驳回/处理结论回显 | 审核中心 |
| UGC 举报 | 举报档案/打卡/求助、我的举报、管理员处理、结论回显 | 图鉴 / 猫咪详情 / 我的记录 |
| 个人中心 | 昵称修改、头像上传、我的上报/档案/举报三 tab、管理入口 | 我的 |
| 数据看板 | 今日打卡、累计、待审核数、近 7 天趋势图 | 数据看板 |
| 图片 | 选择/压缩/上传/预览/删除，真机可达，失败有明确提示 | 图片上传组件 |

---

## 七、建议的完整验收流程

1. 打开首页，确认地图初始中心在沈阳理工大学、顶部显示当前真实定位坐标、地图已显示 3 个投喂点、下方「附近投喂点」有列表（若为空，按第五节方式 A 一键校准）
2. 切 `user` 登录 → 点地图标记进点位详情，能看到已有的打卡动态
3. 打卡页选该点位 → 定位 → 上传照片 + 备注 → 提交 → 打卡成功页
4. 点位详情页动态流出现该记录，可「加载更多」
5. 图鉴 → 登记一只猫（提交后进入待审）→ 我的记录「我的档案」tab 可见
6. 猫咪详情 → 「上报求助」→ 定位 → 填紧急程度/描述/联系方式 → 提交
7. 图鉴页 / 猫咪详情 → 「举报」→ 填写理由 → 我的记录「我的举报」tab 可见
8. 切 `admin` → 审核中心三个 tab（求助上报 / 猫咪档案 / 内容举报）→ 通过 / 驳回 / 标记已处理
9. 切回 `user` → 我的记录三个 tab 查看处理结果、驳回理由、举报结论回显
10. `admin` → 数据看板看统计与近 7 天趋势图；我的 → 点头像换头像、改昵称

> dev 模式下备注含 `testbad` 或 `违规测试词` 会触发**模拟**内容安全拦截，可用于演示异常分支。

---

## 八、本期明确裁剪的能力

这些能力都需要用户暂时没有的外部凭证。**没有填任何占位 ID 假装可用**，而是从界面和后端链路上明确移除或标注。

| 能力 | 本期状态 | 替代方案 | 上线需要 |
|---|---|---|---|
| 订阅消息提醒 | 已裁剪，成功页改为「查看我的上报」 | 用户主动进「我的记录」查看进度 | 申请模板 ID、恢复 `wx.requestSubscribeMessage`、后端发消息 |
| 真实微信登录 | dev 模式 `code` 直接映射账号 | `admin` / `user` 测试账号 | `WX_DEV_MODE=false` + `WX_APPID` / `WX_SECRET` |
| 真实内容安全 `msgSecCheck` | dev 模式本地关键词模拟 | 关键词拦截可演示分支 | 关闭 dev 模式，后端自动接真实接口 |
| `msgSecCheck` 之外的 COS 存储 | 本地磁盘 `local` 模式 | Docker 卷 `upload_data` 持久化 | `UPLOAD_MODE=cos` + 4 个 COS 变量 |
| HTTPS / 域名备案 / 合法域名 | 未配置 | 开发者工具勾选「不校验合法域名」 | 域名 + 证书 + `deploy/nginx.conf` + 小程序后台域名白名单 |
| 生产 JWT 密钥 / 数据库密码 | 仍是开发默认值 | 仅本地可用 | 上线前必须替换 |

---

## 九、本次补全与修复清单

按首轮「需求 ↔ 实现差集」编号，全部已落代码并验证：

| 编号 | 问题 | 处理 |
|---|---|---|
| D-01 | 求助页读 `loc.latitude/longitude`，实际返回 `{lat,lng}` | 统一 `utils/location.js` 返回结构，求助页改用 `lat/lng` |
| D-02 | 求助前后端字段 / `urgency` 枚举断裂（前端 1/2/3，后端 0/1/2） | 补齐 DTO/实体/VO/Service `pointId`、`contact`；前端与样式统一 0/1/2；V2 加列 |
| D-03 | 看板 `trend` 算出来却没 `setData`，趋势图永远不显示 | 写入 `trend` / `trendMax`，wxml 改用 `trend` |
| D-04 | 我的上报用 `handleNote`，后端字段是 `handleResult` | 字段统一，处理结论正常回显 |
| D-05 | `if (!requireLogin()) return` 对 Promise 永远为真 | 新增同步布尔守卫 `guardLogin` / `guardAdmin`，替换 8 处页面 |
| D-06 | `pendingPointId` 在 `onLoad` 读，`switchTab` 不触发 | 改到 `onShow`，点位预选生效 |
| D-08 | `updateMe` 有接口无界面 | 我的页新增昵称修改、头像上传 |
| D-09 | `cat.my()` / `point.checkins()` 是死代码 | 「我的记录」三 tab + 点位动态分页 + 加载更多 |
| D-10 | 举报只有一个 `showModal` | 新增 `content_report` 表 + 4 个接口 + 提交/审核/回显完整闭环 |
| D-13/14 | README 说预置 `touristappid` 但实际不是；两个配置文件基础库版本不一致 | `appid` 统一 `touristappid`；两个配置文件的 `libVersion` 统一为 `3.17.6`（工具实测可用版本，见「三、快速启动」） |
| D-15 | README 里模板 ID 路径指向不存在的文件 | 本版 README 全面重写 |
| D-16 | 定位授权被拒后无任何恢复路径 | 新增 `getSetting` / `openSetting` / `chooseLocation` 兜底 |
| D-17 | 毛色前端 20 字、后端 16 字、DB `VARCHAR(16)` | 前端 `maxlength` 统一 16 |
| D-18/19 | `renderPoints` 无效第二参数；`silent` 被拼进 query | 均已清理 |
| D-21 | `status-tag` 顶部 `MAP` 常量从未使用 | 删除死代码 |
| 坐标 | 首页初始中心 `0,0`、选点页飘到别的城市、示例点位在北京 | `campus.js` 统一校园中心 GCJ-02；首页初始中心 + `includePoints` 同时框住当前位置与所有点位、顶部显示每次进入的真实坐标；选点页传默认中心；V2 下架北京示例点位；3 个点位校准到校园内 0 / 37 / 37m |
| 空数据 | 清库后首页点位为空，看起来像「后端啥都没有」 | 新增 `scripts/seed-demo-points.js` 与点位管理页「按校园中心校准 3 个点位」，按名称 + 5m 偏差去重、可重复执行 |
| 管理端点位状态 | `status` 判断写反，展示中的点位显示成「已下线」且看不到下线按钮 | `packageAdmin/pages/points/index.wxml` 改为 `status === 0` 为展示中 |
| 图片 | 返回 `localhost` 真机不可达；上传失败被 `.catch(() => {})` 吞掉 | 动态 Host + 真实错误提示 |
| 冷启动 | 首次请求可能早于登录完成导致 401 | `app.globalData.loginReady` + 请求层等待，`skipAuthWait` 防死锁 |
| 配置 | Compose `version` 废弃警告 | 已移除 |

> 说明：`thumbUrl`（上传返回的缩略图地址）后端照常返回，前端上传组件用本地临时路径做预览，
> 表单值仍是完整 URL 数组，属于有意的简化，不影响任何功能。
> `store/` 为预留空目录，当前状态放在 `app.globalData`。

---

## 十、接口约定

统一前缀 `/api/v1`，返回 `{ code, message, data }`，`code = 0` 成功；`40100` 未登录。
分页统一 `{ list, total, page, size }`，`size` 后端上限 50。

| 分组 | 接口 |
|---|---|
| 认证 | `POST /auth/login`、`POST /auth/refresh` |
| 用户 | `GET /users/me`、`PUT /users/me` |
| 点位 | `GET /points`、`GET /points/{id}`、`GET /points/{id}/checkins` |
| 打卡 | `POST /checkins`、`GET /checkins/my`、`DELETE /checkins/{id}` |
| 猫咪 | `GET /cats`、`GET /cats/{id}`、`POST /cats`、`PUT /cats/{id}`、`GET /cats/my` |
| 求助 | `POST /rescues`、`GET /rescues/my` |
| 举报 | `POST /reports`、`GET /reports/my` |
| 上传 | `POST /upload`（multipart 字段名 `file`，返回 `{url, thumbUrl}`）、`GET /files/**` |
| 管理 | `GET /admin/reviews`、`POST /admin/reviews/{targetType}/{targetId}`、`PUT /admin/rescues/{id}/status` |
| 管理 | `GET|POST|PUT|DELETE /admin/points`、`GET /admin/cats`、`PUT /admin/cats/{id}/status` |
| 管理 | `DELETE /admin/checkins/{id}`、`GET /admin/stats` |
| 管理 | `GET /admin/reports`、`POST /admin/reports/{id}/handle` |

状态机：

- 求助 `0 待审 → 1 处理中 → 2 已解决 / 3 驳回`
- 档案 `0 待审 → 1 上架 / 2 驳回 / 3 离校`
- 举报 `0 待处理 → 1 已处理 / 2 已忽略`
- 点位 `0 在用 / 1 已下线`

---

## 十一、生产上线切换清单

按顺序逐项确认（都在 `docker-compose.yml` 的 `app.environment` 或环境变量中）：

1. `WX_DEV_MODE=false`，并配置 `WX_APPID` / `WX_SECRET`（真实微信登录 + 内容安全）
2. `JWT_SECRET` 换成 32 位以上强随机串；`DB_PASS` / `MYSQL_ROOT_PASSWORD` 换掉
3. `UPLOAD_DOMAIN=https://<你的域名>`；或 `UPLOAD_MODE=cos` + `COS_SECRET_ID` / `COS_SECRET_KEY` / `COS_REGION` / `COS_BUCKET`
4. 域名备案 + HTTPS 证书，用 `deploy/nginx.conf` 反代 8080；`local` 模式必须保留 `upload_data` 持久卷
5. 小程序后台「开发管理 → 服务器域名」配置 `request` / `uploadFile` / `downloadFile` 合法域名
6. `miniprogram/config/env.js` 把 `ENV` 改为 `prod`，并把 `prod.BASE_URL` 换成真实 HTTPS 域名
7. `project.config.json` 的 `appid` 换成真实小程序 AppID
8. **订阅消息**：本期已裁剪。需要恢复时，在微信公众平台申请模板，
   把 ID 配到 `WX_TMPL_REVIEW` / `WX_TMPL_RESCUE`，并在打卡成功页重新接入
   `wx.requestSubscribeMessage`（旧 README 提到的 `TEMPLATE_IDS` 文件位置已不存在，请勿照抄）
9. 微信认证（头像昵称、订阅消息等完整能力需要）

---

## 十二、常见问题

| 问题 | 解决 |
|---|---|
| 首页没有点位 / `/api/v1/points` 返回空 list | 说明点位被清掉了。按第五节方式 A 在点位管理页「按校园中心校准 3 个点位」，或直接跑 `node scripts/seed-demo-points.js` |
| 后端「啥都没有」？ | 只有点位需要现场生成；`user`、`cat`、`checkin_record`、`rescue_report` 都有种子数据，可直接看 `/api/v1/cats` 验证 |
| 提示「正在获取当前位置」不消失 | 未授权定位。现在首页会先显示校园中心地图，点提示手动选点，或到小程序设置里打开位置权限 |
| 首页地图 / 点位离真实位置很远 | 首页顶部显示当前真实坐标及与校园中心的偏差；超过 500m 自动对齐到校园点位并告警。检查开发者工具 `Sensor »` 的模拟位置是否被改过，或把 `campus.js` 的校园中心改成实际位置 |
| 打卡总提示「距离过远」 | 150m 防作弊生效。先看首页顶部的当前定位坐标与偏差，确认人在校园内；点位坐标均为 GCJ-02 |
| 经纬度在哪里看 | ① 首页顶部蓝色条显示每次进入的真实坐标并可复制（含与校园中心的偏差）；② `admin` → 点位管理 → 顶部「当前定位」、点位卡片、选点后的表单都显示坐标；③ 调试器 Console 看 `[定位] GCJ-02 经纬度` 日志；④ Network → `points?lat=&lng=` 的 Query 参数；⑤ 调试器 `Sensor »` → Geolocation / 模拟器右上角定位图标。详见 `docs/校园点位数据模板.md`「经纬度在哪里看」 |
| 控制台报 `window.__global.getActiveAppWindow ... is not a function`、模拟器白屏 | **不是业务代码报错**，是调试基础库与旧版开发者工具不匹配。先「清缓存 → 清除模拟器缓存」后重新编译（工具自动更新基础库后通常就好了）；仍报错就把两个配置文件的 `libVersion` 都降到 `3.10.1`，完全关闭工具重开；或升级开发者工具到 2.01.x |
| `request:fail` | 后端没启动，或没勾选「不校验合法域名」 |
| 真机连不上后端 | 先跑 `node scripts/setup-lan.js`；确认同 WiFi、防火墙放行 8080、`LAN_IP` 选对网卡 |
| 真机图片不显示 | 确认 `UPLOAD_DOMAIN` 留空（默认动态 Host）；清掉小程序缓存重新编译 |
| 上传照片没反应 | 新版会显示具体失败原因。常见原因：后端不可达、文件超过 10MB、目录不可写 |
| 401 / 登录态失效 | token 会自动刷新重试；持续 401 就重新登录 |
| 想重置全部数据 | `docker compose down -v` 后重新 `up -d --build`（**会清空数据卷**） |
| Flyway checksum 报错 | 不要修改已执行的 `V1`/`V2`；新变更一律新增 `V3__*.sql` |

---

## 十三、技术要点

- **数据库 7 张业务表**：`user` / `feeding_point` / `checkin_record` / `cat` / `rescue_report` / `review_log` / `content_report`（V2 新增），Flyway 启动自动迁移
- **认证**：JWT 双 token（access 2h + refresh 30d），`utils/request.js` 统一等待 `loginReady` 并自动续期
- **坐标**：全链路 GCJ-02 + Haversine ≤150m + 30 秒重复打卡幂等
- **图片**：`local` 模式落 Docker 卷，URL 按请求 Host 动态生成，天然适配开发者工具与真机
- **性能**：主包 6 页 + 2 分包 + `preloadRule` + `lazyCodeLoading: requiredComponents`
- **可观测性**：上传、定位、提交失败均有明确文案，不再静默吞错

---

## 十四、验收自查命令

```bash
# 1. 容器状态
docker ps --filter name=xiaomiao

# 2. 迁移是否都成功
docker exec xiaomiao-mysql mysql -uroot -proot123456 xiaomiao \
  -e "SELECT version,description,success FROM flyway_schema_history;"

# 3. 公开接口
curl http://localhost:8080/api/v1/points
curl http://localhost:8080/api/v1/cats

# 4. dev 登录（应返回 token）
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" -d "{\"code\":\"admin\"}"

# 5. 小程序 JS 语法全量检查（项目根目录）
node -e "const fs=require('fs'),p=require('path');function w(d){fs.readdirSync(d,{withFileTypes:true}).forEach(e=>{const f=p.join(d,e.name);if(e.isDirectory())w(f);else if(f.endsWith('.js'))require('child_process').execFileSync(process.execPath,['--check',f]);});}w('miniprogram');w('scripts');console.log('JS OK');"
```
