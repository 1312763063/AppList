# AppList

一个Android应用，用于获取设备上已安装的应用列表。

## 功能特性

- 获取设备上所有已安装的应用列表
- 支持查询所有已安装的第三方应用
- 使用Apache POI库支持数据导出功能

## 技术栈

- **开发语言**: Java
- **构建工具**: Gradle (Kotlin DSL)
- **最低SDK版本**: 34
- **目标SDK版本**: 34
- **编译SDK版本**: 34

## 主要依赖

- AndroidX Core KTX
- AndroidX AppCompat
- Material Design Components
- Apache POI (用于Excel文件操作)
- XMLBeans

## 权限说明

应用需要以下权限：

- `QUERY_ALL_PACKAGES`: 用于查询所有已安装的应用包
- `READ_MEDIA_VISUAL_USER_SELECTED`: 读取媒体文件权限

## 构建说明

### 前置要求

- Android Studio Hedgehog 或更高版本
- JDK 8 或更高版本
- Android SDK 34

### 构建步骤

1. 克隆或下载项目
2. 使用Android Studio打开项目
3. 等待Gradle同步完成
4. 点击运行按钮或使用命令行：

```bash
# Windows
gradlew.bat assembleDebug

# Linux/Mac
./gradlew assembleDebug
```

## 安装说明

1. 构建APK后，安装到Android设备
2. 首次运行时，可能需要授予相关权限
3. 注意：`QUERY_ALL_PACKAGES` 权限在某些设备上可能需要特殊配置

## 项目结构

```
AppList/
├── app/
│   ├── build.gradle.kts      # 应用模块构建配置
│   └── src/
│       └── main/
│           ├── AndroidManifest.xml
│           ├── java/         # Java源代码
│           └── res/          # 资源文件
├── build.gradle.kts          # 项目级构建配置
├── settings.gradle.kts       # 项目设置
└── gradle/                   # Gradle包装器
```

## 版本信息

- **版本号**: 1.0
- **版本代码**: 1

## 注意事项

- 本应用需要 `QUERY_ALL_PACKAGES` 权限，该权限在Google Play上受到限制
- 某些设备制造商可能对查询所有应用包的功能有额外限制
- 建议在Android 14 (API 34) 或更高版本上使用

## 许可证

[在此添加许可证信息]

## 联系方式

[在此添加联系方式或项目链接]
