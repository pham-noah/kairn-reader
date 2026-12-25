<img src="docs/readme/cover.png" alt="Kairn — trình đọc EPUB ngoại tuyến cho Android. Một màn hình là giá sách đầy bìa, màn hình kia là trang đọc đen trên nền đen." width="100%">

**Trình đọc EPUB ngoại tuyến cho Android.** Giá sách, ghi chú và chỗ bạn đang đọc đều ở lại trên điện thoại.

<p align="center">
<a href="README.md">English</a> · <a href="README.es.md">Español</a> · <a href="README.fi.md">Suomi</a> · <a href="README.ja.md">日本語</a> · <b>Tiếng Việt</b> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p>
<a href="https://github.com/pham-noah/kairn-reader/releases/latest"><img alt="Bản phát hành mới nhất" src="docs/readme/badge-release.svg"></a>
<img alt="Android 8.0 trở lên" src="docs/readme/badge-android.svg">
<img alt="443 bài kiểm thử, 0 lỗi" src="docs/readme/badge-tests.svg">
<img alt="Apache-2.0" src="docs/readme/badge-licence.svg">
<img alt="Không telemetry, không tài khoản, không Play Services" src="docs/readme/badge-telemetry.svg">
<a href="https://discord.gg/tz42eZyNtD"><img alt="Discord" src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&labelColor=555&logo=discord&logoColor=white"></a>
</p>

<p><a href="https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk"><img alt="Tải Kairn 1.3.3 — APK đã ký, 6,3 MB" src="docs/readme/button-download.svg"></a></p>

Kairn đọc những cuốn sách bạn đã có. Không tài khoản, không đăng ký, không có gì phải nhập vào: chỉ nó vào một thư mục,
hoặc để nó tự tìm những file EPUB đã có trên máy. Android 8.0 trở lên.

| **Sách vẫn là của bạn** | **Đọc thành tiếng, đàng hoàng** | **Làm ra để kiểm chứng được** |
| --- | --- | --- |
| Sách được nhận diện bằng nội dung, nên đổi tên hay di chuyển file vẫn giữ nguyên từng chỗ đánh dấu và chỗ bạn đang đọc. Vị trí, ghi chú và cài đặt là file văn bản thuần trong thư mục của ứng dụng, mỗi sách một file — không có gì phải xuất ra, vì không có gì bị giấu. | Giọng đọc sẵn có của điện thoại đọc từ chỗ bạn đang ở đến hết chương sau, cho mỗi tên nhân vật trong chương một giọng riêng, đánh dấu câu đang đọc và đọc tiếp khi màn hình đã tắt. Từ 0,6× đến 2,0×, theo từng sách. | 443 bài kiểm thử chạy ở mỗi thay đổi, bộ kiểm thử instrumented chạy trên máy thật, và [SPEC_STATUS.md](SPEC_STATUS.md) ghi lại cái gì được đo, đo trên cái gì, khi nào — kể cả những con số đi sai hướng. |

<p align="center">
<img src="docs/readme/library.png" width="29%" alt="Giá sách ở giao diện tối: tiêu đề Library, các chip lọc All, Want, Reading và Finished, một kệ Continue reading hiện Pride and Prejudice ở 6%, và lưới bìa ba cột với thanh số sách và sắp xếp bên dưới.">
<img src="docs/readme/reader.png" width="29%" alt="Trình đọc hiện Pride and Prejudice bằng chữ đen trên nền đen tuyệt đối: nội dung chương phủ kín trang, và thanh dưới cùng có tên sách, còn 8 giờ 32 phút, thanh trượt tiến độ cùng hai nút More và Read aloud.">
<img src="docs/readme/library-ja.png" width="29%" alt="Cũng kệ sách đó với ứng dụng đặt sang tiếng Nhật: tiêu đề ライブラリ, các chip 読みたい 0, 読書中 1 và 読了 1, tiêu đề kệ 最近読んだ順, mỗi bìa ghi tiến độ dưới dạng 10%読了 và 42%読了; tên sách vẫn giữ nguyên ngôn ngữ gốc.">
</p>

<p align="center"><sub><b>Trái:</b> giá sách, giao diện tối. <b>Giữa:</b> đọc trên nền đen tuyệt đối — thanh dưới cùng cho biết thời gian
còn lại theo tốc độ đọc của chính bạn, không phải số trang. <b>Phải:</b> cũng kệ sách đó với ứng dụng bằng tiếng Nhật, một trong
sáu ngôn ngữ ứng dụng có: English, Español, Suomi, 日本語, Tiếng Việt, 简体中文. Cả ba đều là ảnh chụp ứng dụng, vẽ trên máy ảo
mà bộ kiểm thử chạy trên đó.</sub></p>

## Nó làm được gì

- **Đọc EPUB, không có server ở giữa.** Chỉ nó vào một thư mục hoặc để nó quét các file EPUB trên máy; nó mở bằng
  [Readium](https://github.com/readium/kotlin-toolkit), ngay trên điện thoại, ngoại tuyến.
- **Đọc thành tiếng.** Giọng đọc của hệ thống, giọng riêng cho từng nhân vật, đánh dấu câu đang đọc để theo dõi,
  phát tiếp khi tắt màn hình, và hẹn giờ ngủ dừng ở độ dài bạn chọn hoặc ở cuối chương.
- **Giữ chỗ đang đọc và ghi chú.** Đánh dấu, ghi chú, bookmark, vị trí đọc và thống kê — tất cả là file, nằm cạnh
  sách, trong một thư mục mà trình quản lý file nào cũng mở được.
- **Tìm được mọi thứ.** Tìm theo tên sách và tìm bên trong từng cuốn, có cache sau lượt đầu; mục lục, chú thích
  cuối trang kèm nút "quay lại chỗ cũ", thanh trượt tiến độ cho cả cuốn sách.
- **Đưa sách vào từ bất cứ đâu.** Kéo file EPUB vào trang mở trong trình duyệt trên máy tính qua Wi-Fi, hoặc duyệt
  máy chủ nội dung Calibre hay bất kỳ catalog OPDS nào rồi tải sách về khi bạn muốn.
- **Trông đúng như cách bạn đọc.** Năm tông trang cho đến đen tuyệt đối, ba bộ font đi kèm, cặp màu trang và màu chữ
  của riêng bạn, tự động cuộn, hai cột trên máy tính bảng, và một lịch ban đêm quyết định giao diện theo đồng hồ thay
  vì theo phỏng đoán của điện thoại.

<details>
<summary><b>Tất cả những thứ còn lại</b></summary>

**Đọc.** Lật trang hoặc cuộn, tự động cuộn với tốc độ bạn đặt cho từng sách; nó đứng yên khi ngón tay còn trên trang và
chạy tiếp khi bạn nhấc lên. Cỡ chữ, giãn dòng và giãn đoạn, lề, căn đều hai bên, ngắt từ và chữ dọc — theo từng sách, với
một thao tác đưa cuốn sách về mặc định của bạn và một màn hình mặc định đọc quyết định cuốn sách chưa chỉnh sẽ mở bằng gì.
Ánh sáng ấm; độ sáng chỉ cho ứng dụng này hoặc theo hệ thống; toàn màn hình. Thời gian còn lại tính từ số từ thật của
sách và tốc độ đọc của bạn. Chọn một đoạn để sao chép, đánh dấu, ghi chú, chia sẻ dạng văn bản thuần, hoặc tra một từ
trong ứng dụng từ điển bạn đã có — Chia sẻ và Tra cứu nằm trong thanh công cụ chọn đoạn và cái nào cũng tắt được.

**Giá sách.** Lưới hoặc danh sách; cuốn sách thuộc một bộ sẽ cho biết nó là tập mấy, và Bộ là kiểu sắp xếp giữ các tập
đúng thứ tự của bộ; một kệ "Continue reading" với tiến độ từng cuốn và lần cuối bạn đọc nó; sắp xếp, trạng thái đọc,
bộ sưu tập và thẻ có thể đổi tên hoặc xoá; đưa nhiều sách vào một bộ sưu tập hay một thẻ cùng lúc; thư mục theo dõi;
bìa được tạo cho sách không có bìa; "Mở bằng" từ bất kỳ trình quản lý file nào. Nhấn giữ một cuốn để xem **Về cuốn sách
này**: bộ, mô tả, nhà xuất bản, ngày, ngôn ngữ và dung lượng file, bên cạnh những thao tác của riêng nó.

**Ghi chú và sao lưu.** Sáu màu đánh dấu, ghi chú viết ngay trên đoạn chọn và sửa lại sau, một bookmark cho mỗi chương,
một danh sách theo từng sách để nhảy tới, hoàn tác khi xoá đánh dấu, ghi chú hay bookmark, xuất Markdown. Đánh dấu từ
Kindle vào được từ chính file `My Clippings.txt` của Kindle, đặt chỗ bằng cách tìm từng câu trích trong sách. Sổ đọc giữ
số phút mỗi ngày, chuỗi ngày liên tiếp và số sách đã đọc xong. Sao lưu là một file zip, tuỳ chọn kèm cả file sách; phục
hồi thì gộp hoặc thay thế. Chỉ thư mục trong Cài đặt một lần, vài ngày một lần bản sao lưu tự đến đó, giữ lại vài bản mới
nhất.

**Đưa sách vào.** Để thêm sách từ máy tính chung Wi-Fi, mở trang chuyển file rồi kéo EPUB vào từ trình duyệt; địa chỉ mang
theo một mã bốn chữ số và không thứ gì khác trên mạng chạm tới được. **Catalog** thì ngược lại: thêm địa chỉ máy chủ nội
dung Calibre (hoặc bất kỳ catalog OPDS nào) và duyệt các kệ của nó từ điện thoại, chỉ tải sách về khi bạn chạm vào. Tên
đăng nhập và mật khẩu ở lại trên chiếc điện thoại này và không vào bất kỳ bản sao lưu nào.

**Ngôn ngữ.** English, Español, Suomi, 日本語, Tiếng Việt và 简体中文, đổi ngay trong Cài đặt mà không phải rời ứng dụng,
với "Hệ thống" trả quyền chọn lại cho điện thoại. Lựa chọn vẫn còn sau khi khởi động lại.

</details>

## Mở một cuốn sách nhanh đến đâu

Phần chậm khi mở EPUB là xác định các trang bắt đầu từ đâu. Kairn đo điều đó một lần, ở lần mở đầu tiên, ghi kết quả
cạnh cuốn sách, và mọi lần mở sau đều bỏ qua bước quét đó.

| Cái gì | Đo được |
| --- | --- |
| Mở *Frankenstein* (78.201 từ) lần đầu | 3.359 ms, một lần — 212 vị trí vào một file 2,7 KB |
| Mở lại cùng cuốn đó | **1.001 ms**, so với 1.440 ms trước khi có cache |
| Kéo thanh trượt tới khoảng 65% trên sách mở lại | dừng ở vị trí 133 trong 212 — file đã lưu dẫn đường, đó không phải số trang |
| Một file cache hỏng | đo lại cuốn sách và ghi lại: chậm, nhưng không bao giờ vỡ |

Một cuốn sách thiếu file cache, hỏng hoặc cũ tốn đúng một lượt quét. Xoá `PositionsCache` thì những danh sách đã lưu tự
rút lui.

<details>
<summary><b>Đo thế nào, và cách tự kiểm trên điện thoại của bạn</b></summary>

Mỗi con số ở trên là một dòng `KairnPerf` từ log của chính ứng dụng, được ghi vào [SPEC_STATUS.md](SPEC_STATUS.md) —
không phải bấm đồng hồ trên một video quay màn hình. Sách là *Frankenstein* của Project Gutenberg, 78.201 từ; thiết bị là
máy ảo cỡ Pixel nơi bộ kiểm thử instrumented chạy, nên hãy xem những con số này là hình dạng của chi phí, không phải lời
hứa về chiếc điện thoại của bạn.

    adb logcat -s KairnPerf      # positions n=… cached, openBook …ms, per book

Giọng đọc được đo theo cùng cách: lúc gắn engine (2.855 ms trên máy ảo đó) chạy ngoài luồng chính, nên trình đọc vẫn dùng
được trong lúc đó, và âm thanh đầu tiên của một chương đến sau khi chương được chia 233 ms.

</details>

## Cài đặt

**[Tải APK đã ký](https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk)** —
6,3 MB, phiên bản 1.3.1, Android 8.0 trở lên.

Ba lần chạm: mở liên kết trên điện thoại, cho phép cài từ trình duyệt một lần, cài đặt. Mọi bản phát hành đều được ký
bằng cùng một khoá riêng, nên nó cài đè lên bản trước và giá sách, chỗ đang đọc cùng cài đặt của bạn vẫn còn.

Cài xong, Kairn tự cập nhật: Cài đặt › Giới thiệu › **Kiểm tra cập nhật** (bật mặc định, mỗi ngày một lần) đưa ra APK mới,
tải về, đối chiếu với dung lượng mà bản phát hành công bố, rồi chuyển cho trình cài đặt của Android.

<details>
<summary><b>F-Droid, và tự biên dịch</b></summary>

**F-Droid:** chưa có trong kho chính — nó sẽ lên khi dự án có lịch sử mà người duyệt yêu cầu.

Khoá phát hành không nằm trong repo và không được để mất: chỉ nó mới cài đè được lên một bản đã cài. Việc đóng gói bản
phát hành lấy `storeFile`, `storePassword`, `keyAlias` và `keyPassword` từ một `keystore.properties` nằm ngoài repo này,
trỏ tới bằng `KAIRN_KEYSTORE_PROPS`; không có nó thì hỏng, trừ khi truyền `-PallowUnsigned`, và đó là cách CI cùng F-Droid
biên dịch.

</details>

## Riêng tư

Kairn không gửi yêu cầu nào ra ngoài trừ khi bạn bật chuyển file qua Wi-Fi, tải từ một catalog bạn đã thêm, hoặc để bật
kiểm tra cập nhật. Phân tích: không. Báo lỗi: không. Tài khoản: không.

Máy chủ chuyển file chỉ lắng nghe — máy tính là bên gửi yêu cầu, máy chủ chỉ sống trong lúc màn hình đó mở, và nó không
trả lời nếu thiếu mã hiện trên màn hình. Đoán sai thì bị chờ, và thời gian chờ là dùng chung, nên mười sáu socket song song
cũng không dò hết một mã bốn chữ số trong một phút.

<details>
<summary><b>Chính xác cái gì rời khỏi điện thoại, và các quyền để làm gì</b></summary>

Kiểm tra cập nhật là nhiều nhất một yêu cầu mỗi ngày, gửi tới `api.github.com`, hỏi
[github.com/pham-noah/kairn-reader](https://github.com/pham-noah/kairn-reader) về bản phát hành mới nhất. Nó gửi tên ứng
dụng và phiên bản làm user agent, không gửi gì khác — không ID cài đặt, không ID thiết bị, không dữ liệu sử dụng. Nó có
công tắc riêng trong Cài đặt; tắt đi thì ứng dụng không mở kết nối ra ngoài nào cả.

`INTERNET` được yêu cầu vì socket cần nó ngay cả để lắng nghe. `MANAGE_EXTERNAL_STORAGE` là tuỳ chọn: nó cho bước quét thấy
những EPUB đã có trên máy, còn lại thì trình chọn thư mục là đủ.

</details>

## Bên trong

Kotlin, Compose và Readium, không có server ở đâu trên đường đi — và một cuốn sổ công khai về cái gì đã được đo, trên cái gì,
khi nào.

<details>
<summary><b>Nó được làm ra thế nào</b></summary>

Kotlin và Compose trên SDK 36 (Android 16) với AGP 8.11.1 và Kotlin 2.1.0, và Readium Kotlin Toolkit 3.0.0 cho việc phân
tích và phân trang EPUB — không phụ thuộc độc quyền, không Play Services. Sách nằm trong thư mục người đọc chọn; mọi thứ
Kairn biết về chúng là JSON thuần bên cạnh, ghi trên một executor IO được tuần tự hoá để một loạt chỉnh sửa không chen vào
nhau. Vị trí, ảnh thu nhỏ và chỉ mục tìm kiếm đều là cache: cái nào cũng dựng lại được từ chính cuốn sách, nên một cache
hỏng thì chậm chứ không chết.

`tools/` giữ các bước kiểm: `gate.sh` chạy bộ kiểm thử, lint và ảnh chụp màn hình (với `JAVA_HOME` trỏ tới một JDK mà
wrapper chấp nhận, để không ai phải đoán), `check_translations.py` bắt buộc khớp khoá, khớp tham số định dạng và đúng
phạm trù số nhiều, `round.sh` và `maestro.sh` điều khiển ứng dụng trên thiết bị.

**Bộ kiểm thử, hôm nay:** 443 bài trong 49 lớp, 0 lỗi — 384 bài chạy mặc định và 59 cảnh chụp màn hình vẫn bị bỏ qua trừ
khi `KAIRN_SHOTS=1` yêu cầu. Lần chạy đó là `tools/gate.sh full`, 2026-12-19, trên cây mã đã phát hành 1.3.1.

    python3 tools/gate.sh quick     # bộ kiểm thử JVM (443 bài)
    python3 tools/gate.sh device    # bộ instrumented, trên điện thoại hoặc máy ảo
    python3 tools/gate.sh full      # kiểm thử + lint + đóng gói
    python3 tools/gate.sh fast      # chỉ biên dịch, khi bạn chỉ muốn biết nó có build được

</details>

<details>
<summary><b>Tiếp theo</b></summary>

**Bản dịch.** Cả năm đều đã viết xong, và từng file được đọc đối chiếu với bản tiếng Anh từng dòng. Còn thiếu là một người
lớn lên cùng ngôn ngữ đó đọc ứng dụng một lần — một người đọc bản ngữ tiếng Việt sẽ rất đáng giá. Mọi chuỗi hiển thị đều
là resource và mọi con số đều là dạng số nhiều, nên ngôn ngữ tiếp theo chỉ cách một `values-xx/strings.xml`.

**F-Droid**, khi dự án có lịch sử mà người duyệt yêu cầu.

</details>

## Tình trạng

Còn trẻ và là việc của một người, phát hành dần khi đã đủ tốt để dùng: 1.3.1 là bản hiện tại, và mọi bản phát hành đến nay
đều là bản thật — đã ký, cài đè lên bản trước, với ghi chú nói rõ đã đổi gì. Đây không phải ứng dụng trên store, chưa có
trên F-Droid, và các bản dịch vẫn cần người đọc bản ngữ. Đó là những giới hạn thành thật.

## Cảm ơn

[Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) (BSD-3-Clause) làm phần EPUB, và AndroidX
(Apache-2.0) làm mọi thứ quanh nó. Literata và Manrope là bản nhúng của những bộ chữ mà chính giao diện Kairn dùng, cả hai
theo SIL Open Font License. Libron là © Nico Verbruggen, dựng trên Readerly và Newsreader, cũng theo OFL; giấy phép và
thông báo bản quyền của nó đi kèm trong APK tại `assets/fonts/`.

## Giấy phép

Apache-2.0 — xem [`LICENSE`](LICENSE) và [`NOTICE`](NOTICE).

---

<sub>README này dịch từ bản tiếng Anh; mọi chỉnh sửa xin gửi qua issue.</sub>
