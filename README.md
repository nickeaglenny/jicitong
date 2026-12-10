# 计次通（JiciTong）

上海地铁通勤计次票决策助手。输入**计划激活日**和**单程常规票价**，结合通勤规律、法定节假日/调休与每月满 90 元 9 折规则，算出：

- 现在买还是再等等；
- 买 35 / 45 / 60 / 90 次哪一档；
- 票期内会用掉多少次、剩多少次作废；
- 和全程刷交通卡相比能省多少钱。

> 非官方应用，与上海申通地铁集团有限公司无关联。票价、计次票与优惠规则以官方公告为准。

![计次通主界面](docs/screenshots/main-1.2.0.png)

## 功能

- 默认离线：无账号、无广告、无统计 SDK；仅在“设置—节假日数据”中手动点击时联网更新节假日。
- 内置国务院办公厅放假与调休安排；可选从 [holiday-cn](https://github.com/NateScarlet/holiday-cn)（MIT）更新，失败自动回退内置数据。
- 只申请 INTERNET 权限；不读取日历、定位、存储、通讯录等。
- 逐日成本模型：计次票 31 天有效（激活日 + 30 个自然日）、过期作废、同一时间仅持一份、用完才能续购。
- 计次票金额与乘次不计入满 90 元累计；常规票满 90 元后后续 9 折。
- 四档套餐对比、推荐激活日、购买提醒、逐日方案与节省金额。
- 支持固定套餐（只买 45 次）、额外休息/上班日、本月已累计金额、购票麻烦成本。
- 深色模式、大字体、无障碍描述、首次启动隐私弹窗。

## 快速开始

环境要求：

- JDK 17
- Android SDK Platform 36、Build-Tools 36.0.0
- Gradle 8.13（仓库自带 Wrapper，分发地址使用腾讯云镜像）

```bash
# 调试构建
./gradlew :app:assembleDebug

# 单元测试
./gradlew :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug
```

Windows 下使用 `gradlew.bat`。首次构建需要能访问 Google Maven / Maven Central；国内网络可在 `settings.gradle.kts` 中增加阿里云镜像。

安装包输出：`app/build/outputs/apk/debug/app-debug.apk`。

## 目录

```text
app/
  src/main/java/com/metrocommute/passadvisor/
core/            纯 Kotlin 领域层：票价、通勤日历、决策引擎
    data/            节假日 JSON/在线更新、DataStore 设置
    ui/              Compose 界面、ViewModel、主题
  src/main/assets/holidays_cn.json   内置放假安排
  src/main/res/raw/                  隐私政策、用户协议、更新记录
  src/test/                          单元测试
docs/              架构、算法、数据来源、合规、发布文档
scripts/           版本号维护脚本
.github/workflows/ CI
```

## 版本

当前 `1.2.1`（versionCode `10201`）。版本号规则、发布流程见 [docs/RELEASE.md](docs/RELEASE.md)，变更见 [CHANGELOG.md](CHANGELOG.md)。

## 文档

- [架构说明](docs/ARCHITECTURE.md)
- [算法与口径](docs/ALGORITHM.md)
- [数据来源](docs/DATA_SOURCES.md)
- [国内上架合规清单](docs/COMPLIANCE.md)
- [测试与验收](docs/TESTING.md)
- [应用商店资料草稿](docs/STORE_LISTING.md)
- [隐私政策](docs/PRIVACY.md)
- [用户协议](docs/USER_AGREEMENT.md)
- [发布流程](docs/RELEASE.md)

## 已知限制

- 只建模“每个通勤日固定乘 N 次”的通勤，不处理临时出行、加班、打车接驳。
- 计次票有效期按官方“激活当日及之后 30 个自然日”，共 31 天（含激活日）；如官方到期日不同，以官方为准。
- 内置节假日数据覆盖至 2027-12-31；之后按周末推算，可在设置中手动检查在线更新或补充额外日期。
- 在线更新依赖 jsDelivr/Fastly，网络不可用、CDN 故障或数据未发布时会失败并继续使用当前/内置数据。
- 不跟踪已购票的剩余次数；请在每次购票前重新测算。
- 满额优惠按同一支付渠道估算；混用交通卡与乘车码时实际累计可能不同。

## 许可

应用代码采用 MIT License，见 [LICENSE](LICENSE)。AndroidX、Kotlin、kotlinx.serialization 等依赖遵循各自 Apache-2.0 许可，见 [NOTICE](NOTICE)。



