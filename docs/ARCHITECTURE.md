# 架构说明

## 目标

单模块 Android 应用，离线优先，领域逻辑可纯 JVM 测试，界面使用 Jetpack Compose。

## 分层

```text
core/
  model/      PassPackage、HolidayTable、HolidayPeriod
  time/       CommuteCalendar、日期格式化
  fare/       FareRules（90 元门槛、9 折）
  planner/    PlannerInput、PlannerEngine、PlanResult
data/
  holiday/    assets/holidays_cn.json -> HolidayTable
  calendar/   CalendarContract 只读扫描
  settings/   DataStore Preferences
ui/
  PlannerViewModel、PlannerUiState
  screens/    PlannerScreen、SettingsScreen、About、Document
  components/ 卡片、日期选择、数字输入
  theme/      Material 3 品牌色与排版
```

依赖方向：`ui -> core`、`ui -> data -> core`；`core` 不依赖 Android。

## 数据流

1. `SettingsRepository` 从 DataStore 读取设置。
2. `PlannerViewModel` 合并设置、内置/在线节假日与额外日期。
3. 构造 `PlannerInput`，在 `Dispatchers.Default` 调用 `PlannerEngine.plan`。
4. `PlanResult` 回到 `StateFlow`，Compose 重组展示。
5. 设置变更立即写回 DataStore，并触发一次 60ms 防抖的重新计算。

## 关键设计

- **纯 Kotlin 引擎**：不依赖 Android，便于覆盖边界条件；金额全部用“分”的整数，避免浮点误差。
- **逐日动态规划**：以 180 天为视界，状态为（第几天，当月累计消费状态）。计次票有效窗口内没有决策，直接跳到窗口结束/用完的次日，降低状态数。
- **购票麻烦成本**：每次买票计入默认 5 元的心理/操作成本，避免为 1—2 元反复换票；该成本不进入展示的“实际花费/节省”。
- **候选首购提取**：在 DP 最优值附近（默认 1 元容差）选择最早的首购日，避免同成本下推荐更晚的日期。
- **固定套餐**：`fixedPackage` 只保留一档，回答“只买 45 次的话什么时候买”。
- **默认离线**：只有用户点击“检查更新”时才通过 HTTPS 访问 holiday-cn CDN；没有远程配置、统计、崩溃上报。

## 线程与性能

- 计算在 `Dispatchers.Default`；视界 180 天、搜索 90 天，状态为稀疏的“当月累计”值，单次计算通常在几十毫秒量级。
- 输入变更使用 60ms 防抖并取消上一次任务，避免连续输入票价时卡顿。
- 结果不可变，Compose 只做展示。

## 持久化

- DataStore Preferences：计划日、票价、乘次、工作日、额外日期、套餐、麻烦成本、隐私同意；在线节假日缓存单独存为私有 JSON 文件。
- 日期用 epochDay 存储；集合用逗号分隔。
- 清除数据会清空 DataStore 并回到首次启动状态（隐私弹窗重新出现）。

## 权限

| 权限 | 用途 | 是否必需 |
| --- | --- | --- |
| `INTERNET` | 用户在设置页手动检查节假日更新 | 否（不联网也可完整测算） |

没有日历、定位、存储、通讯录、电话、通知等权限。

## 构建

- Kotlin 2.2.0，AGP 8.11.1，Gradle 8.13，JDK 17。
- `compileSdk = 36`，`targetSdk = 36`，`minSdk = 26`。
- Compose BOM 2025.06.01，Material 3。
- 单模块 `:app`，版本目录 `gradle/libs.versions.toml`。

## 测试

- JVM 单元测试：票价门槛、节假日/调休、四档选择、关键日期、分段金额、JSON 解析。
- 引擎测试使用固定测试数据（`TestHolidayData`），避免随 assets 更新而漂移。
- 未包含仪器测试；Compose 界面通过构建与手工/预览验证。
