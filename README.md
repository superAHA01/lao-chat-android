# 老挝语群聊翻译（安卓）

监听 WhatsApp 通知 → 自动翻译成中文 → 弹一条中文通知。点一下按钮，把最近的群消息总结成四段。

**不 root、不登录账号、不碰 WhatsApp 协议，没有封号风险。**

## 安装（三步）

1. 打开仓库的 **Actions** 页面，点最新一次 `build apk`，在页面底部下载 `LaoChat-debug-apk`
2. 解压得到 `app-debug.apk`，传到手机安装（需要允许"安装未知来源应用"）
3. 打开 App，粘贴 API key → 保存

## 首次使用要开两个权限

| 权限 | 在哪开 | 为什么 |
|---|---|---|
| **通知使用权** | App 里点「① 开启通知使用权」→ 找到「老挝语群聊翻译」→ 打开 | 没有它就读不到 WhatsApp 的通知 |
| **通知权限** | 首次打开 App 时系统会弹窗，点允许 | 没有它翻译结果弹不出来 |

另外要在 **WhatsApp 里打开消息预览**：

> WhatsApp → 设置 → 通知 → 显示预览 / 通知内容 → 显示消息内容

关掉预览的话，通知里只有"你收到一条新消息"，App 就拿不到文字。

## 用法

群里有新消息时：

- 通知栏会出现一条中文译文，标题是群名或发送者
- 它同时把「原文 => 译文」存进本地
- 想通读一遍，回 App 点「② 总结最近的群消息」

总结输出四块：谁说了什么 / 要你做的事 / 生词 / 建议。

## 限制（说清楚，免得失望）

- **只能看到通知里显示的那部分文字。** 长消息被系统截断时，只能翻到前半截
- **只处理新消息。** 装上之前的聊天记录看不到
- **一次一条通知。** 同一个人连发五条，可能只抓到合并后的最后一条
- 老挝语口语缩写模型也可能不认识，会原样保留
- 金额、日期、地址这类关键信息，建议再确认一遍

## 隐私

- API key 明文存在手机本地（SharedPreferences），没有上传到任何服务器
- 消息只存在本机，最多保留 200 条，可以在 App 里清空
- 翻译请求会发到你配的模型服务商，走加密连接

## 换模型

`app/src/main/java/com/yyed/laochat/Api.kt` 顶部改两行：

```kotlin
private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
private const val MODEL = "qwen/qwen3.8-27b"
```

任何 OpenAI 兼容接口都能用。改完推一次，Actions 会自动重新编译。

## 结构

```
app/src/main/java/com/yyed/laochat/
├── MainActivity.kt   界面：填 key、开权限、总结、清空
├── WaListener.kt     通知监听服务 + 弹译文通知
├── Api.kt            调模型（只用 HttpURLConnection，无第三方库）
└── Store.kt          本地存储 + 老挝文检测
.github/workflows/build.yml   云端编译 APK
```

没有用任何第三方依赖，也没有用 AndroidX——目的只有一个：**让云端编译尽量一次就过。**
