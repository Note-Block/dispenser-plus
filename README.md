# DispenserPlus

> Paper/Purpur 1.21.11 插件 · 仓库 `dispenser-plus` · 版本 `1.0.0`

## 简介

发射器可以用工具破坏前方方块，并给正前方一格的玩家或动物投喂食物。

## 功能

- 发射器内放入常见工具（镐、斧、铲、锄、剑、剪刀），破坏正前方方块并按玩家破坏方式掉落和给经验；工具不消耗耐久。
- 食物只作用于正前方一格内的实体，随机选择并跳过不满足条件的实体。
- 玩家：饥饿值不足时立即进食并应用食物效果；创造/旁观或已满饥饿则跳过。
- 成年动物：原版繁殖食物且未处于待繁殖/繁殖冷却时进入待繁殖；幼年动物：喂食加速成长。
- 玩家进食后的碗、玻璃瓶等剩余物丢在玩家脚下，不进入背包。
- 如果正前方所有实体都不满足条件，则不取消事件，由原版发射器处理（通常是投掷物品）。
- 任何原版发射器有行为的物品完全交给原版处理，不覆盖。

## 命令

| 命令 | 用法 | 说明 | 权限 |
| --- | --- | --- | --- |
| `dispenserplus` | `/dispenserplus reload` | DispenserPlus admin commands | `dispenserplus.admin` |

## 权限

| 权限 | 说明 | 默认 |
| --- | --- | --- |
| `dispenserplus.admin` | Allows reloading DispenserPlus | `op` |

## 配置

默认配置见 [`src/main/resources/config.yml`](src/main/resources/config.yml)。插件首次启动后在服务器 `plugins/` 对应数据目录生成 `config.yml`。

- `features.tool-break`：工具破块开关。
- `features.feed-animals`、`features.feed-players`：动物/玩家喂食开关。
- `settings.drop-experience`：工具破坏方块是否给经验。

## 注意

- 如果服务器同时安装 PurpurExtras，请关闭其 `dispenser.break-blocks` 下的 tool 相关选项，避免它先于本插件处理发射器。
- 本插件只处理没有原版发射器行为的物品；例如剪刀、骨粉、刷怪蛋等仍按原版行为执行。

## 构建

### 环境要求

- JDK 21
- Paper API 1.21.11（`paper-api-1.21.11-R0.1-SNAPSHOT.jar`）
- Paper API 的传递依赖（Adventure 4.26.1、Gson 2.13.2 等）；通过 `-LibsDir` 指定所在目录

### 编译

在仓库根目录执行：

```powershell
pwsh ./build.ps1 `
  -JdkHome "C:\path\to\jdk-21" `
  -PaperApiJar "C:\path\to\paper-api-1.21.11-R0.1-SNAPSHOT.jar" `
  -LibsDir "C:\path\to\libs"
```

说明：
- 如果 JDK 21 的 `javac` 已在 `PATH` 中，可以省略 `-JdkHome`。
- `-LibsDir` 会加入目录下所有 `.jar`；其中需要包含 Paper API 的传递依赖（Adventure、Gson、bungeecord-chat 等）。仓库不包含 Paper API 及其传递依赖。
- 构建脚本会把 `src/main/resources` 的内容打到 jar 根目录。
- 产物：`dist/DispenserPlus.jar`；仓库中已包含一次由当前源码构建的产物。

## 源码结构

```text
src/main/java/      Java 源码
src/main/resources/ plugin.yml、默认配置等资源
build.ps1           构建脚本
dist/               编译后的插件 jar
```
