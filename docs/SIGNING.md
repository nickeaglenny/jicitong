# APK 签名与 GitHub Release

## 本次生成的发布密钥

为 1.2.0 生成了独立发布密钥（不要使用 debug.keystore）：

- 密钥库：`.tools/release/jicitong-release.jks`
- 别名：`jicitong`
- 密码文件：`.tools/release/storepass.txt`、`.tools/release/keypass.txt`
- 证书 DN：`CN=JiciTong, OU=Personal, O=JiciTong, L=Shanghai, ST=Shanghai, C=CN`
- 证书 SHA-256：`5b528ed0240cbc1bad4ee553b1b26eb2417644507dabefc76f6dbdf9ee70ea68`

`.tools/` 已被 `.gitignore` 忽略。请把 `.jks` 和两个密码文件备份到密码管理器或加密盘；**不要提交、上传或发到 GitHub**。

## 签名命令

```powershell
$env:JAVA_HOME = (Resolve-Path '.tools\jdk-17.0.2').Path
& .tools\android-sdk\build-tools\36.0.0\apksigner.bat sign `
  --ks .tools\release\jicitong-release.jks `
  --ks-type JKS `
  --ks-key-alias jicitong `
  --ks-pass file:.tools\release\storepass.txt `
  --key-pass file:.tools\release\keypass.txt `
  --out dist\jicitong-1.2.0-release.apk `
  app\build\outputs\apk\release\app-release-unsigned.apk
```

校验：

```powershell
& .tools\android-sdk\build-tools\36.0.0\apksigner.bat verify --print-certs dist\jicitong-1.2.0-release.apk
& .tools\android-sdk\build-tools\36.0.0\zipalign.exe -c -v 4 dist\jicitong-1.2.0-release.apk
```

## 以后发版

- 必须继续使用同一个包名、同一个密钥库；否则已安装用户无法覆盖升级。
- 只改版本号后重新构建 unsigned release，再用上面的命令签名。
- 如果改用 Google Play App Signing，Play 会管理另一把签名密钥；GitHub APK 与商店安装包可能不能互相覆盖。
- 密钥丢失后，用户只能卸载重装（本地设置会丢失）。

## GitHub Release 步骤

1. 推送代码和 tag：`git push origin main --tags`。
2. 仓库 → Releases → Draft a new release，选择已有 tag `v1.2.0`。
3. 标题填 `计次通 1.2.0`。
4. 把 `dist/GITHUB_RELEASE_1.2.0.md` 内容粘贴到说明（把 `OWNER/REPO` 替换为实际仓库，或直接把 `main-1.2.0.png` 拖进编辑框）。
5. 上传附件 `dist/jicitong-1.2.0-release.apk`，不要上传 unsigned 或 debug APK。
6. 发布后校验 SHA-256：`7B8BF0DD4A104483463319C05C2F80605E133B7B2AE0A1BADB08E0DAEDB78FBF`。