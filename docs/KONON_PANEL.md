# ExtBridge · Konon：Android 17 外接屏内屏控制

这是基于上游 v3.5.6 的非官方分支。只在 **USB-C 实体外屏 + DeX 独立桌面** 使用；镜像模式仍用原来的最低亮度功能。未在你的 HyperOS 实机验证。

1. **GitHub Actions 测试 2**（`com.kumuze.extbridge.v2.helper`）可和官方版或测试 1 共存，不要求卸载旧版。先停止旧服务，再打开手机上名叫 **ExtBridge · Konon 测试 2** 的应用，按原方式授权和激活。独立测试包首次不会继承旧版图标选择、服务授权和配置。**不要同时启用多套守护进程**。自签构建默认仍用 `com.kumuze.extbridge.helper`。
2. 接入外屏，先确认能在**外屏**用鼠标点击 Dock 控制面板。原来的「一键黑屏」是最低亮度遮罩，不是物理熄屏。
3. 从外屏 Dock 右下角电池·时钟卡片顶部的「内屏控制」点「试熄 15 秒」，观察内屏、外屏。内屏黑且外屏仍可用时，马上从同一个面板点**「立即恢复内屏」**。不要靠双击内屏，它只适用于原版遮罩。
4. 仅在试熄期间手动恢复成功后才允许「熄屏 15 分钟」。不能无限期关闭；可提前从外屏恢复。拔掉外屏、退出守护进程或辅助进程死亡时会尝试恢复。拔线检测有轮询延迟。若外屏也黑了，先等 15 秒，不要开启长时模式。
5. 兜底：已授权的 PC 可运行 `adb shell cmd display power-reset 0`。只有事先已授权才能依靠此路径。恢复的是系统显示策略，不会解锁、绕过锁屏或强制唤醒已正常休眠的手机。

## 原理／限制

特性只请求系统已提供的 `cmd display power-off 0` 和 `cmd display power-reset 0`，不改全局亮度、不调用整机休眠，不对外屏下发关屏。检查 Android 17、内外屏类型/状态、活动 DeX 会话、锁屏状态和可信客户端 Binder；命令不存在或不被授权时拒绝启用。厂商可能忽略请求或联动外屏，因此「请求已发送」并不等于物理上已熄屏。试验前确认手机无故障、外屏和鼠标都能操作；不要用故障设备作首次实验。

守护子进程先确认两条系统命令都存在，再执行 OFF；它独立持有有期限的租约。超时或父进程管道关闭都由子进程 RESET；恢复失败会允许重试。不拦截硬件电源键，不自动续期。强杀所有相关进程或系统服务自身异常仍不能保证恢复。未改变 UID / 签名认证逻辑，也不需要为此功能新增权限。

## Linux 或 WSL 构建

需要 JDK 21、Python 3、Android SDK Platform 37.0 和 build-tools 37.0.0，及上游公开 Gradle 依赖。根目录的 Windows 流程是上游流程，**本分支交付物请使用下面的隔离构建脚本**：

```sh
export ANDROID_HOME=/path/to/android-sdk
export PANEL_KEYSTORE="$HOME/konon-panel.p12"
read -rsp "本地签名口令: " PANEL_STOREPASS; echo; export PANEL_STOREPASS
# 首次才创建；不要把私钥或口令提交到仓库
keytool -genkeypair -storetype PKCS12 -alias extbridge -keyalg RSA -keysize 3072 \
  -validity 3650 -dname 'CN=ExtBridge personal fork' -keystore "$PANEL_KEYSTORE" \
  -storepass:env PANEL_STOREPASS -keypass:env PANEL_STOREPASS
tools/panel-test/run.sh
tools/build-panel-fork.sh
unset PANEL_STOREPASS
```

输出在 `build/panel/`，有 APK、签名摘要、校验和和与该包匹配的可选启动脚本。构建用相同证书签 APK，并将其公开指纹固定进守护进程；没有放宽签名校验。私钥不在 APK/仓库内。自行重编时同包名不同签名不会覆盖本次 APK。保留自己的签名以供后续更新。

## 420 DPI、外屏图标

- 控制台 → DeX 桌面配置 → 界面缩放密度 → **420** → 应用配置。只改 ExtBridge 的虚拟桌面，不改手机 DPI；变大后某些应用会转为紧凑布局，可切回 240。
- ExtBridge 外屏启动器 → **图标**（也可从左上角「DeX 桌面 ▾」进入）→ **选择桌面展示图标**。勾选表示显示；「保存」后立即应用并保留，取消不变，「恢复全部」清空筛选。隐藏项不会出现在外屏搜索中，但手机桌面、系统应用状态、已打开窗口均不受影响。这里选择哪些图标展示，不替换图标图片，也不控制 HyperOS 系统的扩展桌面。设置、系统安全中心和本应用入口不允许隐藏。
- 桌面管理菜单同样提供**立即恢复内屏**，不依赖网格中有任何图标。


### GitHub Actions 测试版

使用 **Build Konon Android 17 panel APK**，不要选择上游的 Release 工作流。已启用 Actions 的本 fork 推送到 `konon/android17-panel` 会构建；若工作流已在默认分支可手动触发。只使用宿主 runner 已接受许可的 Android SDK，不自动接受新条款。成功后从 `ExtBridge-Konon-Android17` 构件中取 APK 和 SHA256SUMS；不创建公开 Release。CI 每次构建生成一次性测试签名，因此不同次构建的 APK 不能直接覆盖；长期使用请改用上述自持签名的本地构建。原版的 Windows CI 不会替你生成这套隔离的签名。
