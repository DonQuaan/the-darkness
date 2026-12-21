# Ghi công và phần của người khác

Required Notice: Copyright (c) 2026 Nguyễn Vũ Đông Quân (https://github.com/DonQuaan)

## Mod, gói hình, shader trong gói

Kho này **không chứa** tệp jar, gói hình hay shader của ai khác, cũng không chứa bản sửa từ tệp dữ liệu của các mod (xem mục "Phần KHÔNG có trong kho"). Ngoại lệ duy nhất là tệp cấu hình do mod tự sinh, nêu ở mục dưới. `mods.lock.json` chỉ ghi đường dẫn tải chính thức trên Modrinth và mã băm sha512; công cụ `tools/mods.py` và bộ cài tải thẳng từ Modrinth về máy người dùng. Mỗi món giữ nguyên giấy phép của tác giả; tên từng món nằm trong `tools/mods.py` (trường `slug` là địa chỉ `https://modrinth.com/mod/<slug>`).

Giấy phép PolyForm Noncommercial của kho này chỉ áp cho phần tự viết, không áp cho các món đó.

## Phần có gốc từ tác phẩm khác

Những phần sau còn trong kho và có gốc từ tác phẩm của người khác. Giấy phép PolyForm Noncommercial của kho này không áp cho phần chữ, tên và cấu trúc thuộc về tác giả gốc.

- `datapacks/canbang/data/minecraft`, `datapacks/chinhmod/data/minecraft/tags`, `datapacks/phuphep/data/minecraft`, `mod/res/data/minecraft`, `mod/res/data/c`: tệp JSON ghi đè giao dịch dân làng, thẻ và phép của Minecraft, cùng thẻ quy ước chung của Fabric. Tên và cấu trúc gốc thuộc Mojang và dự án Fabric. `them-client/assets/minecraft/sounds.json` ghi đè một mục âm thanh của Minecraft.
- `cauhinh/`, `them-client/config/`: tệp cấu hình do các mod tự sinh, đã chỉnh giá trị. Tên khoá và lời chú thích trong tệp là của tác giả từng mod (tên mod là tên tệp), giữ nguyên giấy phép của họ.
- `them-client/lang-mod/`: chữ tiếng Việt tự dịch, đè lên chữ của mod Hardcore Revival; tên khoá thuộc tác giả mod đó.
- `tools/litematic/khoi.txt.gz`, `tools/dulieu/`, `src/congtrinh.json`, `mod/res/assets/duongham/cachlam.json`: danh sách tên khối, vật phẩm, công trình và công thức bàn rèn đọc từ Minecraft và các mod trong gói (chỉ là dữ kiện "món gì cần gì"), kèm tên tiếng Việt tự đặt.

Ở các bản trước v1.4.0 (xem lịch sử các thẻ), cùng những tệp này nằm ở đường dẫn cũ: `mod/ruong/res/data/minecraft`, `mod/ruong/res/data/c`, `mod/may/res/data/dqmay/`, `mod/<tên phần>/res/`.

## Phần KHÔNG có trong kho

Các tệp sau được dùng trên server nhưng là bản sửa từ tệp của mod hay gói khác, nên không đưa vào kho này:

- Các tệp ghi đè công thức, hàm, công trình của từng mod trong `datapacks/chinhmod` (mỗi mod một thư mục tên riêng) và giao dịch của Weapons Expanded trong `datapacks/canbang`. Thiếu chúng thì mod dùng bản gốc của nó; trong `datapacks/chinhmod` chỉ còn phần tự viết.
- `datapacks/phaohoa`: dựa trên *NYE 2027 Fireworks* (Modrinth `nye2027-fireworks`, giấy phép MIT). Tải gói gốc ở trang của tác giả; thiếu nó thì đêm giao thừa trong game chỉ có lời báo, không có pháo.
- Bộ công thức đã chỉnh của Arcana Novum (`cauhinh/arcananovum/recipes`); cấu hình trong kho trỏ về bộ mặc định của mod.
- `datapacks/sualoot`, `datapacks/bonusloot`, `datapacks/congtrinh`: sinh ra từ dữ liệu của mod khác; công cụ sinh lại nằm trong `tools/`.

## Máy farm

Hình khối các máy farm (`tools/litematic/may_*.py`, `mod/res/data/dqmay/`, `them-client/schematics/`) do dự án tự dựng và tự đo, nhưng cơ chế học từ cộng đồng Minecraft kỹ thuật. Xin cảm ơn:

- Máy đá cuội: lõi nhân TNT bằng mắt quan sát và ô sinh đá lấy ý từ "Cobblestone farm" của herb_mc và "9b-day CobbleFactory" của MatiMan1.
- Máy bột xương (rêu): ilmango, @disharmonica_ ("Chromoss").
- Máy quỷ lửa: gnembon, Cheesedud6, EthosLab.
- Máy slime: ilmango và bài Tutorial:Slime farming trên minecraft.wiki.
- Máy gỗ và tre: ilmango, ianxofour, ncolyer.
- Máy bí và dưa: bài Tutorial:Pumpkin and melon farming trên minecraft.wiki, video của JC Playz.
- Máy quái: bài Tutorial:Mob farm trên minecraft.wiki.

## Thương hiệu

Minecraft là thương hiệu của Mojang Studios. Dự án này không do Mojang hay Microsoft làm ra hay bảo trợ.
