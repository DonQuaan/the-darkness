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

/**
 * Câu cho các thời điểm sau công tắc boss15.loi, nguyên văn từ tài liệu giọng 12 boss cũ. Câu đánh hụt và câu cần dữ liệu chưa đo được
 * (thói quen, chiêu đã hạ ai lần trước...) không nạp.
 */
final class LoiMoi {
	/** Năm thời điểm: dính đòn, có người gục, cả nhóm rời sân, quay lại, sắp thua. */
	record Kho(List<LoiBoss.Cau> dinh, List<LoiBoss.Cau> guc, List<LoiBoss.Cau> roi, List<LoiBoss.Cau> ve, List<LoiBoss.Cau> thua) {}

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

	static Kho cua(LoaiBoss l) {
		return KHO.get(l.ma);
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
