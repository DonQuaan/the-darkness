package dqboss;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Lời thoại boss: câu kèm điều kiện số người, chữ nhấn đánh dấu kiểu [kiểu]chữ[/]. */
final class LoiBoss {
	/**
	 * Câu chỉ được nói khi số người trong sân nằm từ {@code tu} tới {@code den}. {@code neu}: điều kiện thêm; {@code so}: số điền vào {so}
	 * (0 = chưa có số thật, câu không được nói). Hai phần sau chỉ dùng cho câu đi qua bộ xếp.
	 */
	record Cau(String chu, int tu, int den, @Nullable Predicate<XepLoi.Ca> neu, @Nullable ToIntFunction<XepLoi.Ca> so) {
		Cau(String chu, int tu, int den) {
			this(chu, tu, den, null, null);
		}

		Cau neu(Predicate<XepLoi.Ca> dk) {
			return new Cau(chu, tu, den, dk, so);
		}

		Cau so(ToIntFunction<XepLoi.Ca> f) {
			return new Cau(chu, tu, den, neu, f);
		}

		boolean hop(int nguoi) {
			return nguoi >= tu && nguoi <= den;
		}
	}

	/** Phần chat và phần chữ lớn giữa màn hình (null nếu câu không có). */
	record Dung(MutableComponent chat, @Nullable Component tieuDe) {}

	private static final Pattern NHAN = Pattern.compile("\\[(tiêu-đề|nghiêng|chuyển|đậm|nhấn|nhiễu|gạch)](.*?)\\[/]");

	static Cau c(String chu) {
		return new Cau(chu, 0, Integer.MAX_VALUE);
	}

	/** Cần từ 2 người. */
	static Cau nhom(String chu) {
		return new Cau(chu, 2, Integer.MAX_VALUE);
	}

	/** Cần từ 3 người. */
	static Cau dong(String chu) {
		return new Cau(chu, 3, Integer.MAX_VALUE);
	}

	/** Chỉ khi đánh một mình. */
	static Cau motMinh(String chu) {
		return new Cau(chu, 0, 1);
	}

	static List<Cau> hop(List<Cau> kho, int nguoi) {
		List<Cau> ra = new ArrayList<>();
		for (Cau x : kho) if (x.hop(nguoi)) ra.add(x);
		return ra;
	}

	/** Câu này có đúng sự thật và điền đủ chỗ trống không (số người đã lọc bằng hop). */
	static boolean dung(Cau x, int nguoi, XepLoi.Ca ca) {
		if (x.den() <= 1 && ca.nguoiTung > 1) return false; // đồng đội vừa gục hay vừa bỏ đi thì không phải "đánh một mình"
		if (x.neu() != null && !x.neu().test(ca)) return false;
		if (x.chu().contains("{ten}") && ca.ten == null) return false;
		return !x.chu().contains("{so}") || x.so() != null && x.so().applyAsInt(ca) > 0;
	}

	/** Điền {ten}, {so} cho câu đã qua dung(). */
	static String dien(Cau x, XepLoi.Ca ca) {
		String s = x.chu();
		if (x.so() != null) s = s.replace("{so}", Integer.toString(x.so().applyAsInt(ca)));
		return ca.ten == null ? s : s.replace("{ten}", ca.ten);
	}

	static Dung dung(String chu, int mauLoi, int mauNhan) {
		MutableComponent chat = Component.empty().withStyle(x -> x.withColor(mauLoi).withBold(false));
		Component tieuDe = null;
		String chuLon = "";
		Matcher m = NHAN.matcher(chu);
		int tu = 0;
		while (m.find()) {
			them(chat, chu.substring(tu, m.start()));
			tu = m.end();
			String kieu = m.group(1);
			String trong = m.group(2);
			switch (kieu) {
				case "tiêu-đề" -> {
					chuLon = trong;
					tieuDe = Component.literal(trong).withStyle(x -> x.withColor(mauLoi));
					if (tu < chu.length() && chu.charAt(tu) == ' ') tu++; // bỏ khoảng trắng thừa sau câu đã tách ra
				}
				case "nghiêng" -> chat.append(Component.literal(trong).withStyle(x -> x.withItalic(true)));
				case "đậm" -> chat.append(Component.literal(trong).withStyle(x -> x.withBold(true)));
				case "gạch" -> chat.append(Component.literal(trong).withStyle(x -> x.withUnderlined(true)));
				case "chuyển" -> {
					int[] cp = trong.codePoints().toArray();
					for (int i = 0; i < cp.length; i++) {
						int mau = pha(mauLoi, mauNhan, cp.length < 2 ? 1 : (float) i / (cp.length - 1));
						chat.append(Component.literal(Character.toString(cp[i])).withStyle(x -> x.withColor(mau)));
					}
				}
				// "nhiễu": khung chat không lộ dần được chữ loạn, nên chỉ đổi màu cho vẫn đọc được
				default -> chat.append(Component.literal(trong).withStyle(x -> x.withColor(mauNhan)));
			}
		}
		them(chat, chu.substring(tu));
		// câu chỉ có phần chữ lớn thì khung chat vẫn giữ nguyên câu
		if (chat.getString().isBlank()) them(chat, chuLon);
		return new Dung(chat, tieuDe);
	}

	private static void them(MutableComponent c, String s) {
		if (!s.isEmpty()) c.append(Component.literal(s));
	}

	private static int pha(int a, int b, float t) {
		int ra = 0;
		for (int dich = 0; dich <= 16; dich += 8) {
			int x = a >> dich & 0xFF;
			int y = b >> dich & 0xFF;
			ra |= Math.round(x + (y - x) * t) << dich;
		}
		return ra;
	}

	/** Câu khinh kẻ bỏ chạy, nói khi boss đặt lại (tài liệu giọng boss, nhóm "Cả nhóm rời sân"). */
	static List<Cau> boChay(String ma) {
		return switch (ma) {
			case "moc_tinh" -> List.of(c("Về đi. Cỏ dại sẽ lại mọc, và ta vẫn ở đây để nhổ."), nhom("Chạy khéo lắm. Kẻ chạy trước có ngoái lại nhìn bạn mình không?"), c("Ta khép vết thương rồi. Công sức của ngươi thành [nghiêng]phân bón[/] cả."));
			case "tho_mo" -> List.of(c("Đèn ngươi bỏ lại, ta tắt."), c("Hầm chống lại xong. Làm lại từ đầu."));
			case "pharaoh" -> List.of(c("Trẫm cấm quay lưng về phía ngai. Tội ấy trẫm đã khắc."), c("Ra khỏi sa mạc của trẫm cần nhiều hơn hai cái chân."), c("Ngai đã lau sạch. Vết ngươi để lại không còn gì."));
			case "tuong_quan" -> List.of(c("Tiếng chân xa dần, rối và gấp. Mỗ nhớ từng nhịp một."), c("Mỗ không đuổi. Đêm lặng, ngươi dừng ở đâu mỗ cũng nghe ra."), c("Giáp đã liền, trống đã căng lại. Tiếng chân ngươi, mỗ vẫn giữ."));
			case "heo_vuong" -> List.of(c("Chạy hết rồi. Mùi sợ ở lại, nồng lắm."), c("Cứ chạy. Ta không đuổi con mồi đã thuộc đường quay lại."), c("Vết thương khép rồi. Ngươi phí cả một cuộc săn."));
			case "bang_vuong" -> List.of(nhom("Quý vị rời phòng giữa chừng. Ta ghi là không đạt."), c("Hơi ấm đi hết rồi. Căn phòng lại hoàn hảo."), c("Vết nứt ta đã hàn. Số liệu về ngươi, ta giữ lại."));
			case "loi_dieu" -> List.of(nhom("Cả đàn tan rồi. Ta còn chưa dùng hết một cánh."), c("Chạy đi. Con mồi chạy mới là con mồi đáng xem."), nhom("Các ngươi bỏ đi khi trời còn giông. Trời nhớ dai lắm."));
			case "hai_vuong" -> List.of(c("Cửa biển vẫn mở. Bản vương chưa từng phải đuổi theo ai."), nhom("Các ngươi lên lấy hơi gấp quá. Bản vương còn chưa đổi nhịp thở."), c("Nước sẽ xoá dấu ngươi nhanh thôi. Bản vương đợi hơi kế tiếp."));
			case "thach_ve" -> List.of(c("Cửa đóng. Đúng như tính."), c("Vật thừa tự dọn."), c("Tháp còn. Vật lạ hết."));
			case "nuot_sang" -> List.of(c("Bỏ giữa ván là thua. Ta tính phần thua ấy cho ngươi."), nhom("Đi hết rồi. Chỗ của các ngươi, ta giữ lại trong tối."), nhom("Các ngươi chạy về phía sáng. Sáng rồi cũng [nghiêng]hết[/] thôi."));
			case "diem_vuong" -> List.of(c("Bỏ trốn khỏi phiên. Bản toà xử vắng mặt cũng được."), c("Vắng mặt tức là nhận tội. Khép hồ sơ."), nhom("Các ngươi chạy khỏi phiên toà. Không ai chạy khỏi [gạch]bản án[/]."));
			case "hu_khong" -> List.of(nhom("Ta đã thấy các ngươi chạy. Trước cả khi các ngươi tới."), c("Ngươi rời đi. Kết cục [chuyển]ở lại[/]."), c("Chạy cũng là một nhánh. Nhánh ngắn nhất."));
			default -> List.of();
		};
	}

	private LoiBoss() {}
}
