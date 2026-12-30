package dq2raid;

import dq2nen.Khoi2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Sổ câu kiểm của ba bài thử raid: bài phải có những câu nào, câu nào đã chấm. Một bước quá hạn thì các bước sau của nhóm ấy bị bỏ; không có sổ
 * này thì các câu của chúng mất im lặng và tổng mỗi lượt một khác. Mỗi câu chưa chấm được in đúng một dòng "[Thu] CHUA CHAY", kèm lý do.
 * Dòng ấy không được chứa chữ DAT, HONG hay TONG viết hoa: bộ chạy máy thử đếm phép kiểm bằng ba chữ đó.
 */
final class CauThu {
	private final String bai;
	private final Map<String, List<String>> bang;
	private final Consumer<String> in;
	private final Set<String> cham = new HashSet<>(), bao = new HashSet<>();

	CauThu(String bai, Map<String, List<String>> bang) {
		this(bai, bang, x -> Khoi2.LOG.info("{}", x));
	}

	CauThu(String bai, Map<String, List<String>> bang, Consumer<String> in) {
		this.bai = bai;
		this.bang = bang;
		this.in = in;
	}

	/** Bảng viết dạng chữ: dòng "# nhóm" rồi các câu của nhóm, mỗi câu một dòng; dấu * trong câu thay cho phần đổi theo lượt chạy. */
	static Map<String, List<String>> doc(String chu) {
		Map<String, List<String>> ra = new LinkedHashMap<>();
		List<String> nhom = null;
		for (String l : chu.split("\n")) {
			if (l.isBlank()) continue;
			if (l.startsWith("# ")) nhom = ra.computeIfAbsent(l.substring(2).strip(), k -> new ArrayList<>());
			else if (nhom == null) throw new IllegalArgumentException("cau dung truoc moi nhom: " + l);
			else nhom.add(l.strip());
		}
		return ra;
	}

	static boolean khop(String mau, String cau) {
		int s = mau.indexOf('*');
		return s < 0 ? mau.equals(cau) : cau.length() >= mau.length() - 1 && cau.startsWith(mau.substring(0, s)) && cau.endsWith(mau.substring(s + 1));
	}

	/** Ghi một câu vừa chấm. Câu không có trong bảng thì bảng đã cũ: nhắc trong log để sửa, không thì lần sau câu ấy bị bỏ mà không ai biết. */
	void cham(String cau) {
		boolean co = false;
		for (List<String> ds : bang.values()) for (String m : ds) if (khop(m, cau)) {
			cham.add(m);
			co = true;
		}
		if (!co) in.accept("[Thu] GHI " + bai + ": cau nay chua co trong bang CauThu: " + cau);
	}

	/** Nhóm dừng giữa chừng: in các câu của nó chưa chấm và chưa báo. */
	void bo(String nhom, String vi) {
		for (String m : bang.getOrDefault(nhom, List.of())) if (!cham.contains(m) && bao.add(m)) in.accept("[Thu] CHUA CHAY " + bai + ": " + m + " [vi " + vi + "]");
	}

	/** Cuối bài, chạy cả khi bài bỏ dở: báo nốt câu còn sót rồi chốt số. Số câu của bảng không đổi giữa các lượt nên so được lượt này với lượt khác. */
	void ket() {
		for (String n : bang.keySet()) bo(n, "khong co buoc nao cham toi");
		int tat = bang.values().stream().mapToInt(List::size).sum();
		in.accept("[Thu] GHI " + bai + ": bang co " + tat + " cau, da cham " + cham.size() + ", chua chay " + (tat - cham.size()));
	}

	/** Bài raid-1, theo nhóm của Thu2A. */
	static final Map<String, List<String>> RAID1 = doc("""
		# 4A-8, 4A-9 muon san
		4A-1 dam_nong xong trong han 1200 tick cua raid
		4A-1 lo_nung xong trong han 1200 tick cua raid
		4A-8 muon lai dam_nong khong phai dan lai
		4A-8 muon lai lo_nung khong phai dan lai
		4A-9 chua dan xong thi so chua ghi o ay co san
		4A-9 san dan do duoc va du khoi
		# 4A-2 tran thang
		4A-2 hai nguoi dung hai be khac nhau
		4A-2 ba top quai, moi top mot cua, cach nhau 3 giay
		4A-2 trum * nga thi thang va linh tan
		4A-2 ThuRaid1A co phan trong ruong Ca doi
		4A-2 ThuRaid1B co phan trong ruong Ca doi
		4A-2 xem ket qua 15 giay
		4A-2 ca hai ve dung khoi, dung huong nhin
		4A-2 bam Mo thi ruong trong va nguyen lieu vao ho so
		4A-2 tat ruong thi trao thang du phan
		# 4A-3, 6, 7, 11, 12 tran ba dot
		4A-3 truoc khi vao, B chua thuoc tran
		4A-3 B co trong doi va dung trong san
		4A-11 trong hoc cua (+45) khong bi day
		4A-11 ra mep (+47) thi bi day vao
		4A-11 lot han ra ngoai (+55) thi ve be, khong mat mau
		4A-11 roi khoi san (y 50) thi ve be, mat 20 % mau
		4A-12 quai da bi dua ra ngoai san
		4A-12 quai lot ra (+60) ve cua trong nua giay
		4A-7 creeper 6 khoi da no
		4A-7 no trong san khong pha khoi nao
		4A-7 no trong san khong roi ra mon nao
		4A-7 khoi cua san bi quai pha thi khong roi ra mon nao
		4A-6 truoc khi tra san: quai nha mon no cam
		4A-3 nguoi vao muon co phan ruong
		4A-3 nguoi vao muon duoc dua ve cung doi
		# 4A-6 do va thu sau tran
		4A-6 ngoai san dung mot vien kim cuong, do cua quai mat
		4A-6 con dung mot con soi va o ngoai san
		# 4A-7 muon lai san da vo
		4A-7 muon lai dung san ay thi va du
		# 4A-4, 4A-10 ve cho cu
		4A-4 cho cu cua A o Nether da bi xay de
		4A-4 B dang cuoi
		4A-4 cho cu bi xay de thi dung cho trong sat do, khong ngat
		4A-4 dang cuoi thi xuong thu va ve dung cho
		4A-4 dang guc thi dung day va ve dung cho
		4A-10 D van o man hinh chet khi doi da ve
		4A-10 o san van ban khi D con o man hinh chet
		4A-10 hoi sinh sau tran thi khong dung day trong san
		4A-10 hoi sinh xong thi o san da duoc tra
		4A-4 dang o man hinh chet thi hoi sinh xong ve dung cho
		4A-4 E vao lai con dau cho cu
		4A-4 thoat giua tran, vao lai sau tran thi tu ve
		# 4A-5 tat may
		4A-5 dang danh thi so ghi tran voi du hai nguoi
		4A-5 tat em: chia phan nhu rut lui, gach so, lan mo sau khong con gi de huy
		4A-5 nguoi con dau cho cu duoc dua ve
		""");

	/** Bài raid-2, theo phần của Thu2B. */
	static final Map<String, List<String>> RAID2 = doc("""
		# chết bốn lần, Yên bình
		4A-13 chết lần 1 thì đứng dậy ở bệ, đánh tiếp
		4A-13 chết lần 2 thì đứng dậy ở bệ, đánh tiếp
		4A-13 chết lần 3 thì đứng dậy ở bệ, đánh tiếp
		4A-13 chết lần 4 thì chuyển sang xem
		4A-13 người đang xem ở lại sân, không tính là người đứng đánh
		4A-17 chuyển sang Yên bình thì trận dừng kiểu rút lui
		4A-17 Yên bình, ThuRaid2A giữ phần của đợt đã xong đúng công thức, giữ 60 %
		4A-17 Yên bình, ThuRaid2B giữ phần của đợt đã xong đúng công thức, giữ 60 %
		4A-13 trận ngã ngũ thì người đang xem được trả kiểu chơi cũ
		4A-17 đang Yên bình thì không mở được trận, có nói lý do
		# công sự và tháp nỏ
		4A-14 tầng 3 có lõi phụ và quái đứng sát thì đập lõi
		4A-16 chưa có quái thì không dựng và không mất món
		4A-16 có quái thì dựng được tháp, tốn một món
		4A-16 tháp tự bắn làm quái mất máu
		4A-16 mạng tháp hạ tính cho người dựng
		4A-16 hết đợt thì tháp biến mất, ô như cũ
		4A-14 dựng đủ sáu loại bằng /congsu, trừ đúng giá
		4A-14 quái đứng sát thì đập công sự
		4A-15 tháp nỏ sát cửa quái ra bị từ chối, không mất điểm
		4A-15 cách cửa quái ra vài bước thì dựng được
		4A-15 tháp nỏ sát bệ đứng dậy bị từ chối, không mất điểm
		4A-15 cách bệ đứng dậy vài bước thì dựng được
		4A-20 góp từ 20 % mức trung bình rồi rời trận vẫn có phần
		4A-14 hết trận thì mọi ô công sự và lõi trả về như cũ, kể cả trong nước
		4A-14 log không có lỗi trong cả trận
		# phước, bùa khi có hai người, rút lui
		4A-24 vừa vào sân, chưa chọn phước thì máu tối đa như ngoài sân
		4A-21 quái đánh gục người mang bùa, khi có hai người
		4A-21 bùa kéo dậy khi có hai người sau nửa tới một giây, ít nhất 5 tim, tốn một bùa
		4A-24 bấm Lấy thì nhận «Tim Lớn»
		4A-24 chọn «Tim Lớn» thì thêm ba tim tối đa
		4A-24 bấm Lấy thì nhận «Nanh Sắc»
		4A-24 có một «Nanh Sắc» thì vẫn được mời lần nữa
		4A-24 «Nanh Sắc» chồng hai lần là hết, không mời lần ba
		4A-18 một trong hai người bấm rút thì trận chưa dừng
		4A-18 đủ quá nửa thì rút
		4A-18 rút lui sau đợt 3, phần của ThuRaid2A đúng công thức, giữ 60 %
		4A-18 rút lui sau đợt 3, phần của ThuRaid2B đúng công thức, giữ 60 %
		4A-24 hết trận thì máu tối đa về số gốc, không sót chỉ số nào
		# thua cả đội, thoát lúc đang xem
		4A-13 cả hai hết lượt thì cùng ngồi xem
		4A-18 sân không còn ai đứng đủ một phút thì thua
		4A-18 thua sau khi dọn hai đợt, phần của ThuRaid2A đúng công thức, giữ 25 %
		4A-13 thoát lúc đang xem, vào lại khi trận đã xong thì về chỗ cũ với kiểu chơi cũ
		# người không vào sân, thắng, mở rương
		4A-20 ThuRaid2B nhận lời mà không ở trong sân
		4A-20 đòn đánh thường chỉ tính công một lần
		4A-20 đòn lệnh damage chỉ tính công một lần
		4A-20 đòn chiêu chỉ tính công một lần
		4A-18 thắng trọn ba đợt, phần của ThuRaid2A đúng công thức, giữ 100 %
		4A-20 nhận lời mà không vào sân thì không có phần
		4A-18 mở Rương Công trong Sổ thì nhận đúng, bấm hai lần không nhận hai lần
		4A-18 mở Rương Thủ trong Sổ thì nhận đúng, bấm hai lần không nhận hai lần
		4A-18 mở Rương Trợ trong Sổ thì nhận đúng, bấm hai lần không nhận hai lần
		4A-18 mở rương lúc túi đầy thì món thành nợ, nguyên liệu vẫn vào hồ sơ
		4A-18 nợ trả đủ và chỉ một lần
		# tướng và cờ
		4A-23 Cờ Vũng Độc: đứng yên thì mất máu đều mỗi 1,25 giây
		4A-23 Cờ Vũng Độc: không xuống dưới nửa tim
		4A-22 tướng ngã thì cờ đổ, cả bầy đứng khựng
		4A-22 bầy khựng hai giây rồi đi lại
		4A-22 mảnh tách ra lúc khựng vẫn đi được
		4A-22 mảnh không mang tên tướng và cờ
		4A-23 Cờ Khát Máu: đánh trúng người thì quái lành 35 % máu
		4A-23 Cờ Khát Máu: tướng lành theo máu chưa nhân ba
		4A-23 Cờ Khát Máu: đỡ trọn bằng khiên thì quái không hồi
		4A-23 tướng đổi xác thì con mới vẫn là tướng, còn cờ
		4A-23 hạ con mới thì cờ đổ
		# bùa khi một mình, giao kèo
		4A-21 trong sân chỉ có một người
		4A-21 quái đánh gục người mang bùa, khi một mình
		4A-21 bùa kéo dậy khi một mình sau nửa tới một giây, ít nhất 5 tim, tốn một bùa
		4A-21 có người gục thì giao kèo đứt, dù bùa kéo dậy ngay
		4A-21 giao kèo đứt thì không có quà ngã rẽ
		# tắt công tắc khi rương còn quà
		4A-19 còn bật đủ thì quà nằm yên trong rương (trước khi tắt so2)
		4A-19 tắt so2 thì trong khoảng 2 giây quà vào túi và hồ sơ, đúng một lần
		4A-19 còn bật đủ thì quà nằm yên trong rương (trước khi tắt raid2.ruong)
		4A-19 tắt raid2.ruong thì trong khoảng 2 giây quà vào túi và hồ sơ, đúng một lần
		4A-19 còn bật đủ thì quà nằm yên trong rương (trước khi tắt raid2)
		4A-19 tắt raid2 thì trong khoảng 2 giây quà vào túi và hồ sơ, đúng một lần
		""");

	/** Bài raid-3, theo đoạn của Thu2C. */
	static final Map<String, List<String>> RAID3 = doc("""
		# 4A-31
		4A-31 do netherite khong phu phep, kiem netherite: C quanh 1
		4A-31 do ben cua bo do ay: T quanh 1
		4A-31 nguoi manh: thoi gian ha lech cong thuc duoi 15 %
		4A-31 nguoi yeu: thoi gian ha lech cong thuc duoi 15 %
		4A-31 ti so yeu tren manh dung cong thuc
		# 4A-32
		4A-32 sau khi quet mot bay 8 con, quai don khong dai qua 2 lan
		4A-32 muc dai them dung cong thuc
		# 4A-33
		4A-33 don thuong dung o tran 60 %
		4A-33 chieu bao truoc cua boss dung o tran 85 %
		4A-33 don phan cua boss dung o tran 60 %
		# 4A-34
		4A-34 thoat ra vao lai thi dinh con nguyen
		4A-34 mo duoc trang Uy Hiep luc dang muon mau
		4A-34 do ben khong tang theo mau muon cua Trao Te Luc
		4A-34 mau that cua rieng minh thi co tinh
		# 4A-35
		4A-35 nang lan dau duoc ngay
		4A-35 nang lan hai lien tay thi bi tu choi
		4A-35 moi choi 11.900 tick thi van chua duoc
		4A-35 du 12.000 tick choi thi nang duoc
		4A-35 tat uyhiep.the thi nac 2 coi nhu 0, ho so giu nguyen
		4A-35 vua giao chien thi chua ha duoc
		4A-35 yen 30 giay thi ha duoc, khong phai cho 12.000 tick
		# 4A-30
		4A-30 tang 5 tu boc mot khe
		4A-30 du nam khe cung chay
		4A-30 Nhin Mieng: day mau thi khong an duoc, khong mat mon
		4A-30 Nhin Mieng: duoi 30 % mau thi an duoc
		4A-30 Giap Day: don dung dat con 55 %
		4A-30 Giap Day: nhay bo xuong thi an du
		4A-30 Khat Chien: mau hoi tu ngoai bi keo lai
		4A-30 ep guc duoc de thu bua
		4A-30 bua day voi 5 tim khong bi Khat Chien keo tut lai
		4A-30 Gio Xoay: cui thi bam dat, dung thang thi bi thoi
		4A-30 Con Mat: dung yen khong bi phat, nhuc nhich thi bi
		# 4A-28
		4A-28 khong co trum thi tran rut lui chu khong treo
		4A-28 ca doi giu phan
		# 4A-29 tang 3
		4A-29 tang 3 nghi sau dot 2 thi mo nga re
		4A-29 tang 3 khung dua dung he so mau cho trum
		4A-29 tang 3 trum hang A ra
		4A-29 tang 3 mau trum nhan dung he so
		# 4A-27 tang 1
		4A-27 tang 1 khong qua 30 con cung luc
		4A-27 tang 1 may theo kip 20 nhip moi giay luc dong nhat
		# 4A-27 tang 6
		4A-27 tang 6 khong qua 30 con cung luc
		4A-27 tang 6 may theo kip 20 nhip moi giay luc dong nhat
		# 4A-29 tang 6
		4A-29 tang 6 nghi sau dot 2 thi mo nga re
		4A-29 tang 6 khung dua dung he so mau cho trum
		4A-29 tang 6 trum hang A va S deu ra
		4A-29 tang 6 mau trum nhan dung he so
		# 4A-25 cd_giu_thanh
		4A-25 cd_giu_thanh nguoi dung xa ma quai van di toi noi
		4A-25 cd_giu_thanh con dang dap khong bi dua ve cua
		4A-25 cd_giu_thanh khong con nao bi dua ve cua qua 2 luot mot dot
		4A-25 cd_giu_thanh con khong co duong: xa dich thi duoc dua ve cua dung mot luot, sat dich thi van la dang ban
		# 4A-25 cd_ho_tong
		4A-25 cd_ho_tong nguoi dung xa ma quai van di toi noi
		4A-25 cd_ho_tong con dang dap khong bi dua ve cua
		4A-25 cd_ho_tong khong con nao bi dua ve cua qua 2 luot mot dot
		4A-25 cd_ho_tong con khong co duong: xa dich thi duoc dua ve cua dung mot luot, sat dich thi van la dang ban
		# 4A-26 vuon_da
		4A-26 vuon_da khong qua mot phan muoi
		4A-26 vuon_da khong con nao bi dua ve cua qua 2 luot mot dot
		# 4A-26 cau_vuc
		4A-26 cau_vuc khong qua mot phan muoi
		4A-26 cau_vuc khong con nao bi dua ve cua qua 2 luot mot dot
		# 4A-26 rung_cot
		4A-26 rung_cot co quai ra de dem
		4A-26 rung_cot khong con nao bi dua ve cua qua 2 luot mot dot
		# 4A-26 hai_tang
		4A-26 hai_tang co quai ra de dem
		4A-26 hai_tang khong con nao bi dua ve cua qua 2 luot mot dot
		# 4A-26 dam_nong
		4A-26 dam_nong co quai ra de dem
		4A-26 dam_nong khong con nao bi dua ve cua qua 2 luot mot dot
		# 4A-26 lo_nung
		4A-26 lo_nung co quai ra de dem
		4A-26 lo_nung khong con nao bi dua ve cua qua 2 luot mot dot
		""");
}
