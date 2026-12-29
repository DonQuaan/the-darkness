# The Darkness

<p align="center"><img src="thuong-hieu/banner.png" alt="The Darkness Modpack" width="760"></p>

<p align="center"><img src="thuong-hieu/logo-512.png" alt="Logo The Darkness: lâu đài gothic trước vầng trăng lớn" width="200"></p>

[English](README.md) | **Tiếng Việt**

Gói mod Minecraft **Fabric 26.4.1** dựng quanh một mod tự viết, *The Darkness*, cùng khoảng 220 mod của các tác giả khác. Gói thêm boss có cơ chế riêng, raid theo chuông ở căn cứ, bảng dự án chung, máy farm dựng sẵn và rương từ sắt tới netherite. Kho này có đủ mọi thứ để tự chạy gói trên server riêng, kể cả cách đặt server trên Cloudflare Workers + Containers: không thuê VPS, không mở cổng ở nhà.

| | |
|---|---|
| Bản mới nhất | **v1.6.0** (gói, mod tự viết và mã nguồn). Xem [Releases](../../releases) |
| Minecraft · Loader | 26.4.1 · Fabric |
| Mod của người khác | 218 ở máy người chơi, 172 ở server (tải từ Modrinth lúc cài) |
| Mod tự viết | `the-darkness`, một jar cho cả hai phía, khoảng 520 tệp Java |
| Ngôn ngữ trong game | Tiếng Việt (sách hướng dẫn, mẹo trên vật phẩm, lời báo) |
| Giấy phép | [PolyForm Noncommercial 1.0.0](LICENSE.md); dùng để kiếm tiền phải mua giấy phép, xem [COMMERCIAL.md](COMMERCIAL.md) |
| Thay đổi từng bản | [CHANGELOG.md](CHANGELOG.md) |

## Có gì trong gói

| Phần | Làm gì |
|---|---|
| Boss (`dqboss`) | 12 boss, mỗi con có giai đoạn, đòn báo trước và luật sân riêng; chết nhiều lần thì boss dễ dần |
| Raid (`dqraid`) | Rung chuông ở căn cứ để mở raid; các đợt mạnh theo số người và số raid đã qua |
| Bảng dự án (`dqduan`) | Danh sách mục tiêu chung của cả nhóm, và màn hình phím **G** "Giờ làm gì?" |
| Máy farm (`dqmay`) | Chín thiết kế máy farm đã thử, dán được ngay trong game; cùng thiết kế đó có sẵn dạng `.litematic` |
| Màn Đêm (`dqkhu`) | 24 ô đất chìm trong bóng tối quanh điểm sinh; dọn rễ, hạ thủ khu, dựng hải đăng để thắp sáng từng ô. Tắt sẵn |
| Khí Linh (`dqlinh`) | Món dùng lâu thì có hồn và lên cấp theo người chơi; 12 món huyền thoại thức tỉnh được, mỗi món một chiêu. Tắt sẵn |
| Mái Ấm (`dqmaiam`) | Nhận một bếp lửa trại làm lò của nhà, sắm nội thất, nâng lò 10 bậc, nghỉ quanh lò để lấy Hơi Ấm. Tắt sẵn |
| Cổ Sử (`dqcosu`) | 12 vụ án viết lên các di tích có thật trong thế giới của bạn: quét chứng cứ, nộp lời luận, tìm hòm chôn. Tắt sẵn |
| Rương (`dqruong`) | Rương sắt, vàng, kim cương, netherite |
| Cân bằng (`dqcanbang`, `dqquai`) | Chỉnh đồ giữa các mod, quái mạnh dần theo số ngày trong game |
| Giảm tải (`dqtoiuu`) | Chỉ mục chọn thực thể, gộp đồ rơi, và phần giữ server sống khi mod khác ném lỗi |
| Quản trị và bản đồ (`quantri`, `src/`) | Trang quản trị, bản đồ web công khai, sao lưu thế giới tăng dần |
| Phía người chơi (`duongham`) | Mẹo công thức trên vật phẩm, các màn hình phím **G**. Từ v1.4.3, mod dựng từ kho này không mở kết nối nào ra ngoài từ máy người chơi |

### The Darkness Nightfall Lib

`mod-lib/` là một mod thứ hai, nhỏ (mod id `the-darkness-lib`), có số bản riêng và thẻ riêng dạng `lib-v*`. Mod mang dữ liệu tự viết của gói (30 phù phép, cân bằng giao dịch dân làng, đồ rơi máy farm) như dữ liệu mod thường, và sửa bảng rơi đồ kiểu cũ của mod khác ngay trong bộ nhớ; bảng đã sửa mà bị game từ chối thì dùng lại bảng gốc. Thư viện không cần mod tự viết ở trên, và mod tự viết cũng không cần thư viện. Dựng bằng `bash mod-lib/build.sh`: cần những thứ như `mod/build.sh`, thêm `client-mods/fabric-api-*.jar` và các jar của gói trong `server-mods/`. Thay đổi của thư viện nằm ở cuối [CHANGELOG.md](CHANGELOG.md).

## Chơi

1. Tải tệp `.mrpack` của bản **v1.6.0** ở [Releases](../../releases).
2. Nhập vào launcher đọc được gói Modrinth, như Modrinth App hoặc Prism Launcher. Launcher tự tải từng mod từ Modrinth.
3. Cấp cho gói nhiều RAM hơn mức mặc định của launcher: gói nạp khoảng 220 mod.

Các bản v1.4.1 tới v1.5.0 là mốc mã nguồn của mod tự viết; v1.4.3 tới v1.4.7 và v1.5.0 chỉ kèm tệp jar của mod, v1.4.8 không có jar. Chúng có làm đổi server đang chạy: v1.4.1 đổi cân bằng và phần thưởng ngay (Cường Hoá tới +10, dòng của đá rune có tác dụng trở lại, quà boss và raid, raid thưa dần), v1.4.3 đổi lời của 12 boss. Chỉ các hệ của dòng 1.5, thêm từ v1.4.3 trở đi, mới nằm sau công tắc tắt sẵn. Đọc [CHANGELOG.md](CHANGELOG.md) trước khi thay jar. v1.5.1 mở sẵn mọi công thức khi vào server, đặt trần lệnh xây cho người có op và đổi cách raid chọn trùm, chủ đề, đều có hiệu lực ngay khi thay jar. v1.6.0 đổi ngay nhịp tự lưu, cách gỡ kết nối bị kẹt và chuyện ném đồ; các hệ mới của nó tắt sẵn cho tới khi bạn bật. Trần xây cao hơn là một datapack riêng, bạn tự bật. Vài phần chưa thử với người chơi thật, CHANGELOG có ghi rõ.

Chạy được gì ở đâu:

- **Trên server riêng chạy gói này**: đủ mọi thứ.
- **Chơi đơn**: các mod của người khác, rương và phần cân bằng. Boss, raid, máy farm, bảng dự án và quái mạnh theo ngày hiện chỉ chạy trên server riêng. Các hệ ghi "Tắt sẵn" ở bảng trên cũng nạp khi chơi đơn, bật bằng `/congtac` (thế giới phải cho dùng lệnh); việc này chưa thử trên máy người chơi thật.

Gói không chứa và không trỏ tới server công cộng nào. Mọi địa chỉ server trong kho này là địa chỉ mẫu (`example.com`).

## Tự chạy server

Kho có đủ phần máy chủ: `Dockerfile` và `entry.sh` (server Fabric trong container), Worker Cloudflare ở `src/` (bật khi có người vào, sao lưu lên R2, trang quản trị, bản đồ web, trang tải) và bộ cài một lần bấm cho Windows ở `cai-dat/`.

Từ v1.4.3, mã phía người chơi của đường hầm WebSocket và phần kiểm bản gói mod (cách chạy trên Cloudflare ở `src/` dựa vào hai phần này) không còn nằm trong kho (thẻ `v1.4.0` vẫn còn): chạy sau Worker thì phải tự viết phần nối đường hầm ở máy người chơi, còn server thường có mở cổng thì không cần gì thêm.

Đây là mã nguồn để đọc, sửa và dựng lại, chưa phải sản phẩm bấm một lần là chạy. Cần JDK 25, Python 3.12 trở lên, Node 22; Docker và một tài khoản Cloudflare có Workers Paid chỉ cần khi chạy trên Cloudflare.

```bash
python -X utf8 tools/mods.py          # tải mod theo mods.lock.json (lần đầu dừng ở bước đóng gói vì chưa có jar của mod tự viết)
bash mod/build.sh                     # ra mod/dist/the-darkness-<bản>.jar
python -X utf8 tools/sua_loot.py      # sinh lại datapack bảng rơi đồ (không nằm trong kho vì lấy từ mod khác)
python -X utf8 tools/mods.py          # chạy lại để đóng gói .zip và .mrpack
python -X utf8 tools/goi_cai.py       # dựng thư mục tai/ cho trang tải
npx wrangler deploy                   # Worker game; wrangler.tai.jsonc là Worker trang tải
```

Những thứ phải tự chuẩn bị vì không phát lại được ở đây:

- `mod/lib`, `mod/clib`: các jar của Minecraft 26.4.1 (thuộc Mojang, lấy từ launcher chính thức), Fabric Loader và sponge-mixin (lấy từ trang của từng dự án).
- Gói hình của Arcana Novum (`polymer-pack.zip`, mod tự sinh khi server chạy lần đầu): chép thành `them-client/resourcepacks/dq-hinh-arcana-polymer.zip` trước khi đóng gói.
- Thư mục `seed/`: thế giới khởi đầu mà `Dockerfile` chép vào image.
- Không bắt buộc, `khuon/khuon.zip`: khuôn công trình đã nâng cấp sẵn, để lần đầu gặp công trình cũ server không đứng. Thiếu thì image vẫn dựng được và game tự nâng cấp lúc chạy. Cách làm ở `khuon/HUONG-DAN.txt`.
- Thư mục `tai-lieu/`: nơi `tools/phat_hanh.sh` ghi mốc lùi.

Mọi tên miền đã thay bằng `example.com`, tên Worker và bucket bằng `your-*`, mã tài khoản bằng `YOUR_CLOUDFLARE_ACCOUNT_ID`; khoá đọc từ thư mục `.secrets/` do bạn tự tạo (đã nằm trong `.gitignore`). Toạ độ trong cấu hình và trong các bài tự kiểm là toạ độ mẫu quanh gốc (0, 0): đổi `cauhinh/quantri-vungbaove.json` và hằng `SPAWN`, `HOME` trong `mod/src/quantri/DonTheGioi.java` theo thế giới của bạn.

Server mẫu chạy không xác thực tài khoản (`ONLINE_MODE=false`) và không có danh sách cho phép: ai có địa chỉ là vào được. Hãy bật whitelist hoặc xác thực trước khi công bố địa chỉ server của bạn.

Vài phần không có trong kho vì sinh ra hoặc sửa từ tệp của mod khác: `datapacks/sualoot`, `datapacks/bonusloot`, `datapacks/congtrinh` (công cụ sinh chúng nằm trong `tools/`), các tệp ghi đè từng mod trong `datapacks/chinhmod`, gói pháo hoa và bộ công thức Arcana Novum đã chỉnh. Danh sách đầy đủ ở [NOTICE.md](NOTICE.md). Thiếu chúng thì các mod dùng số liệu gốc của mình, và đêm giao thừa trong game không có pháo hoa.

## Bố cục kho

| Thư mục | Nội dung |
|---|---|
| `mod/` | Mod tự viết: mỗi gói Java là một phần (`dqboss`, `dqraid`, `dqduan`, `dqmay`, `dqruong`, `dqcanbang`, `dqquai`, `dqtoiuu`, `quantri`, `duongham`, `dqkhu`, `dqlinh`, `dqmaiam`, `dqcosu`, `dqchung` phần dùng chung) |
| `mod-lib/` | Mod thư viện The Darkness Nightfall Lib: kịch bản dựng kèm các cổng soát dữ liệu, phần sửa bảng rơi đồ, các bài thử chạy ngoài game |
| `src/` | Worker Cloudflare: trang quản trị, bản đồ web (`/map`), sao lưu tăng dần lên R2, bật tắt container, trang tải |
| `cai-dat/` | Trang tải, bộ cài một lần bấm cho Windows (`.bat` + PowerShell 5.1), trang hướng dẫn và sách hướng dẫn trong game |
| `datapacks/` | Datapack tự viết: sách hướng dẫn, phù phép mới, cân bằng giao dịch, mốc tiến độ; `trancao` là gói tuỳ chọn nâng trần xây lên y 1023, đọc `README.txt` của nó trước khi bật. Dựng server bằng `Dockerfile` là bật luôn mọi thư mục ở đây: không muốn nâng trần thì xoá `datapacks/trancao` trước lần dựng đầu, vì đã nâng thì không hạ lại được |
| `cauhinh/`, `them-client/` | Cấu hình server, cấu hình mặc định phía người chơi, chữ tiếng Việt đè lên chữ của một mod, bản vẽ máy farm (`.litematic`) |
| `tools/` | Tải mod (kiểm sha512), đóng gói `.mrpack` và `.zip`, phát hành, dựng máy farm bằng Python, máy thử trên Cloudflare, các bộ kiểm |
| `mods.lock.json` | Mod của người khác: chỉ có đường dẫn Modrinth và mã băm, không có tệp jar nào trong kho này |

## Đóng góp

Dự án có một tác giả duy nhất, không nhận đóng góp mã và không nhận đồng quản trị. **Rất mong có người thử**: nếu bạn chơi gói này và gặp lỗi, hãy mở issue kèm tên launcher, bản gói và tệp `latest.log`.

## Giấy phép

- Phần tự viết: [PolyForm Noncommercial 1.0.0](LICENSE.md). Được xem, sửa, dùng và chia sẻ cho mục đích **phi thương mại**. Dùng để kiếm tiền (bán, server thu phí, gói trong sản phẩm hay dịch vụ trả tiền) thì phải mua giấy phép thương mại: xem [COMMERCIAL.md](COMMERCIAL.md).
- Mod, gói hình, shader của người khác giữ nguyên giấy phép của tác giả; kho này chỉ trỏ tới trang Modrinth của họ. Xem [NOTICE.md](NOTICE.md).
- Không liên quan tới Mojang hay Microsoft.

Required Notice: Copyright (c) 2026 Nguyễn Vũ Đông Quân (https://github.com/DonQuaan)
