# 版本维护与发布流程

## 版本号规则

- `versionName` 使用语义化版本：`MAJOR.MINOR.PATCH`。
- `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`。
- 当前 `1.2.1` → `10201`；`1.2.0` → `10200`；`1.1.4` → `10104`。
- `MINOR`/`PATCH` 不超过 99；超过则进位。
- 节假日数据年度更新、规则修正发 `PATCH`；新增功能发 `MINOR`；不兼容的模型/交互变化发 `MAJOR`。

## 发布前检查

1. 更新 `CHANGELOG.md`（Added/Changed/Fixed/Security）。
2. 运行 `scripts/bump-version.ps1 -Version x.y.z`，确认 `app/build.gradle.kts` 的 `versionCode`/`versionName`。
3. `./gradlew :app:testDebugUnitTest` 全部通过。
4. `./gradlew :app:lintDebug` 无 error。
5. `./gradlew :app:assembleRelease` 成功；确认 APK/AAB 使用正式签名。
6. 在真机/模拟器完成冒烟：首次启动隐私弹窗、日期选择、票价输入、四档切换、节假日在线更新成功/失败回退、恢复内置数据、清除数据、深色模式、大字体。
7. 隐私政策、权限、数据来源与商店信息一致。
8. 保留 `mapping.txt`、APK/AAB、签名证书指纹。
9. Git 提交、打 tag（`vX.Y.Z`）、推送。
10. 应用商店上传、填写更新说明、提交审核。

## 签名

仓库不包含正式签名文件。发布机创建 `keystore.properties`（已在 `.gitignore`）：

```properties
storeFile=/absolute/path/release.jks
storePassword=***
keyAlias=jicitong
keyPassword=***
```

在 `app/build.gradle.kts` 中读取并配置 `signingConfigs.release`（按团队密钥管理规范实现；不要把密码提交到仓库）。

## 命令

```bash
# 单元测试
./gradlew :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug

# Debug APK
./gradlew :app:assembleDebug

# Release APK/AAB（需签名配置）
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Windows 使用 `gradlew.bat`。

## 节假日数据更新

1. 国务院办公厅公布下一年安排后，更新 `app/src/main/assets/holidays_cn.json`。
2. 更新 `HolidayJsonTest` 断言、`TestHolidayData`（如用于引擎测试）。
3. 更新 `docs/DATA_SOURCES.md` 与 `CHANGELOG.md`。
4. 发 `PATCH` 版本，例如 `1.0.1`，更新说明写“节假日数据更新至 2028 年”。
5. 若数据覆盖不到用户所选日期，应用会提示“仅按周末推算”，并允许手动补充。

## 回滚

- 应用商店保留上一版 APK/AAB；出现严重问题时下架新版本并回滚。
- 由于本地数据只有设置，回滚不需要数据迁移；如需变更 DataStore 键，先写迁移。
- 记录每次发版的版本号、签名指纹、mapping 文件位置。




