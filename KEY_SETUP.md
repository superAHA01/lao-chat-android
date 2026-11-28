## 内置 key（不用在手机上填）

APK 可以在编译时自动带 key。做法：

1. 打开 https://github.com/superAHA01/lao-chat-android/settings/secrets/actions
2. 点 **New repository secret**
3. 名字填 `GEMINI_KEY`，值粘贴你的 `AIza...`
4. 再建一个 `GROQ_KEY`（可选，填了额度翻倍）
5. 回到 Actions 点 **Run workflow** 重新编译

之后每次编译出来的 APK 都已经配好，装上去直接能用。
状态栏会显示 `Gemini✓内置`。

**注意**：这个仓库是公开的，APK 里烧了 key 就等于 key 是公开的。
你的 key 是免费额度、没绑卡，最坏情况是别人用光你的每日额度。
**如果你以后给这个 key 绑了支付方式，必须马上删掉 Secret、换成不带 key 的版本。**

手动填的 key 优先级更高：如果哪天想覆盖内置的，在 App 里填一个再点保存就行。

