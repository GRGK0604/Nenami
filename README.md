# Nenami

<p style="text-align: center;">
    <img alt="Nenami，采用 Material Design 3 的 Nezha 安卓客户端" src="assets/banner.png">
</p>

**Nenami** 是 [Nezha](https://github.com/nezhahq/nezha) 服务器监控工具的 Android 客户端，采用 Material Design 3 设计语言构建。

---

## 功能特性

- **多实例管理** — 添加、编辑、切换多个 Nezha 服务端实例
- **三种认证模式** — 支持密码、Nezha PAT 和游客模式认证
- **实时节点列表** — WebSocket 实时推送节点状态（CPU / RAM / 磁盘 / 网络 IO）
- **节点详情看板** — 负载历史折线图、Ping 延迟趋势、服务器基础信息
- **SSH 终端** — 使用 Termux 的 ANSI/VT100 模拟器和渲染器，通过 WebSocket 传输输入和输出，支持触摸、特殊按键工具栏与字号调整
- **界面语言** — 简体中文
- **主题系统** — Material You 动态取色（Android 12+）+ 10 种预设配色，支持深色/浅色/跟随系统

## 截图

部分截图来自早期版本，面板名称和设置项可能与当前 Nezha 客户端不同。

<details>

<summary>点击展开</summary>

### 实例管理

<p style="text-align: center;">
    <img alt="添加实例" src="assets/addserver.png" width="360"> <img alt="实例列表" src="assets/serverlist.png" width="360">
</p>

### 日间/浅色模式

<p style="text-align: center;">
    <img alt="手机节点列表" src="assets/nodelist.png" width="360"> <img alt="手机节点详情" src="assets/nodedetail1.png" width="360">
</p>

### 夜间/深色模式

<p style="text-align: center;">
    <img alt="深色模式下的节点列表" src="assets/nodelistdark.png" width="360"> <img alt="深色模式下的节点详情" src="assets/nodedetaildark.png" width="360">
</p>

### 延迟监测与 SSH 终端

<p style="text-align: center;">
    <img alt="延迟监测" src="assets/nodedetail2.png" width="360"> <img alt="SSH 终端" src="assets/nodeterminal.png" width="360">
</p>

</details>

## 系统要求

| 项目 | 要求 |
|---|---|
| Android | 9.0（API 28）及以上 |
| 处理器架构 | ARM64（`arm64-v8a`） |
| 服务端 | 支持本文所列 `/api/v1` 接口的 Nezha 面板 |

## 构建

```bash
# 构建调试版
./gradlew assembleDebug

# 构建发布版
./gradlew assembleRelease

# 运行静态检查
./gradlew lintDebug
```

调试版和发布版均只打包 `arm64-v8a`，产物位于 `app/build/outputs/apk/`。远程终端无需本地 Shell，构建时排除 Termux 的本地伪终端库 `libtermux.so`。本地构建从仓库根目录的 `update.json` 读取版本号。构建发布版时，需将 `KEYSTORE_FILE` 指向签名文件，并设置 `KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。

### 手动发布

在 GitHub 仓库的 Actions Secrets 中配置 `KEYSTORE_BASE64`（签名文件的 Base64 编码）、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。

1. 进入 **Actions → Build & Release → Run workflow**，选择要发布的分支，填写新标签，例如 `v1.1.2`。
2. 工作流通过 Gradle 参数将标签对应的版本号传给本次 APK 构建，签名并校验版本后上传。示例标签对应的 Release 标题为 `v1.1.2`，附件为 `Nenami-v1.1.2-arm64-v8a.apk`。

标签采用三段数字，允许小写 `v` 前缀，数字不能带前导零。次版本和修订号均为 0 到 999。`versionName` 去掉 `v` 前缀，`versionCode` 按 `主版本 × 1000000 + 次版本 × 1000 + 修订号` 计算，范围为 1 到 2100000000。例如 `v1.1.2` 对应 `1.1.2` 和 `1001002`。

推送分支或标签不会触发构建。新标签指向本次运行的提交。若标签已指向其他提交，工作流会在构建前停止。

工作流不会修改或提交 `update.json`，也不会用它限制发布版本。应用内检查更新仍读取 `main` 上的这份文件。要让应用检测到新版本，请在发布后手动更新其中的版本号、下载链接和更新日志。

## 技术栈

| 库 | 版本 | 用途 |
|---|---|---|
| Kotlin | 2.3.10 | 主语言 |
| Jetpack Compose BOM | 2026.02.01 | UI 框架 |
| MD3 | — | 设计系统 |
| Voyager | 1.1.0-beta03 | 导航 + ScreenModel |
| Koin | 4.1.1 | 依赖注入 |
| Ktor | 3.4.1 | HTTP 客户端 + WebSocket |
| Room | 2.8.4 | 本地数据库（加密凭据存储） |
| Vico | 3.0.3 | 图表（Compose M3） |
| termux terminal-view | 0.119.0-beta.3 | 终端 ANSI/VT100 渲染 |
| DataStore Preferences | 1.2.0 | 用户偏好持久化 |

## 架构

主源码目录为 `app/src/`。Kotlin 代码位于 [java/com/sekusarisu/nenami](app/src/java/com/sekusarisu/nenami/)，界面资源位于 [res](app/src/res/)，应用入口和权限声明见 [AndroidManifest.xml](app/src/AndroidManifest.xml)。

应用采用 **MVI（模型、视图、意图）** 模式，按职责分为三层。

- **界面层** 使用 Compose 绘制页面，Voyager 负责导航。
- **领域层** 定义数据仓库接口，以及 `Node`、`ServerInstance` 等领域模型。
- **数据层** 实现数据仓库，使用 Ktor 访问面板，使用 Room 和 DataStore 保存本地数据。

每个页面遵循 **Contract 模式**，以嵌套的 `State` / `Event` / `Effect` 描述该页面的完整 MVI 契约。

### 导航流

```
ServerListScreen → AddServerScreen
                 → NodeListScreen → NodeDetailScreen → SshTerminalScreen
                 → SettingsHubScreen → SettingsScreen / AboutScreen
```

### 认证与网络

填写面板根地址（例如 `https://nezha.example.com`），保留反向代理的路径前缀，不要附加 `/dashboard/` 或 `/api/v1`。反向代理需要支持 WebSocket 升级。

- **账号密码**通过 `POST /api/v1/login` 获取 JWT。应用通过 `GET /api/v1/profile` 恢复会话，写操作会附带配对的 CSRF Cookie 和请求头。此接口没有单独的两步验证码字段。
- **个人访问令牌（PAT）**填写以 `nzp_` 开头的令牌。查看节点需要 `nezha:inventory:read`，历史负载、延迟与终端分别需要 `nezha:server:read`、`nezha:service:read` 和 `nezha:server:exec`。管理操作需要对应的写入或删除权限。
- **游客**只能访问面板公开的内容。开启强制认证时请改用密码或 PAT。

Nenami 使用独立的应用 ID `com.sekusarisu.nenami`。在 Android 12 及以上版本，Nenami 将应用数据排除在系统换机迁移范围之外。首次使用、换机、清除应用数据或卸载重装后，请在服务器管理页面手动添加面板。

Android 9 和 10 的应用锁使用系统锁屏凭据，Android 11 及以上使用强生物识别或设备凭据。

### 数据与功能范围

- 节点列表和详情页使用 `/api/v1/ws/server`。在线状态按面板时间与最后上报时间的 30 秒窗口计算。节点可同时属于多个分组。
- 实时图表从收到的状态帧开始积累。历史负载需要面板启用 TSDB。1、6、24 小时图表按面板时间截取一天的指标和延迟。切换时间范围时复用本次详情页的数据，下拉刷新后重新获取。缺失的负载指标不再影响其他指标。延迟数据是 ICMP、TCP 的分桶均值，接口未提供逐包丢包率。
- 新服务器由 Nezha Agent 首次连接时注册。新增和安装入口会引导到当前面板获取安装命令。分组成员关系在面板维护，按组绑定的监测任务会保留动态关联。
- 支持编辑服务器名称、备注、公开备注、显示顺序和访客可见性，以及管理 HTTP、ICMP 和 TCP 监测。批量排序逐项保存，若中途失败请刷新查看实际顺序。

## 许可证

本项目采用 [MIT 许可证](LICENSE)，同一文件中也列出了第三方许可声明。
