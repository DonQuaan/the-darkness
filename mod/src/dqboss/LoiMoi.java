package dqboss;

import static dqboss.LoiBoss.c;
import static dqboss.LoiBoss.dong;
import static dqboss.LoiBoss.motMinh;
import static dqboss.LoiBoss.nhom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import org.jspecify.annotations.Nullable;

/**
 * Câu cho các thời điểm sau công tắc boss15.loi, nguyên văn từ tài liệu giọng 12 boss cũ. Câu đánh hụt và câu cần dữ liệu chưa đo được
 * (thói quen, chiêu đã hạ ai lần trước...) không nạp.
 */
final class LoiMoi {
	/** Năm thời điểm: dính đòn, có người gục, cả nhóm rời sân, quay lại, sắp thua. */
	record Kho(List<LoiBoss.Cau> dinh, List<LoiBoss.Cau> guc, List<LoiBoss.Cau> roi, List<LoiBoss.Cau> ve, List<LoiBoss.Cau> thua) {}

	/** Một Lời Đoán: khoá thói quen, giá trị (null: giá trị nào cũng được), câu kèm điều kiện số người. */
	record Doan(String khoa, @Nullable String giaTri, LoiBoss.Cau cau) {}

	/** Phần riêng từng boss: câu ra mắt theo tính khí, Lời Đoán và các lời phụ. */
	record Phu(Map<TinhKhi, List<LoiBoss.Cau>> raMat, List<Doan> doan, List<LoiBoss.Cau> pha, List<LoiBoss.Cau> hetChoang,
			List<LoiBoss.Cau> phaHut, List<LoiBoss.Cau> doanSai, List<LoiBoss.Cau> tho) {
		static final Phu RONG = new Phu(Map.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
	}

	/** Mã boss -> phần riêng; boss chưa khai thì rỗng. */
	static final Map<String, Phu> PHU = new HashMap<>();

	static final String THACH_THO_CHAN = "Tay kẹt. Không đổi gì.";
	static final String THACH_THO_TRU = "Đèn nguội. Tháp vẫn nặng.";
	static final String HU_THO_DEN = "Đoạn này ta đứng yên. Ta vốn đứng yên ở đoạn này.";
	static final String HU_THO_GUONG = "Ngươi chọn đúng. Một trong bốn, đừng tự hào.";
	static final String HU_THO_SUP = "Trời đã sập. Ngươi còn đứng. Lạ... [nhiễu]không lạ[/].";
	static final String HU_PHA_1 = "Ta... đang [nhiễu]rơi[/]. Đoạn này không có trong sách.";
	static final String HU_PHA_2 = "Lại rơi. Vậy là nhánh này có thật.";
	static final String HU_PHA_3 = "{ten} đi vòng ra sau ta. Ta đã thấy, và đã mặc kệ.";

	static final String MOC_THO_MAM = "Vội gì. Ta chỉ đang nghe đất uống nước.";
	static final String MOC_THO_RE = "Ta cúi xuống xem gốc. Không phải cúi trước ngươi.";
	static final String DIEU_THO_HUT = "Đất. Thứ ngươi gọi là nhà. Thấp thật.";
	static final String DIEU_THO_TRUNG = "Ta đứng đây một nhịp, cho ngươi nhìn gần.";
	static final String DIEU_THO_BAO = "Bão cũng phải lấy hơi. Đừng tưởng đó là [nghiêng]cơ hội[/].";
	static final String DIEU_PHA_1 = "Sét của ta... nghe lời một [nhấn]cọc đồng[/]?";
	static final String DIEU_PHA_2 = "Được. Ngươi học được một trò. Bầu trời có nhiều trò hơn.";
	static final String DIEU_PHA_3 = "{ten} cứ nép vào cái cọc ấy. Ta sẽ đi đường khác.";
	static final String TUONG_THO_XUNG = "Mỗ đứng lại, nghe xem ai còn bước.";
	static final String TUONG_THO_XU = "Sắt im rồi. Để mỗ nghe còn mấy nhịp thở.";
	static final String THO_MO_DEN = "Mồi đèn. Đừng lại gần.";

	static final String HAI_THO_XOAY = "Bản vương nghỉ một nhịp. Nước vẫn ép ngươi.";
	static final String HAI_THO_AP = "Lại gần đi. Bản vương muốn nghe xem ai còn thở.";
	static final String HAI_THO_KINH = "Bản vương ngồi xuống không phải vì [nghiêng]mệt[/]. Đáy là chỗ của vua.";

	static final String NUOT_THO_VUC = "Ta đang chọn xem tắt ngọn nào trước.";
	static final String NUOT_THO_HUT = "Chỗ này còn hơi người. Ngươi [nghiêng]học nhanh[/] hơn ta tính.";
	static final String NUOT_PHA_1 = "Ngươi giấu sáng sau lưng. Được. Ta sẽ tắt từng cái, [nhấn]trước mặt ngươi[/].";
	static final String NUOT_PHA_2 = "Lại đèn sau lưng. {ten} bày ra trò này. Ta tắt {ten} trước.";
	static final String NUOT_PHA_3 = "Nhiều đèn thế kia. Ngươi định [nhiễu]giấu ta[/] cái gì?";

	static final String BANG_THO_BAO = "Cho ta một lát. Kết quả này đáng ghi lại.";
	static final String BANG_THO_LINH = "Mẫu ấy ta giữ ba trăm năm. Không sao.";

	static final String HEO_THO_CHAN = "Đứng gần thế. Ngươi tưởng ta mệt thật à?";
	static final String HEO_THO_NHAM = "Nóng không? Ta sống ở đây.";

	static final String DIEM_C1 = "Trái ghi tội. Phải thi hành. Bản toà chỉ việc nhìn.";
	static final String DIEM_K1 = "Bản toà nghị án. Bị cáo chờ.";
	static final String DIEM_K2 = "Xích hụt. Tên ngươi vẫn nằm trong hồ sơ.";
	static final String DIEM_K3 = "Phán quan ngã. Bản án [đậm]không ngã theo[/].";
	static final String DIEM_P1 = "Bác... Không. [đậm]Chấp nhận kháng nghị[/].";
	static final String DIEM_P2 = "Nhận tội nhanh thế. Bản toà chưa kịp chuẩn bị.";
	static final String DIEM_P3 = "Hết hạn trả lời. Im lặng cũng là một lời khai.";

	static {
		// phản ứng khi cãi án nói thẳng từ DiemVuong (ngay sau câu tuyên án, bộ xếp sẽ bỏ) nên pha, phaHut để trống
		PHU.put("diem_vuong", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("Miễn tranh tụng. [tiêu-đề]Thi hành ngay.[/]"),
								c("[tiêu-đề]Án đã có trước khi ngươi bước vào.[/]")),
						TinhKhi.MUU_MO, List.of(c("[tiêu-đề]Bị cáo cứ nói.[/] Mỗi bước chân của ngươi đều là lời khai."),
								c("Bản toà để ngỏ một lối. [tiêu-đề]Hãy tự hỏi vì sao.[/]")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Phiên này sẽ dài.[/] Bản toà có thừa thời gian để chờ ngươi."),
								c("[tiêu-đề]Mời bị cáo đứng đúng chỗ.[/] Chưa tới lượt ngươi."))),
				List.of(new Doan("huong_ne", "trai", c("Hồ sơ ghi {ten} né [gạch]bên trái[/], {so} lần trên mười.")),
						new Doan("huong_ne", "phai", c("Hồ sơ ghi {ten} né [gạch]bên phải[/]. Bản toà đã cho chặn.")),
						new Doan("huong_ne", "lui", c("{ten} chạy lùi khi lửa tới. Kẻ có tội thường nhìn phía sau.")),
						new Doan("moc_thuoc", null, c("{ten} xin hoãn án bằng một bình thuốc, lúc còn {so} tim. Bác.")),
						new Doan("khoang_cach", "xa", nhom("{ten} đứng xa nhất {so} lần. Xích này rèn cho kẻ đứng xa.")),
						new Doan("guc_dau", null, nhom("Nhân chứng đều khai: {ten} gục đầu tiên, {so} phiên rồi.")),
						new Doan("don_quai", null, nhom("{ten} bỏ bạn để đánh riêng Phán Quan. Đã ghi vào hồ sơ.")),
						new Doan("cuu_ngay", "co", nhom("{ten} sẽ chạy tới đỡ bạn. Tình nghĩa cũng là [gạch]tình tiết tăng nặng[/].")),
						new Doan("vao_vong", "muon", nhom("{ten} vào vòng lửa xanh sau cùng {so} lần. Muộn là lời thú tội."))),
				List.of(),
				List.of(),
				List.of(),
				List.of(c("Lời khai mới. Hồ sơ được [gạch]sửa đổi[/].")),
				List.of(c(DIEM_K1), c(DIEM_K2), c(DIEM_K3))));
		PHU.put("bang_vuong", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(nhom("[tiêu-đề]Mời quý vị vào phòng mẫu.[/] Ta làm nhanh thôi."),
								c("[tiêu-đề]Thí nghiệm bắt đầu.[/] {so} sinh vật ấm, một căn phòng lạnh.")),
						TinhKhi.MUU_MO, List.of(c("Ta đã viết sẵn kết luận. [tiêu-đề]Ngươi chỉ cần diễn lại.[/]"),
								nhom("Một người trong quý vị sẽ làm hỏng tất cả. [tiêu-đề]Ta biết tên.[/]")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Cái lạnh không tấn công ai.[/] Nó chỉ chờ."),
								nhom("[tiêu-đề]Ta có thời gian.[/] Quý vị chỉ có thân nhiệt."))),
				List.of(new Doan("huong_ne", "trai", c("Ghi chú: {ten} né trái {so} phần trăm số lần. Mẫu rất ổn định.")),
						new Doan("huong_ne", "phai", c("{ten} lệch phải, đều đặn. Ta quý những mẫu [nghiêng]không biết học[/].")),
						new Doan("huong_ne", "lui", c("{ten} lùi khi cọc băng mọc lên. Phản xạ của loài nhỏ bé.")),
						new Doan("moc_thuoc", null, c("{ten} chữa thương ở mốc {so} tim. Con người chính xác nhất khi sợ.")),
						new Doan("khoang_cach", "xa", c("{ten} đứng xa quan sát. Đó là việc của ta, không phải của ngươi.")),
						new Doan("doi_hinh", "chum", nhom("Quý vị đứng chụm để tìm hơi ấm. Cảm động, và tiện cho ta.")),
						new Doan("guc_dau", null, nhom("{so} trận, mẫu {ten} vỡ trước tiên. Lạ là quý vị vẫn mang theo.")),
						new Doan("cuu_ngay", null, nhom("{ten} bỏ chỗ ấm để cứu người. Thất bại cao thượng vẫn là thất bại."))),
				List.of(),
				List.of(c("Ta sẽ gọi đó là sai số.")),
				List.of(c("Vung đúng ý, sai thời điểm. Một mẫu đẹp.")),
				List.of(c("Ngoại lệ. Ta không thích [nghiêng]ngoại lệ[/].")),
				List.of(c(BANG_THO_BAO), c(BANG_THO_LINH))));
		PHU.put("heo_vuong", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Chạy đi.[/] Ta để ngươi đi trước ba hơi thở."),
								nhom("[tiêu-đề]Ta ngửi thấy {so} nỗi sợ.[/] Có một cái còn rất mới.")),
						TinhKhi.MUU_MO, List.of(nhom("Ta chưa chọn ai cả. [tiêu-đề]Để bầy tự đẩy ra một kẻ.[/]"),
								dong("[tiêu-đề]Bầy đông thật.[/] Kẻ nào đứng rìa ngoài, kẻ đó là của ta."),
								motMinh("[tiêu-đề]Con mồi đi lẻ.[/] Bầy của ngươi bỏ ngươi từ lúc nào?")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Đã vào hang ta thì nói khẽ thôi.[/]"),
								c("[tiêu-đề]Ta không đói.[/] Đó mới là tin xấu cho ngươi."))),
				List.of(new Doan("huong_ne", "trai", c("{ten} bẻ sang trái {so} lần rồi. Con mồi nào cũng có một lối.")),
						new Doan("huong_ne", "phai", c("Dấu chân {ten} lệch phải, {so} vết. Ta đọc dấu chân giỏi lắm.")),
						new Doan("huong_ne", "lui", c("{ten} lùi thẳng lưng, {so} lần trên mười. Lùi thế là tự vào góc.")),
						new Doan("huong_ne", "ap_vao", c("{ten} hay lao thẳng vào ta. Can đảm, hoặc không biết ngửi nguy hiểm.")),
						new Doan("moc_thuoc", null, c("Tới {so} tim, {ten} khát. Con mồi khát quên nhìn quanh.")),
						new Doan("khoang_cach", "xa", nhom("{ten} đứng xa bầy nhất. Ngươi vừa tự chọn giúp ta.")),
						new Doan("guc_dau", null, nhom("Mùi của {ten} ta thuộc nhất. {so} trận ngã đầu tiên.")),
						new Doan("doi_hinh", "tan", nhom("Bầy này cứ sợ là tản. Ta chỉ cần giậm chân [đậm]một cái[/]."))),
				List.of(c("Hòn đá ấy... [đậm]ngươi đặt ta vào đó[/].")),
				List.of(c("Con mồi biết đặt bẫy. Lâu rồi ta mới gặp.")),
				List.of(c("Vội thế. Ta còn chưa chọn đường.")),
				List.of(c("Mùi này lừa ta. Khá.")),
				List.of(c(HEO_THO_CHAN), c(HEO_THO_NHAM))));
		PHU.put("nuot_sang", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("Ta đợi đủ lâu rồi. [tiêu-đề]Ngọn nào cũng phải tắt.[/]"),
								c("Ngươi mang sáng xuống tận đây. [tiêu-đề]Để lại hết cho ta.[/]")),
						TinhKhi.MUU_MO, List.of(c("Tắt đèn rồi. [tiêu-đề]Tới lượt ngươi trốn.[/]"),
								c("Ta sẽ nhắm mắt đếm. [tiêu-đề]Ngươi có tin ta không?[/]")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Ai động đậy trước thì thua.[/] Ta chưa thua bao giờ."),
								c("[tiêu-đề]Đừng nhúc nhích.[/] Luật hôm nay chỉ có một dòng ấy."))),
				List.of(new Doan("huong_ne", "trai", c("{ten} sắp chạy sang [nhấn]trái[/]. Ta đã lấy hết sáng ở bên ấy.")),
						new Doan("huong_ne", "phai", c("{ten} sắp chạy sang [nhấn]phải[/]. Bên ấy ta đã đứng chờ.")),
						new Doan("dung_yen", "nhuc", c("{ten} động đậy {so} lần lúc phải đứng yên. Không ai nhắc ngươi sao?")),
						new Doan("moc_thuoc", null, c("Chút sáng trong bình thuốc tố cáo {ten}, đúng lúc còn {so} tim.")),
						new Doan("khoang_cach", "xa", nhom("{ten} lại đứng xa nhất. Chỗ xa nhất cũng là chỗ [nghiêng]tối nhất[/].")),
						new Doan("xoay_lan", "co", c("{ten} cứ quay đầu tìm ta. Ta chỉ cần cái lưng ngươi.")),
						new Doan("guc_dau", null, nhom("{so} trận, {ten} tắt trước tiên. Ta nhớ đủ từng trận.")),
						new Doan("cuu_ngay", "co", nhom("{ten} sẽ chạy tới cứu bạn, như {so} lần trước. Ta đứng sẵn ở đó.")),
						new Doan("doi_hinh", "chum", nhom("Các ngươi đứng sát vào nhau. Một tiếng gọi của ta là đủ."))),
				List.of(c(NUOT_PHA_1)),
				List.of(),
				List.of(),
				List.of(c("Ngươi đổi hướng. Tốt. Giờ ta biết cả hai hướng.")),
				List.of(c(NUOT_THO_VUC), c(NUOT_THO_HUT))));
		PHU.put("hai_vuong", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("Nước đã quá đầu ngươi rồi. [tiêu-đề]Bản vương không cần đợi nữa.[/]"),
								c("Đáy đã gần. [tiêu-đề]Ngươi tự xuống, hay chìm xuống?[/]")),
						TinhKhi.MUU_MO, List.of(c("[tiêu-đề]Kẻ thông minh bơi thẳng vào lưới.[/] Bản vương thích kẻ thông minh."),
								c("Cứ nhìn mặt nước đi. [tiêu-đề]Dòng bên dưới đang nhìn lại.[/]")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Đại dương không đuổi theo ai.[/] Nó đợi."),
								c("Cứ đánh. [tiêu-đề]Bản vương nghe hơi ngươi cạn dần.[/]"))),
				List.of(new Doan("huong_ne", "trai", c("{ten} sẽ bơi sang [nhấn]trái[/]. Đinh ba của bản vương đã nằm đợi bên ấy.")),
						new Doan("huong_ne", "phai", c("{ten} sẽ bơi sang [nhấn]phải[/]. Nước bên ấy sâu hơn ngươi tưởng.")),
						new Doan("moc_thuoc", null, c("Bọt thuốc của {ten} nổi lên ở {so} tim. Bản vương chỉ việc đợi bọt.")),
						new Doan("guc_dau", null, nhom("{so} trận, {ten} hết hơi trước tiên. Bản vương chỉ ngồi đợi.")),
						new Doan("bong_gan", "co", c("{ten} chui vào bong bóng gần nhất {so} lần. Bản vương đã đặt nó ở đấy."))),
				List.of(c("Nước ở đây... [nhấn]nông quá[/]. Ngươi đã kéo bản vương lên từ lúc nào?")),
				List.of(),
				List.of(),
				List.of(c("Ngươi rẽ ngược dòng. Bản vương có thừa thì giờ để xem lại.")),
				List.of(c(HAI_THO_XOAY), c(HAI_THO_AP), c(HAI_THO_KINH))));
		PHU.put("tuong_quan", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Mỗ nghe đủ rồi.[/] Kẻ bước nặng nhất, mỗ tới trước."),
								nhom("Khiên nào ở đây kêu to nhất? [tiêu-đề]Mỗ gõ thử từng tấm.[/]")),
						TinhKhi.MUU_MO, List.of(nhom("[tiêu-đề]Có kẻ vừa nín thở.[/] Mỗ sẽ không nói đó là ai."),
								c("[tiêu-đề]Mỗ sẽ gõ một tiếng giả.[/] Ngươi cứ tin tai mình xem.")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Mỗ không cần mắt.[/] Cứ rút kiếm, mỗ nghe được cả tiếng vỏ."),
								c("[tiêu-đề]Đêm này lặng lắm.[/] Ngươi thở một hơi, mỗ biết thêm một điều."))),
				List.of(new Doan("huong_ne", "trai", c("Đế giày {ten} miết sang trái, {so} lần. Mỗ quen tiếng ấy rồi.")),
						new Doan("huong_ne", "phai", c("Bên phải của {ten} sột soạt trước khi cả người kịp động.")),
						new Doan("huong_ne", "lui", c("Gót {ten} lùi trước, mũi chân theo sau. Tiếng của kẻ sắp chạy.")),
						new Doan("moc_thuoc", null, c("Tiếng nút bình của {ten} bật ở {so} tim. Mỗ thuộc tiếng ấy.")),
						new Doan("khoang_cach", "xa", nhom("{ten} đứng xa quá. Bạn ngươi gọi, chỉ có mỗ nghe.")),
						new Doan("do_ne", "khien_som", c("Khiên của {ten} kẽo kẹt {so} lần trước khi mỗ động. Sớm quá.")),
						new Doan("guc_dau", null, nhom("{so} trận, tiếng giáp đổ đầu tiên là của {ten}. Nghe mãi thành quen.")),
						new Doan("cuu_ngay", "co", nhom("Sau tiếng ngã là tiếng chân {ten}, {so} lần. Mỗ đợi bước thứ ba."))),
				List.of(c("Tấm khiên ấy... mỗ [đậm]không nghe thấy[/].")),
				List.of(c("Ngươi giơ khiên mà không một tiếng động. Ai dạy ngươi?")),
				List.of(c("Sớm. Mỗ nghe da khiên căng từ hai bước trước.")),
				List.of(c("Chân ngươi vừa nói dối. Mỗ sẽ nghe lại.")),
				List.of(c(TUONG_THO_XUNG), c(TUONG_THO_XU))));
		PHU.put("thach_ve", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("Vật lạ. [tiêu-đề]Tháp nghiền.[/]"),
								c("[tiêu-đề]Tháp không hỏi tên.[/]")),
						TinhKhi.MUU_MO, List.of(c("Tháp đứng yên. [tiêu-đề]Vật lạ tự sai.[/]"),
								c("Đo xong. [tiêu-đề]Thừa {so} vật.[/]")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Cửa đã khoá.[/] Từ bên trong."),
								c("[tiêu-đề]Đá không vội.[/]"))),
				List.of(new Doan("huong_ne", "trai", c("{ten}. Né trái. {so} trên mười.")),
						new Doan("huong_ne", "phai", c("{ten}. Né phải. Đã chờ bên phải.")),
						new Doan("huong_ne", "lui", c("{ten} lùi. Sóng đi xa hơn.")),
						new Doan("moc_thuoc", null, c("{ten}. Vá lúc {so} tim. Đã tính.")),
						new Doan("khoang_cach", "xa", c("{ten} đứng xa. Tháp ném [đậm]xa hơn[/].")),
						new Doan("khoang_cach", "gan", c("{ten} áp sát. {so} trên mười.")),
						new Doan("guc_dau", null, nhom("Yếu nhất: [gạch]{ten}[/]. Gục đầu {so} trận.")),
						new Doan("doi_hinh", "chum", nhom("Đứng chụm. Một nhát đủ."))),
				List.of(c("Cuốc. [đậm]Không hợp lệ.[/]")),
				List.of(),
				List.of(),
				List.of(c("Sai số. Đã sửa.")),
				List.of(c(THACH_THO_CHAN), c(THACH_THO_TRU))));
		PHU.put("hu_khong", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Ngươi đã thua rồi.[/] Ta chỉ tới để xem lại."),
								c("[tiêu-đề]Kết cục đến sớm hôm nay.[/]")),
						TinhKhi.MUU_MO, List.of(c("Có bốn con đường. [tiêu-đề]Ta đứng ở cuối cả bốn.[/]"),
								c("[tiêu-đề]Ngươi đã tin vào mắt mình.[/] Ta bắt đầu từ chỗ ấy.")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Ta đã xem trận này nghìn lần.[/] Cứ từ từ mà đi tới."),
								c("Đánh đi. [tiêu-đề]Ta đợi ở đoạn ngươi buông tay.[/]"))),
				List.of(new Doan("huong_ne", "trai", c("{ten} đã né sang [nhấn]trái[/]. Ngươi chỉ chưa kịp làm thôi.")),
						new Doan("huong_ne", "phai", c("{ten} đã né sang [nhấn]phải[/]. Ta đứng đó từ trước.")),
						new Doan("huong_ne", "lui", c("Trong {so} trên mười lần, {ten} lùi lại. Đây là một trong số đó.")),
						new Doan("moc_thuoc", null, c("Đoạn {ten} dốc bình, {so} tim. Ta gấp góc trang ấy từ lâu.")),
						new Doan("khoang_cach", "xa", c("{ten} giữ {so} khối với ta. Khoảng cách là thứ ta gấp lại được.")),
						new Doan("guc_dau", null, nhom("{so} kết cục mở đầu bằng {ten} gục xuống. Ta chán cảnh ấy rồi.")),
						new Doan("bong_than", "co", c("Đã {so} lần {ten} chọn bản sao gần nhất. Đoạn ấy ta thuộc.")),
						new Doan("doi_hinh", "tan", nhom("Các ngươi tản ra. Ta xem cảnh này rồi, kẻ đứng lẻ là {ten}.")),
						new Doan("lam_trai", "co", c("{ten} đã định làm ngược lời ta. Ta đã xem cả đoạn đó."))),
				List.of(c(HU_PHA_1), c(HU_PHA_2)),
				List.of(),
				List.of(c(HU_PHA_3)),
				List.of(c("Ta đã đọc cho ngươi nghe câu sai. Cố ý.")),
				List.of(c(HU_THO_DEN), c(HU_THO_GUONG), c(HU_THO_SUP))));
		PHU.put("moc_tinh", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Đến mùa tỉa cành rồi.[/] Ta bắt đầu từ cành yếu nhất."),
								nhom("[tiêu-đề]Luống này mọc lộn xộn quá.[/] Để ta dọn lại cho ngay hàng.")),
						TinhKhi.MUU_MO, List.of(c("[tiêu-đề]Vào đi.[/] [nghiêng]Chân ngươi[/] đã tính sẵn đường chạy từ ngoài kia."),
								nhom("[tiêu-đề]Đông đủ cả.[/] Vậy ai là kẻ được mang theo cho đủ số?")),
						TinhKhi.THU_THE, List.of(c("Ta có cả nghìn mùa. [tiêu-đề]Ngươi có bao lâu?[/]"),
								c("[tiêu-đề]Cứ đánh đi.[/] Ta đã ngủ qua những cơn bão lớn hơn ngươi."))),
				List.of(new Doan("huong_ne", "trai", c("{ten}, mầm nghiêng về phía nắng. Còn ngươi nghiêng về bên trái, {so} lần.")),
						new Doan("huong_ne", "phai", c("Bên phải, lại bên phải. {ten} à, rễ ta thuộc lối đó rồi.")),
						new Doan("huong_ne", "lui", c("Cứ mười lần thì {so} lần {ten} lùi. Ta gọi đó là héo.")),
						new Doan("moc_thuoc", null, c("Cây khát thì rũ lá. {ten} rũ xuống ở {so} tim.")),
						new Doan("khoang_cach", "xa", nhom("{ten} đứng xa thế kia. Ngươi sợ ta, hay sợ phải cứu bạn?")),
						new Doan("khoang_cach", "gan", c("{ten} thích áp sát gốc. Bóng râm của ta [nghiêng]cũng thích ngươi[/].")),
						new Doan("guc_dau", null, nhom("{so} trận, {ten} đổ trước tiên. Luống này nên nhổ mầm ấy từ sớm.")),
						new Doan("cuu_ngay", "co", nhom("{ten} chạy tới người ngã {so} lần rồi. [nhấn]Lòng tốt[/] dễ đoán nhất vườn."))),
				List.of(c("Lửa à. Vậy ra có một mầm [nhấn]biết nghĩ[/].")),
				List.of(c("Ta sẽ nhớ ai là người cầm đuốc.")),
				List.of(c("Ngươi đốt cỏ. Ta đứng ở đây.")),
				List.of(c("Mầm này đổi hướng mọc. Lạ thật.")),
				List.of(c(MOC_THO_MAM), c(MOC_THO_RE))));
		PHU.put("pharaoh", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Quỳ xuống.[/] Trẫm chỉ nói một lần."),
								c("[tiêu-đề]Cát đã nhận ra chủ của nó.[/] Đến lượt ngươi.")),
						TinhKhi.MUU_MO, List.of(nhom("[tiêu-đề]Trẫm cấm các ngươi tin nhau.[/] Thử trái lệnh xem."),
								nhom("[tiêu-đề]{ten} đứng ngoài phán quyết đầu tiên.[/] Những kẻ còn lại, tự hỏi vì sao."),
								motMinh("[tiêu-đề]Trẫm cấm ngươi quay đầu.[/] Đường về đã thuộc về cát.")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Trẫm không đứng dậy vì khách nhỏ.[/]"),
								c("[tiêu-đề]Cứ dâng lễ bằng kiếm.[/] Trẫm ngồi xem ai mỏi tay trước."))),
				List.of(new Doan("huong_ne", "trai", c("Bên trái, {so} lần. {ten} bước đúng lối trẫm vạch trên cát.")),
						new Doan("huong_ne", "phai", c("Trẫm phán: {ten} sẽ sang phải. Đã {so} lần ngươi làm đúng lời ấy.")),
						new Doan("huong_ne", "lui", c("{so} lần trong mười, {ten} lùi trước ngai. Đúng phép tắc đấy.")),
						new Doan("moc_thuoc", null, c("{ten} ngửa cổ uống ở tim thứ {so}. Trẫm cấm uống trước ngai.")),
						new Doan("khoang_cach", "xa", c("{ten} đứng tận cuối điện. Kẻ biết thân phận mình thật đáng quý.")),
						new Doan("doi_hinh", "chum", nhom("Các ngươi túm tụm trước ngai. Một lời nguyền là đủ cho cả đám.")),
						new Doan("guc_dau", null, nhom("{so} trận, {ten} ngã trước tất cả. Trẫm đã quen chỗ nằm ấy.")),
						new Doan("danh_dau", null, nhom("{so} trận, {ten} mở đòn đầu tiên. Những kẻ kia [nhấn]để ngươi[/] làm thế."))),
				List.of(c("Tên trẫm... trả lại đây. [đậm]Trẫm ra lệnh.[/]")),
				List.of(),
				List.of(c("Đọc sai tên vua là tội. Sai lần nữa, tên trẫm tắt.")),
				List.of(c("Ngươi dám làm khác lời trẫm phán?")),
				List.of(c(Pharaoh.THO_DAO), c(Pharaoh.THO_VE_BINH))));
		PHU.put("loi_dieu", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("Hôm nay ta không lượn. [tiêu-đề]Ta bổ xuống ngay.[/]"),
								c("[tiêu-đề]Bầu trời đã chọn xong con mồi.[/]")),
						TinhKhi.MUU_MO, List.of(c("[tiêu-đề]Cứ chạy đi.[/] Ta thích nhìn từ trên này, trước khi chọn."),
								c("Bóng ta ở khắp sân. [tiêu-đề]Tìm xem đâu là ta.[/]")),
						TinhKhi.THU_THE, List.of(c("Muốn chạm vào ta? [tiêu-đề]Hãy học cách ngẩng đầu.[/]"),
								c("Trời còn cao, giông còn dài. [tiêu-đề]Ta chẳng việc gì phải vội.[/]"))),
				List.of(new Doan("huong_ne", "trai", c("{ten} lại sắp né sang [nhấn]trái[/]. Cái bóng của ngươi đã nói trước rồi.")),
						new Doan("huong_ne", "phai", c("{ten} lại sắp dạt sang [nhấn]phải[/]. Gió đã kể hết cho ta.")),
						new Doan("huong_ne", "lui", c("{ten}, mười nhát sét thì {so} nhát ngươi lùi. Ta đã đánh dấu phía sau.")),
						new Doan("moc_thuoc", null, c("Tới {so} tim, {ten} cúi đầu mở bình. Chim săn chỉ đợi cái cúi đầu.")),
						new Doan("danh_dau", null, nhom("{ten} xông lên trước {so} trận rồi. Đàn nào cũng có một con như thế.")),
						new Doan("guc_dau", null, nhom("Các ngươi muốn biết ai gục trước? Hỏi {ten} đi. {so} trận rồi."))),
				List.of(),
				List.of(),
				List.of(),
				List.of(c("Ngươi rẽ ngược gió. Cũng được, ta vẫn thấy.")),
				List.of(c(DIEU_THO_HUT), c(DIEU_THO_TRUNG), c(DIEU_THO_BAO))));
		PHU.put("tho_mo", new Phu(
				Map.of(TinhKhi.HUNG_HANG, List.of(c("[tiêu-đề]Vào ca.[/] Không ai về sớm."),
								nhom("[tiêu-đề]Đủ {so} người xuống.[/] Đếm ngược từ đây.")),
						TinhKhi.MUU_MO, List.of(c("[tiêu-đề]Bước khẽ.[/] Ta đã đi trước ngươi một vòng."),
								c("[tiêu-đề]Đường ra có ba lối.[/] Ta đã chọn hộ.")),
						TinhKhi.THU_THE, List.of(c("[tiêu-đề]Cửa hầm đóng rồi.[/]"),
								c("[tiêu-đề]Ta không vội.[/] Dầu đèn của ngươi cạn trước."))),
				List.of(new Doan("huong_ne", "trai", c("{ten}. Trái. Lại trái.")),
						new Doan("huong_ne", "phai", c("{ten} rẽ phải. Hầm bên phải sập trước.")),
						new Doan("huong_ne", "lui", c("Mười lần, {ten} lùi {so}.")),
						new Doan("moc_thuoc", null, c("{ten} rót dầu ở vạch {so}. Ta khắc vạch ấy vào vách.")),
						new Doan("khoang_cach", "xa", nhom("{ten} đứng xa nhất. Kẻ bỏ ta lại cũng vậy.")),
						new Doan("khoang_cach", "gan", c("{ten} đứng sát. Ta khỏi phải đào xa.")),
						new Doan("guc_dau", null, nhom("{ten} [gạch]ngã trước[/], {so} trận. Vách ta khắc đủ vạch.")),
						new Doan("cuu_ngay", "co", nhom("Có người ngã, {ten} chạy tới. {so} lần. Ta đào sẵn lối."))),
				List.of(c("Cái tên đó... [nhiễu]không còn ai gọi[/].")),
				List.of(c("Ngươi đọc sai.")),
				List.of(c("Đúng. Cứ để đó.")),
				List.of(c("Khắc nhầm. Đục lại.")),
				List.of(c(THO_MO_DEN))));
	}

	static Phu phu(LoaiBoss l) {
		return PHU.getOrDefault(l.ma, Phu.RONG);
	}

	// ---------- Điều kiện ----------
	private static Predicate<XepLoi.Ca> chieu(String... ten) {
		List<String> ds = List.of(ten);
		return x -> x.chieu != null && ds.contains(x.chieu);
	}

	private static final Predicate<XepLoi.Ca> CO_CHIEU = x -> x.chieu != null;
	private static final Predicate<XepLoi.Ca> DO_DUOC = x -> x.doDuoc;
	private static final Predicate<XepLoi.Ca> DA_DANH = x -> x.truoc != null && x.truoc.nguoi().contains(x.ai);
	private static final Predicate<XepLoi.Ca> DA_GUC = x -> x.truoc != null && x.truoc.guc().containsKey(x.ai);
	private static final Predicate<XepLoi.Ca> GUC_DAU = x -> x.truoc != null && x.ai != null && x.ai.equals(x.truoc.gucDau());
	private static final Predicate<XepLoi.Ca> CUNG_NHOM = x -> x.truoc != null && x.truoc.nguoi().equals(x.coMat);
	private static final Predicate<XepLoi.Ca> IT_HON = x -> x.truoc != null && x.coMat.size() < x.truoc.nguoi().size();
	private static final Predicate<XepLoi.Ca> DONG_HON = x -> x.truoc != null && x.coMat.size() > x.truoc.nguoi().size();
	/** Có người mới, và người được gọi tên là người cũ. */
	private static final Predicate<XepLoi.Ca> CO_MOI = x -> x.truoc != null && x.truoc.nguoi().contains(x.ai) && !x.truoc.nguoi().containsAll(x.coMat);
	private static final Predicate<XepLoi.Ca> NAM_PHUT = x -> x.namPhut;

	private static final ToIntFunction<XepLoi.Ca> TONG_GUC = x -> x.truoc == null ? 0 : x.truoc.tongGuc();
	private static final ToIntFunction<XepLoi.Ca> SO_GUC = x -> x.truoc == null ? 0 : x.truoc.guc().getOrDefault(x.ai, 0);
	private static final ToIntFunction<XepLoi.Ca> PHAN_TRAM = x -> x.truoc == null ? 0 : x.truoc.phanTram();

	// Phải đứng SAU các điều kiện ở trên: Java khởi tạo biến tĩnh theo thứ tự viết, đứng trước thì câu nhận điều kiện null.
	private static final Map<String, Kho> KHO = new HashMap<>();

	static {
		for (LoaiBoss l : LoaiBoss.values()) KHO.put(l.ma, tao(l.ma));
	}

	/** Boss từ dữ liệu: không có câu riêng cho các lúc này, chỉ nói câu trong tệp của nó. */
	private static final Kho RONG = new Kho(List.of(), List.of(), List.of(), List.of(), List.of());

	static Kho cua(LoaiBoss l) {
		return KHO.getOrDefault(l.ma, RONG);
	}

	/** Câu rời sân: nhóm bỏ chạy của LoiBoss; sáu boss đầu tách riêng câu cuối cho lúc đặt lại. */
	private static List<LoiBoss.Cau> roi(String ma) {
		List<LoiBoss.Cau> ds = LoiBoss.boChay(ma);
		return switch (ma) {
			case "moc_tinh", "pharaoh", "tuong_quan", "heo_vuong", "bang_vuong" -> ds.subList(0, ds.size() - 1);
			case "tho_mo" -> {
				List<LoiBoss.Cau> ra = new ArrayList<>(ds.subList(0, ds.size() - 1));
				ra.add(c("Đi cả rồi. Như lần trước.").neu(x -> x.soLanRoi >= 2));
				yield ra;
			}
			default -> ds;
		};
	}

	private static Kho tao(String ma) {
		return switch (ma) {
			case "moc_tinh" -> new Kho(
					List.of(c("Ngươi giẫm đúng chỗ ta chừa cho ngươi.").neu(chieu("Rễ Trói", "Bào Tử Độc")),
							c("Đứng yên nào. Cành giãy thì vết cắt càng xấu.").neu(chieu("Rễ Trói")),
							c("Đau một chút thôi. Cây nào được uốn mà chẳng đau.")),
					List.of(c("{ten} nằm xuống rồi. Đất ở đây rất biết giữ người."),
							nhom("Bớt một cành. Nhựa sẽ dồn về những cành xứng đáng hơn."),
							nhom("Đừng buồn cho {ten}. Các ngươi đã thấy trước chuyện này mà, phải không?"),
							nhom("Cứ đến đỡ {ten} đi. Ta chờ [nhấn]hai người[/] nằm cạnh nhau.").neu(DO_DUOC),
							motMinh("Cả vườn có một mầm, và mầm ấy vừa gãy. Ta gieo lại."),
							motMinh("Ngươi tới một mình. Ta sẽ trồng ngươi cạnh cổng làm gương.")),
					roi(ma),
					List.of(c("Lại là {ten}. Cành gãy lần trước đã liền chưa?").neu(DA_GUC),
							nhom("Lần trước ta còn {so} phần trăm nhựa. Các ngươi còn lại mấy người?").so(PHAN_TRAM),
							nhom("Các ngươi quay lại với đúng đội hình cũ. [nghiêng]Và đúng lỗi cũ.[/]").neu(CUNG_NHOM)),
					List.of(c("Chặt nhanh lên. Cây ngã về phía nào, ngươi đã tính chưa?"),
							c("Nhựa ta cạn. Rễ ta vẫn nằm dưới chân ngươi."),
							c("Chưa ai đốn nổi ta. Ngươi không biết phải làm gì tiếp đâu."),
							c("Lại gần nữa đi. Tán lá này [nghiêng]không còn che được lưng ta[/].")));
			case "tho_mo" -> new Kho(
					List.of(c("Chậm một nhịp."),
							c("Đá không biết đau. Nó chỉ biết rơi.").neu(chieu("Sập Hầm")),
							c("Ngươi nghe tiếng xì. Ngươi vẫn đứng đó.").neu(chieu("Ném Thuốc Nổ")),
							c("Chân ngươi khai chỗ ngươi sắp tới.").neu(chieu("Đào Ngầm"))),
					List.of(c("[gạch]{ten}[/]. Bớt một."),
							nhom("Không ai quay lại đâu, {ten}. Ta biết."),
							dong("{ten} nằm xuống. Những người kia đang tính đường ra."),
							c("Để đó. Hầm nào cũng có người ở lại."),
							motMinh("Xuống một mình. Nằm lại một mình. Ta hiểu."),
							motMinh("Trên kia chưa ai hay. Rồi sẽ không ai hỏi.")),
					roi(ma),
					List.of(c("{ten} xuống lại. Hiếm người quay lại."),
							c("Lần trước, {so} lượt ngã. Vạch còn đây.").so(TONG_GUC),
							nhom("Vẫn đủ mặt. Ta tưởng các ngươi đã đổ lỗi xong.").neu(CUNG_NHOM)),
					List.of(c("Cuốc mòn. Tay chưa."),
							c("Hầm sắp sập. Ta quen rồi. Ngươi chưa từng."),
							c("Đèn sắp cạn. [nghiêng]Đừng đi vòng ra sau lưng ta.[/]"),
							c("Chưa ai từng đào tới được chỗ ta.")));
			case "pharaoh" -> new Kho(
					List.of(c("Chỗ ngươi vừa đứng, trẫm đã cấm.").neu(chieu("Cát Lún", "Lốc Cát")),
							c("Ngươi ngã đúng nghi thức. Khá lắm."),
							c("Cát từng nuốt cả vương triều. Nó không kén ngươi đâu.").neu(chieu("Cát Lún")),
							c("Sai rồi. Nhưng trẫm chưa từng mong ngươi đúng.")),
					List.of(nhom("{ten} đã vào hàng chầu vĩnh viễn. Bên cạnh còn trống vài chỗ."),
							nhom("Một người đã quỳ hẳn. Những người còn lại học theo đi."),
							dong("Ai để {ten} ngã? Trẫm muốn xem các ngươi [nhấn]chỉ tay[/] vào nhau."),
							nhom("Đỡ {ten} dậy đi. Trẫm thích kẻ quỳ được hai lần.").neu(DO_DUOC),
							motMinh("Một kẻ dám tới gặp trẫm một mình. Cát phủ lên cả rồi."),
							motMinh("Trẫm cấm ngươi dậy. Lần này không ai cãi hộ.")),
					roi(ma),
					List.of(c("{ten} lại tới. Lệnh cấm lần trước vẫn khắc trên cổng.").neu(DA_DANH),
							c("Lần trước cát nuốt {so} lượt người. Nay dâng thêm chăng?").so(TONG_GUC),
							nhom("Trận trước {ten} nằm xuống sớm nhất. Hôm nay ngươi nấp sau ai?").neu(GUC_DAU),
							c("Lần trước trẫm còn {so} phần trăm sinh lực. Ngươi còn cái cớ nào?").so(PHAN_TRAM)),
					List.of(c("Vua không ngã. Chỉ có ngai được dời đi."),
							c("Hạ trẫm rồi, ai còn nhớ ngươi từng đứng ở đây?"),
							c("Đừng nhìn vết nứt trên vương miện. [đậm]Trẫm cấm.[/]"),
							c("Bốn nghìn năm. Trẫm không kết thúc vì vài kẻ vô danh.")));
			case "tuong_quan" -> new Kho(
					List.of(c("Hơi thở ngươi vừa lệch một nhịp. Đòn của mỗ vào đúng chỗ lệch."),
							c("Trống đã báo trước. Tai ngươi để ở đâu?").neu(chieu("Xung Phong")),
							c("Chân ngươi nặng. Đất kể hết cho mỗ rồi.").neu(chieu("Lệnh Xử Trảm")),
							c("Cứ chạy đi. Lửa của mỗ bay theo từng tiếng chân ấy.").neu(chieu("Ném Đầu"))),
					List.of(c("Giáp {ten} chạm đất, trầm và gọn. Mỗ thích tiếng ấy hơn tiếng kiếm."),
							nhom("Cứ tới đỡ {ten}. Hai người chụm lại thở to gấp đôi.").neu(DO_DUOC),
							dong("Có tiếng thở phào khi {ten} ngã. Mỗ nghe được, và sẽ không quên."),
							motMinh("Hết tiếng chân rồi. Cả bãi này chỉ còn gió và mỗ."),
							motMinh("Kêu nữa đi. Cả đêm này chỉ mình mỗ nghe.")),
					roi(ma),
					List.of(c("Mỗ nghe ra {ten} từ ngoài rìa sân. Bước chân vẫn y như cũ.").neu(DA_DANH),
							c("Trận trước có {so} tiếng ngã. Mỗ đếm bằng tai, không sót tiếng nào.").so(TONG_GUC),
							nhom("Trận trước tiếng {ten} tắt sớm nhất. Hôm nay ai chịu đứng cạnh?").neu(GUC_DAU)),
					List.of(c("Giáp mỗ nứt rồi. [nghiêng]Ngươi có nghe ra nó nứt ở đâu không?[/]"),
							c("Đừng giơ khiên muộn như thế. [nghiêng]Mỗ ghét thứ không có tiếng.[/]"),
							c("Mỗ từng nghe tiếng chính mình ngã. Không có lần thứ hai."),
							nhom("Các ngươi thở dốc cả rồi. Mỗ còn chưa cần thở.")));
			case "heo_vuong" -> new Kho(
					List.of(c("Thở gấp thế. Ta nghe rõ từng hơi."),
							nhom("Đau thì cứ kêu. Cả bầy cần biết ai đang yếu."),
							c("Nhanh đấy. [nghiêng]Nhanh như mọi con trước ngươi.[/]"),
							c("Ngươi nhìn mặt ta. Đáng lẽ nên đếm nhịp chân ta cào.").neu(chieu("Húc Điên Cuồng")),
							c("Trúng rồi mà vẫn đứng. Ta bắt đầu thích ngươi.")),
					List.of(nhom("{ten} tách khỏi bầy rồi. Cuộc săn nào cũng bắt đầu như thế."),
							nhom("Để {ten} nằm đó. Kẻ tới đỡ sẽ là con mồi thứ hai.").neu(DO_DUOC),
							dong("Nghe không? Bầy đang im đi. Im là [nhấn]sắp chạy[/]."),
							dong("{ten} ngã, còn các ngươi đứng nhìn nhau. Đẹp lắm."),
							motMinh("Con mồi lẻ mệt nhanh thật. Ta còn chưa kịp chạy hết sức."),
							motMinh("Nằm yên đi. Không có bầy nào quay lại ngửi xem ngươi còn thở.")),
					roi(ma),
					List.of(c("Con mồi tự quay lại. {ten}, ngươi hiểu mình là gì rồi đấy."),
							c("{ten}. Mùi cũ. Nỗi sợ cũng cũ.").neu(DA_GUC),
							nhom("Lần trước bầy này ngã {so} lượt. Ta đếm tiếp nhé.").so(TONG_GUC)),
					List.of(c("Ta chậm lại? Không. Ta đang để ngươi tới gần."),
							c("Kẻ săn bị dồn vào góc vẫn là [đậm]kẻ săn[/]."),
							c("Đừng dẫn ta về phía vách đá. [nghiêng]Ta chẳng sợ gì đâu.[/]"),
							c("Giờ ngươi đuổi, ta lùi. Vui không? Ta dạy ngươi đấy.")));
			case "bang_vuong" -> new Kho(
					List.of(c("Thú vị. Ngươi biết trước mà vẫn không tránh được.").neu(CO_CHIEU),
							c("Tay ngươi cứng lại rồi. Đó là lúc cái lạnh dịu dàng nhất.").neu(chieu("Đóng Băng", "Bão Tuyết")),
							c("Sai lần thứ {so}. Ta bắt đầu thấy quy luật.").so(x -> x.trung >= 4 ? x.trung : 0),
							c("Xin cứ tiếp tục. Ta chưa ghi hết các kiểu sai.")),
					List.of(nhom("{ten} đã thành mẫu hoàn chỉnh. Xin đừng chạm vào."),
							dong("Một ngăn vừa đầy. Quý vị còn lại, xin đứng gần hơn."),
							nhom("Quý vị có cứu {ten} không? [nghiêng]Ta ghi cả lúc do dự.[/]").neu(DO_DUOC),
							c("{ten} ngã đúng như ta đã dự tính. Cảm ơn sự cộng tác."),
							motMinh("Mẫu duy nhất đã xong. Căn phòng yên tĩnh trở lại."),
							motMinh("Không ai mang ngươi ra khỏi đây. Ngăn này vừa cỡ ngươi.")),
					roi(ma),
					List.of(c("Mẫu cũ quay lại. Ta vẫn để trống ngăn của {ten}.").neu(DA_GUC),
							nhom("Ghi chú cũ: ta còn {so} phần trăm. Quý vị gọi đó là gần thắng?").so(PHAN_TRAM)),
					List.of(c("Nhiệt độ đang tăng. [nghiêng]Đây không phải kết quả ta đã viết.[/]"),
							nhom("Quý vị đang phá một bộ sưu tập nghìn năm. Tự hào chứ?"),
							c("Ta chỉ cần thêm một mẫu nữa. Đứng yên một chút."),
							c("Đừng đánh trả quả cầu ấy. Nó... không nằm trong giả thuyết.")));
			case "loi_dieu" -> new Kho(
					List.of(c("Sét không nhanh. Là ngươi chậm.").neu(chieu("Thiên Lôi"))),
					List.of(nhom("Một kẻ trở về với đất. Cũng hợp với hắn."),
							nhom("{ten} nằm xuống rồi. Bạn ngươi còn đang nhìn trời, chưa ai nhìn ngươi."),
							nhom("Cứ tới đỡ đi. Hai con mồi đứng một chỗ, ta chỉ tốn một nhịp.").neu(DO_DUOC),
							nhom("Bớt một tiếng bước chân. Yên tĩnh hơn hẳn."),
							motMinh("Sân chỉ có một con mồi, và nó vừa thôi chạy."),
							motMinh("Không ai ngẩng lên tìm ngươi đâu. Trên này chỉ có ta.")),
					roi(ma),
					List.of(c("{ten} về rồi. Lần trước ngươi gục {so} lần, ta có đếm.").so(SO_GUC),
							c("Ta mới lượn được vài vòng, ngươi đã quay lại chịu tiếp.").neu(NAM_PHUT),
							nhom("Trời vẫn đó, ta vẫn đó. Chỉ có các ngươi là ít người hơn.").neu(IT_HON),
							nhom("Ngươi mang theo bạn mới. Nhớ chỉ cho họ chỗ ngươi từng nằm.").neu(CO_MOI.and(DA_GUC))),
					List.of(c("Ngươi tưởng kéo được cánh ta xuống là chạm được vào bầu trời?"),
							c("Lại gần thêm đi. Con mồi nào cũng dạn lên [nhấn]trước phút cuối[/]."),
							c("Gió đổi chiều thôi. Ta đã thấy gió đổi chiều cả nghìn lần."),
							c("{ten}, ngươi đánh khá. Đáng tiếc ngươi vẫn phải đứng dưới đất.")));
			case "hai_vuong" -> new Kho(
					List.of(c("Đinh ba ấy bản vương ném bằng [nghiêng]tay trái[/].").neu(chieu("Lao Đinh Ba")),
							c("Dòng xoáy đang đưa ngươi đi đúng đường đấy. Cứ thả lỏng.").neu(chieu("Xoáy Nước")),
							c("Bong bóng ở ngay kia. Ngươi lại chọn nín thở cùng bản vương.").neu(chieu("Thuỷ Áp"))),
					List.of(c("{ten} đã chìm. Đáy này sâu, tiếng gọi không lên tới mặt nước."),
							nhom("Một kẻ hết hơi. Những kẻ còn lại đang thở thay phần ai?"),
							nhom("{ten} gọi cứu đấy. Cứ giả vờ không nghe, bản vương hiểu mà.").neu(DO_DUOC),
							c("Đáy biển rộng lắm. Thêm một người cũng chẳng chật."),
							motMinh("Hơi cuối cùng của ngươi vừa nổi lên. Không ai trên ấy nhìn thấy."),
							motMinh("Ngươi xuống một mình. Bản vương đợi một mình. Ngươi [nghiêng]vội hơn[/].")),
					roi(ma),
					List.of(c("{ten} lại xuống. Lần trước ngươi hết hơi {so} lần, bản vương đếm đủ.").so(SO_GUC),
							c("Ngươi vừa lên lấy hơi xong. Bản vương vẫn chưa đổi tư thế.").neu(NAM_PHUT),
							nhom("Có kẻ mới xuống. {ten}, chỉ cho họ chỗ nào hay chìm đi.").neu(CO_MOI)),
					List.of(c("Ngươi thở dốc rồi. Bản vương mới đổi hơi [nghiêng]lần đầu[/]."),
							nhom("Vương miện này nặng hơn cả đội của ngươi cộng lại."),
							c("Cứ ở dưới này với bản vương. Trên kia [nhấn]nước nông[/], chẳng có gì.")));
			case "thach_ve" -> new Kho(
					List.of(c("Nhảy muộn.").neu(chieu("Chấn Địa")),
							c("Đã báo trước. Vẫn trúng.").neu(CO_CHIEU),
							c("Đòn ấy quay về [nhấn]chủ nó[/].").neu(x -> x.phan)),
					List.of(nhom("Bớt một."),
							c("{ten}: hết."),
							nhom("Đừng đỡ. Lãng phí.").neu(DO_DUOC),
							motMinh("Một vật. Đã dọn."),
							motMinh("Sân trống. Như cũ.")),
					roi(ma),
					List.of(c("{ten}. Lần trước gục {so} lần.").so(SO_GUC),
							c("Cùng vật lạ. Cùng [gạch]kết quả[/].").neu(CUNG_NHOM),
							c("Thêm người. Không thêm sức.").neu(DONG_HON),
							c("Quay lại sớm. Vẫn trễ.").neu(NAM_PHUT)),
					List.of(c("Nứt không phải là đổ."),
							c("Tháp đứng từ trước vật lạ."),
							c("Đánh nữa đi. Đá nhớ từng nhát.")));
			case "nuot_sang" -> new Kho(
					List.of(c("Ngươi thua lượt này. Luật ấy ta cố ý không nói."),
							c("Đứng yên khó vậy sao? Đá còn làm được.").neu(chieu("Tiếng Thét Câm")),
							c("Lại bị bắt. Ngươi trốn như thể muốn được tìm thấy.").neu(x -> x.trung >= 2),
							c("Ta ở sau lưng ngươi [nghiêng]lâu rồi[/].").neu(chieu("Nuốt Sáng"))),
					List.of(nhom("{ten} tắt rồi. Ai là ngọn tiếp theo?"),
							nhom("Đừng gọi {ten} nữa. Ván này gọi không ai thưa đâu."),
							nhom("Bạn ngươi bỏ ngươi lại trong tối, {ten}. Chỉ có ta ở lại."),
							nhom("Ít ngọn hơn thì tối nhanh hơn."),
							nhom("Các ngươi vừa mất kẻ ồn nhất. Hay là kẻ [nhấn]tốt nhất[/]?"),
							motMinh("Ngọn cuối cùng tắt rồi. Ta vẫn thấy ngươi."),
							motMinh("Ngươi xuống đây một mình. Không ai biết ngươi tắt ở đâu.")),
					roi(ma),
					List.of(c("{ten} quay lại. Lần trước ngươi tắt {so} lần. Ta còn giữ chỗ.").so(SO_GUC),
							c("Ta đếm {so} nhịp từ lúc ngươi chạy. Ta biết ngươi sẽ về.").neu(NAM_PHUT).so(x -> x.vangGiay),
							nhom("Có người mới. {ten} đã kể cho họ nghe mình thua chưa?").neu(CO_MOI)),
					List.of(c("Thắp nữa đi. Ta chỉ cần nhớ [nhấn]chỗ từng ngọn[/]."),
							c("Ngươi thấy ta chậm lại. Ngươi chưa hỏi vì sao."),
							c("Ngươi thắng ván này thì sao? Bóng tối có cả nghìn ván."),
							c("Đừng để đèn sau lưng. Ta [nghiêng]không nhắc[/] lần thứ hai.")));
			case "diem_vuong" -> new Kho(
					List.of(c("Lửa chỉ hỏi một câu. Ngươi vừa trả lời sai.").neu(chieu("Cột Lửa Địa Ngục")),
							c("Đau là phần nhẹ nhất của bản án."),
							c("Bản toà đã báo trước. Ngươi chọn không nghe.").neu(CO_CHIEU),
							c("Xích không kéo ngươi. [gạch]Tội[/] kéo ngươi.").neu(chieu("Xích Linh Hồn"))),
					List.of(nhom("{ten}: đã thi hành xong. Hồ sơ kế tiếp."),
							nhom("{ten} nhận tội thay cả đội. Có ai định cảm ơn không?"),
							nhom("Đỡ kẻ đã tuyên án là đồng phạm. Cứ tiến lên.").neu(DO_DUOC),
							nhom("Các ngươi vừa mất một nhân chứng. Bản toà không mất gì."),
							motMinh("Án thi hành xong. Phiên này không có ai khiếu nại thay ngươi."),
							motMinh("Bị cáo duy nhất đã ngã. Bản toà không cần nghị án.")),
					roi(ma),
					List.of(c("{ten} tái phạm. Tiền án: {so} lần gục.").so(SO_GUC),
							c("Kháng cáo trong hạn. Bản toà giữ [đậm]nguyên bản án[/].").neu(NAM_PHUT),
							c("Phiên trước đông hơn. Những kẻ vắng mặt khôn hơn ngươi.").neu(IT_HON),
							nhom("{ten} dắt thêm người mới. Hãy khai cho họ biết ngươi thua ra sao.").neu(CO_MOI)),
					List.of(c("Sổ này không có trang nào ghi bản toà [đậm]ngã xuống[/]."),
							c("Ngươi lật được án. Ngươi không lật được luật."),
							c("Cứ đánh đi. Bản toà vẫn đang ghi."),
							c("Bản toà cho ngươi nói quá nhiều. Đó là sơ suất duy nhất.")));
			case "hu_khong" -> new Kho(
					List.of(c("Đây là đoạn ngươi dính đòn. Ta thuộc đoạn này."),
							c("Có một kết cục ngươi né được. Không phải cái này."),
							c("Ngươi rơi lên, rồi rơi xuống. Vậy mà vẫn ngạc nhiên.").neu(chieu("Đảo Trọng Lực")),
							c("Vết rách ấy mở ra trước khi ngươi bước tới.").neu(chieu("Xé Không Gian"))),
					List.of(c("{ten} gục ở đây. Đúng chỗ ta nhớ."),
							nhom("Có một kết cục các ngươi cứu được {ten}. Các ngươi [nhấn]không chọn[/] nó."),
							c("Ta tiếc cho {ten}. Câu này ta đã nói rất nhiều lần."),
							nhom("Bớt một nhánh. Câu chuyện gọn lại."),
							motMinh("Trang này chỉ có một cái tên. Ta vừa lật qua."),
							motMinh("Không có nhánh nào ai đó tới kịp. Ta đã tìm thử.")),
					roi(ma),
					List.of(c("{ten} trở lại. Lần trước ngươi gục {so} lần, ta đọc đủ từng trang.").so(SO_GUC),
							c("Ngươi rời đi rồi quay lại. Với ta, đó là [chuyển]cùng một khắc[/].").neu(NAM_PHUT),
							nhom("Các ngươi mang kế hoạch mới vào một kết cục cũ."),
							nhom("Có người mới. Ta chưa thấy mặt, nhưng đã thấy kẻ ấy gục.").neu(CO_MOI)),
					List.of(c("Nhánh này... ta [nhiễu]chưa đọc[/]. Không sao, ta đọc nhanh lắm."),
							c("Ngươi tưởng đây là nhánh mới. Ta đã đi qua nó rồi."),
							c("Ta đã thua ở một chỗ nào đó. Không thể là ở đây."),
							c("Đến gần đi. Cái vòng dưới chân ngươi cũng là [nhấn]của ta[/].")));
			default -> throw new IllegalStateException("thieu loi cho boss " + ma);
		};
	}

	private LoiMoi() {}
}
