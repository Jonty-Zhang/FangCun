# 方寸 · FangCun

> 方寸之间 · 从容不乱

面向大学生的 Android 时间块管理 App，用四象限组织每天的时间。

当前版本：**5.2**（versionCode 15），各版本改动见 [CHANGELOG.md](CHANGELOG.md)。

## 功能

- 双日时间轴：今明两天并列，10 个固定时段，15 分钟粒度
- 四象限配色：重要紧急（红）、重要不紧急（黄）、紧急不重要（蓝）、不重要不紧急（绿）
- 手势操作：双击空白新建、单击看备注、双击完成、长按拖动
- 未完成清单：拖回时间轴的空闲处即可重新安排
- 提醒：到点提醒与提前 15 分钟提醒
- 桌面小组件：双日与单日两种
- 课表导入：按学期录入，支持单双周与指定周次
- 熄屏全屏提醒
- 循环任务：可设开始日期、截止日期或循环次数
- DDL 倒计时：独立板块，与日程任务双向同步

## 构建

需要 JDK 17 或更高版本和 Android SDK 35，支持 Android 8.0（API 26）及以上的手机。

```bash
./gradlew :app:assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`，也可以用 Android Studio 打开仓库根目录直接运行。

国产手机需在系统设置里为“方寸”开启自启动、后台活动和通知权限，提醒才能准时弹出。

## 版本

每个版本对应一个提交和一个标签，用 `git checkout v5.2` 这样的命令可以取回任意版本；`prototype/` 是最早的 HTML 原型。

## 技术栈

Kotlin、Jetpack Compose（Material 3）、Glance、AlarmManager，数据以 JSON 文件保存在本机。
