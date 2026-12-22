# 网页端生成 APK（无需安装 Android Studio）

本项目已配置 GitHub Actions 云端编译。编译成功后会生成 `app-debug.apk`。

## 第一次使用

1. 登录 https://github.com/ 并创建一个新仓库，例如 `SuiXinShuaTi`。
2. 在仓库页面选择 **Add file → Upload files**。
3. 将本项目文件夹 `SuiXinShuaTi` 里面的**全部内容**上传到仓库根目录（包括隐藏目录 `.github`）。
   - 关键检查：仓库根目录应直接看到 `app`、`build.gradle.kts`、`settings.gradle.kts` 和 `.github`。
   - 不要把外层 `SuiXinShuaTi` 文件夹再套一层上传。
4. 点击 **Commit changes**。
5. 打开仓库顶部的 **Actions** 页面，选择 **Build Android APK** 工作流。
6. 点击 **Run workflow → Run workflow**。首次 push 到 `main` 时也会自动触发编译。
7. 等待任务显示绿色成功标记。进入该次运行页面底部的 **Artifacts**，下载 `SuiXinShuaTi-debug-APK`。
8. 解压下载的 ZIP，得到 `app-debug.apk`，传到安卓手机安装。

## 说明

- 这是 debug APK，适合个人测试和安装；不是发布到应用商店用的签名 release 包。
- GitHub Actions 首次运行需要联网下载 Gradle、Android SDK 和依赖。
- 如编译失败，打开 Actions 运行记录，复制红色报错部分发给 ChatGPT，可继续排查。
- 本工作流使用 JDK 17、Gradle 8.9、Android SDK 35，与项目当前 Android Gradle Plugin 8.7.3 配套。
