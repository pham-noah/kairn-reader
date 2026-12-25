<img src="docs/readme/cover.png" alt="Kairn —— 一款 Android 上的离线 EPUB 阅读器。一侧是满屏书封的书架，另一侧是黑底黑字的阅读页。" width="100%">

**一款 Android 上的离线 EPUB 阅读器。** 你的书架、你的笔记、你读到的地方，都留在你的手机上。

<p align="center">
<a href="README.md">English</a> · <a href="README.es.md">Español</a> · <a href="README.fi.md">Suomi</a> · <a href="README.ja.md">日本語</a> · <a href="README.vi.md">Tiếng Việt</a> · <b>简体中文</b>
</p>

<p>
<a href="https://github.com/pham-noah/kairn-reader/releases/latest"><img alt="最新版本" src="docs/readme/badge-release.svg"></a>
<img alt="Android 8.0 及以上" src="docs/readme/badge-android.svg">
<img alt="443 项测试，0 项失败" src="docs/readme/badge-tests.svg">
<img alt="Apache-2.0" src="docs/readme/badge-licence.svg">
<img alt="无遥测、无账号、不依赖 Play Services" src="docs/readme/badge-telemetry.svg">
<a href="https://discord.gg/tz42eZyNtD"><img alt="Discord" src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&labelColor=555&logo=discord&logoColor=white"></a>
</p>

<p><a href="https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk"><img alt="下载 Kairn 1.3.3 —— 已签名 APK，6.3 MB" src="docs/readme/button-download.svg"></a></p>

Kairn 读的是你已经拥有的书。不需要账号，不需要订阅，也没有任何要导入的东西：指给它一个文件夹，或者让它自己找你
手机里已有的 EPUB。Android 8.0 及以上。

| **书始终是你的** | **把书读出来** | **经得起核对** |
| --- | --- | --- |
| 书按内容识别，所以重命名或移动文件都不会丢掉任何一条高亮，也不会丢掉你读到的地方。阅读位置、笔记和设置都是应用目录里的纯文本文件，一本书一个——没有什么需要导出，因为没有任何东西被藏起来。 | 用手机自带的语音合成，从你所在的位置往下读到下一章，为一章里的每个名字配一种声音，标出正在朗读的那一句，并在锁屏状态下继续读。0.6 倍到 2.0 倍，按书设置。 | 每次改动都跑 443 项测试，仪器化测试跑在真机上，[SPEC_STATUS.md](SPEC_STATUS.md) 记录着测了什么、在什么设备上测、什么时候测——包括那些往坏的方向走的数字。 |

<p align="center">
<img src="docs/readme/library.png" width="29%" alt="深色主题下的书架：Library 标题，All、Want、Reading、Finished 四个筛选标签，一个显示 Pride and Prejudice 读到 6% 的 Continue reading 书架行，以及三列书封网格和下方的册数与排序栏。">
<img src="docs/readme/reader.png" width="29%" alt="阅读器以纯黑底色显示黑色正文：《Pride and Prejudice》的章节正文铺满页面，底部横栏显示书名、剩余 8 小时 32 分、进度滑块以及 More 和 Read aloud 按钮。">
<img src="docs/readme/library-ja.png" width="29%" alt="同一个书架切到日语：标题是 ライブラリ，标签是 読みたい 0、読書中 1、読了 1，书架行标题是 最近読んだ順，每本书的封面下标着 10%読了 和 42%読了；书名保持原本的语言。">
</p>

<p align="center"><sub><b>左：</b>书架，深色主题。<b>中：</b>在纯黑页面上阅读——底部横栏给出的是按你自己的阅读速度算出的剩余时间，
不是页数。<b>右：</b>同一个书架换成日语，它支持的六种语言之一：English、Español、Suomi、日本語、Tiếng Việt、简体中文。
三张都是应用的截图，画在跑测试的那台模拟器上。</sub></p>

## 它可以做什么

- **读 EPUB，中间没有服务器。** 指给它一个文件夹，或者让它扫描你设备上的 EPUB；它用
  [Readium](https://github.com/readium/kotlin-toolkit) 打开，全在手机上，离线完成。
- **把书读出来。** 系统语音合成、人物各配其声、跟随朗读的句子标记、熄屏继续播放，以及一个在你选的时长或
  章末停下的睡眠定时器。
- **记住你读到哪儿，记住你的笔记。** 高亮、笔记、书签、阅读位置和统计——都是文件，放在书旁边，用任何文件
  管理器都能打开的目录里。
- **能找东西。** 搜索书名，也搜索每本书的内部，第一遍之后建好缓存；目录、带「回到原处」按钮的脚注、整本书
  的进度滑块。
- **从哪儿都能把书弄进来。** 在电脑浏览器里把 EPUB 拖到那个页面上（走 Wi-Fi），或者浏览 Calibre 内容服务器
  或任何 OPDS 目录，想要的时候再把书拉下来。
- **长得像你读书的样子。** 五种页面色调直到纯黑、三套内置字体、你自己的页面色与字色组合、自动滚动、平板上的
  双栏，以及按时钟而不是按手机的猜测决定主题的夜间时间表。

<details>
<summary><b>其余所有功能</b></summary>

**阅读。** 翻页或滚动，自动滚动的速度按书设置；手指按在页面上时它停住，抬起来就接着走。字号、行距与段距、
页边距、两端对齐、断词和竖排——按书设置，一个动作就能把一本书恢复成你的默认值，还有一个「阅读默认值」页面
决定一本从未设置过的书用什么打开。暖光；只作用于本应用的亮度，或跟随系统；全屏。剩余时间按书的真实词数和
你自己的阅读速度算出来。选中一段文字可以复制、高亮、写批注、以纯文本分享，或用你已有的任何词典应用查词——
分享和查词都在选择工具栏里，两者都可以关掉。

**书架。** 网格或列表；属于某个系列的书会标出是第几部，而「系列」是一种把同一系列按自身顺序排在一起的排序；
一行「Continue reading」，带每本书的进度和你上次读到它的时间；排序、阅读状态、可以改名或删除的收藏与标签；
一次把多本书放进一个收藏或打上一个标签；监视文件夹；给没有封面的书生成封面；从任何文件管理器「用其他应用
打开」。长按一本书可以看到 **关于这本书**：系列、简介、出版社、日期、语言和文件大小，旁边是这本书自己的操作。

**笔记与备份。** 六种高亮颜色，在选中文字上写下的笔记可以之后再编辑，每章一个书签，每本书一个可跳转的列表，
删除高亮、笔记或书签后可以撤销，Markdown 导出。Kindle 的高亮可以从 Kindle 自己的 `My Clippings.txt` 导入，
靠把每条引文在书中找出来定位。阅读记录保存每天分钟数、连续天数和读完的册数。备份是一个 zip，可选把书的文件
也放进去；恢复可以合并或替换。在设置里指一次文件夹，每隔几天就会自动把一份备份放进去，只保留最新的几份。

**把书弄进来。** 从同一 Wi-Fi 下的电脑加书，打开传输页面，在浏览器里把 EPUB 拖上去；地址里带一个四位数的码，
网络上的其他东西都碰不到它。**目录**反过来：加上你的 Calibre 内容服务器地址（或任何 OPDS 目录），就能在手机上
浏览它的书架，只有点的时候才下载那本书。用户名和密码留在这台手机上，不会进入任何备份。

**语言。** English、Español、Suomi、日本語、Tiếng Việt 和简体中文，在设置里切换，不用离开应用；选「系统」就把
选择权交回手机。这个选择在重启之后依然有效。

</details>

## 打开一本书有多快

打开 EPUB 慢的那一部分，是弄清楚它的页面从哪里开始。Kairn 只在第一次打开时测一次，把结果写在书旁边，之后每次
打开都跳过那趟扫描。

| 什么 | 实测 |
| --- | --- |
| 第一次打开 *Frankenstein*（78,201 词） | 3,359 毫秒，只此一次——212 个位置写进一个 2.7 KB 的文件 |
| 同一本书第二次打开 | **1,001 毫秒**，此前是 1,440 毫秒 |
| 在重新打开的书上把滑块拖到约 65% | 落在 212 个位置中的第 133 个——跳转靠的是存下来的文件，不是页数 |
| 一个损坏的缓存文件 | 重新测量这本书并重写它：慢，但不会坏 |

缓存文件缺失、损坏或过期的书要多走一趟扫描。删掉 `PositionsCache`，那些存下的列表会自己退场。

<details>
<summary><b>这些数字是怎么测的，以及怎么在你自己手机上核对</b></summary>

上面每一个数字都是应用自己日志里的一行 `KairnPerf`，记录在 [SPEC_STATUS.md](SPEC_STATUS.md) 里——不是拿秒表
对着录屏掐出来的。书是 Project Gutenberg 的 *Frankenstein*，78,201 词；设备是跑仪器化测试的那台 Pixel 级模拟器，
所以这些数字请当成「这个开销长什么样」，而不是对你手机的承诺。

    adb logcat -s KairnPerf      # positions n=… cached, openBook …ms, per book

语音合成也这样测：引擎绑定（在那台模拟器上是 2,855 毫秒）跑在主线程之外，所以绑定期间阅读器照样能用；一章的
第一段声音出现在章节切分之后 233 毫秒。

</details>

## 安装

**[下载已签名的 APK](https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk)** ——
6.3 MB，版本 1.3.1，Android 8.0 及以上。

三步：在手机上打开链接，允许一次来自浏览器的安装，然后安装。每个版本都用同一把专用密钥签名，所以它能装在上一
个版本之上，你的书架、阅读位置和设置都会保留。

装好之后 Kairn 会自己更新：设置 › 关于 › **检查更新**（默认开启，每天一次）会提供新的 APK，下载它，与发布页
公布的体积核对，再交给 Android 自己的安装器。

<details>
<summary><b>F-Droid，以及自己编译</b></summary>

**F-Droid：** 还没进主仓库——等这个项目的提交历史达到审核者要求时再上。

发布密钥不在仓库里，也绝不能弄丢：只有它能装在已安装的版本之上。发布构建从仓库外的 `keystore.properties`
（用 `KAIRN_KEYSTORE_PROPS` 指向）里取 `storeFile`、`storePassword`、`keyAlias` 和 `keyPassword`；没有它就会失败，
除非传入 `-PallowUnsigned`，CI 和 F-Droid 就是这么构建的。

</details>

## 隐私

除非你启动 Wi-Fi 传输、从你添加的目录下载，或者把更新检查开着，Kairn 不会发出任何对外请求。分析统计：没有。
崩溃上报：没有。账号：没有。

传输服务器只负责监听：请求由电脑发出，服务器只在这个页面开着的时候存在，而且没有屏幕上显示的那串码就不会应答。
猜错会被罚等待，而这份等待是共享的，所以十六个并行连接也没法在一分钟里试遍一个四位数。

<details>
<summary><b>到底有什么离开手机，以及这些权限是干什么用的</b></summary>

更新检查每天最多一次请求，发给 `api.github.com`，向
[github.com/pham-noah/kairn-reader](https://github.com/pham-noah/kairn-reader) 询问它的最新发布。它把应用名和版本
作为 user agent 发出去，别的什么都不发——没有安装 ID，没有设备 ID，没有使用情况。它在设置里有单独的开关；关掉
之后，应用不会打开任何对外连接。

要 `INTERNET` 是因为哪怕只是监听，socket 也需要它。`MANAGE_EXTERNAL_STORAGE` 是可选的：它让扫描能看到设备上
已有的 EPUB，其余情况用文件夹选择器就够了。

</details>

## 内里

Kotlin、Compose 和 Readium，路径上没有任何服务器——还有一本公开的账，记着测了什么、在什么上测、什么时候测。

<details>
<summary><b>它是怎么造出来的</b></summary>

Kotlin 与 Compose，面向 SDK 36（Android 16），AGP 8.11.1、Kotlin 2.1.0，EPUB 的解析与分页用 Readium Kotlin
Toolkit 3.0.0——没有专有依赖，没有 Play Services。书放在读者选的文件夹里；Kairn 关于它们知道的一切都是放在
旁边的纯 JSON，写在一个串行化的 IO 执行器上，所以一阵密集的编辑不会互相穿插。位置、缩略图和搜索索引都是缓存：
每一个都能从书本身重建，所以坏掉的那个只是慢，不是灾难。

`tools/` 里放着那些检查：`gate.sh` 跑测试、lint 和截图（`JAVA_HOME` 指向 wrapper 接受的 JDK，免得谁都得猜），
`check_translations.py` 强制键的一致性、格式参数和复数类别，`round.sh` 与 `maestro.sh` 在设备上驱动应用。

**今天的测试：** 49 个类、443 项测试、0 失败——其中 384 项默认运行，59 个截图场景除非 `KAIRN_SHOTS=1` 否则跳过。
那次运行是 `tools/gate.sh full`，2026-12-19，跑在发布了 1.3.1 的那棵树上。

    python3 tools/gate.sh quick     # JVM 测试套件（443 项）
    python3 tools/gate.sh device    # 仪器化套件，在手机或模拟器上
    python3 tools/gate.sh full      # 测试 + lint + 打包
    python3 tools/gate.sh fast      # 只编译，只想知道能不能构建的时候用

</details>

<details>
<summary><b>接下来</b></summary>

**翻译。** 五份都写好了，每一份都对着英文逐行读过。它们还缺的是一个在这种语言里长大的人把应用读一遍——有一位
越南语的母语读者会很有价值。每一个面向用户的字符串都是资源，每一个计数都是复数形式，所以下一种语言离一个
`values-xx/strings.xml` 的距离。

**F-Droid**，等这个项目的提交历史达到审核者要求之后。

</details>

## 现状

年轻，一个人的活，做到够用就发布：1.3.1 是当前版本，到目前为止每个版本都是真的——签了名，装在上一个版本之上，
更新说明里写清了改了什么。它不是商店里的应用，还没进 F-Droid，翻译还在等母语读者。这些就是诚实的边界。

## 致谢

[Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit)（BSD-3-Clause）做了 EPUB 的活，AndroidX
（Apache-2.0）做了周围的一切。Literata 和 Manrope 是 Kairn 自己界面所用字体的内嵌副本，两者都在 SIL Open Font
License 之下。Libron 是 © Nico Verbruggen，基于 Readerly 与 Newsreader 构建，同样是 OFL；它的许可与版权声明
随 APK 一起放在 `assets/fonts/`。

## 许可

Apache-2.0 —— 见 [`LICENSE`](LICENSE) 和 [`NOTICE`](NOTICE)。

---

<sub>这份 README 译自英文原文；欢迎通过 issue 指正。</sub>
