package dqduan;

import dqchung.CongTac;
import dqchung.SoDo;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Thanh Xây: khánh thành công trình (hai góc và một cái tên), bạn tới tận nơi bấm Đã ghé xem thì tính. */
final class Xay {
	private static final int CANH_IT = 3, CANH_NHIEU = 128;

	private static final class Nhap {
		String chieu = "";
		BlockPos batDau = BlockPos.ZERO;
		@Nullable BlockPos goc1, goc2;
	}

	private static final Map<UUID, Nhap> NHAP = new HashMap<>();

	private Xay() {}

	static void quen() {
		NHAP.clear();
	}

	static void roi(UUID u) {
		NHAP.remove(u);
	}

	private static boolean tat(ServerPlayer p) {
		if (CongTac.bat("g2")) return false;
		DqDuan.bao(p, "Bảng Dự Án đang tắt.", ChatFormatting.GRAY);
		return true;
	}

	/** "/dq khanhthanh [goc1|goc2|thoi]"; không có tham số là bắt đầu, người chơi phải đang đứng trong công trình. */
	static void lenh(ServerPlayer p, String[] a) {
		if (tat(p)) return;
		String viec = a.length == 0 ? "" : a[0];
		Nhap n = NHAP.get(p.getUUID());
		if (viec.equals("thoi")) {
			NHAP.remove(p.getUUID());
			DqDuan.bao(p, "Thôi khánh thành.", ChatFormatting.GRAY);
			return;
		}
		if (viec.isEmpty() || n == null) {
			n = new Nhap();
			n.chieu = So.chieu(p.level());
			n.batDau = p.blockPosition();
			NHAP.put(p.getUUID(), n);
			p.sendSystemMessage(DqDuan.hien("Khánh thành (bạn phải đang đứng trong công trình): đi tới một góc rồi bấm", ChatFormatting.YELLOW)
				.append(DqDuan.nut("Đặt góc 1", "/dq khanhthanh goc1")).append(DqDuan.nut("Thôi", "/dq khanhthanh thoi")));
			return;
		}
		if (!n.chieu.equals(So.chieu(p.level()))) {
			NHAP.remove(p.getUUID());
			DqDuan.bao(p, "Bạn đã sang thế giới khác. Làm lại từ đầu nhé.", ChatFormatting.GRAY);
			return;
		}
		if (viec.equals("goc1")) {
			n.goc1 = p.blockPosition();
			n.goc2 = null;
			p.sendSystemMessage(DqDuan.hien("Đã đặt góc 1. Đi tới góc chéo bên kia rồi bấm", ChatFormatting.YELLOW)
				.append(DqDuan.nut("Đặt góc 2", "/dq khanhthanh goc2")));
		} else if (viec.equals("goc2") && n.goc1 != null) {
			int[] h = hop(n.goc1, p.blockPosition());
			String loi = loiHop(h, n.batDau, n.chieu);
			if (loi != null) {
				DqDuan.bao(p, loi, ChatFormatting.GRAY);
				return;
			}
			n.goc2 = p.blockPosition();
			p.sendSystemMessage(DqDuan.hien("Đã đặt góc 2. Giờ đặt tên: bấm", ChatFormatting.YELLOW)
				.append(Component.literal(" [Đặt tên]").withStyle(x -> x.withColor(ChatFormatting.AQUA).withInsertion("qt:hien").withClickEvent(new ClickEvent.SuggestCommand("/dq ten "))))
				.append(DqDuan.hien(" rồi gõ tên và bấm Enter.", ChatFormatting.YELLOW)));
		} else {
			p.sendSystemMessage(DqDuan.hien("Đặt góc 1 trước nhé", ChatFormatting.GRAY).append(DqDuan.nut("Đặt góc 1", "/dq khanhthanh goc1")));
		}
	}

	/** Hộp từ hai góc, nới xuống 2 và lên 8 khối cho phần mái và móng. */
	static int[] hop(BlockPos a, BlockPos b) {
		return new int[] {Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()) - 2, Math.min(a.getZ(), b.getZ()),
			Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()) + 8, Math.max(a.getZ(), b.getZ())};
	}

	private static @Nullable String loiHop(int[] h, BlockPos batDau, String chieu) {
		int dx = h[3] - h[0] + 1, dz = h[5] - h[2] + 1;
		if (dx < CANH_IT || dz < CANH_IT) return "Công trình nhỏ quá: mỗi cạnh ít nhất " + CANH_IT + " khối. Hai góc phải chéo nhau.";
		if (dx > CANH_NHIEU || dz > CANH_NHIEU || h[4] - h[1] > CANH_NHIEU) return "Công trình to quá: mỗi cạnh nhiều nhất " + CANH_NHIEU + " khối.";
		if (!trong(h, batDau.getX(), batDau.getY(), batDau.getZ(), 2)) return "Lúc bấm Khánh thành bạn phải đứng trong công trình. Làm lại nhé.";
		return daKhanhThanh(h, chieu);
	}

	/** Câu báo nếu hộp này chồng lên một công trình đã xong. Phải kiểm lại ở mỗi bước: đơn đang chờ có thể trùng nhau. */
	private static @Nullable String daKhanhThanh(int[] h, String chieu) {
		for (So.Xay x : So.d.xay) {
			if (x.xong && x.chieu.equals(chieu) && h[0] <= x.hop[3] && h[3] >= x.hop[0] && h[2] <= x.hop[5] && h[5] >= x.hop[2]) return "Chỗ này đã khánh thành rồi («" + x.ten + "»).";
		}
		return null;
	}

	static boolean trong(int[] h, double x, double y, double z, int le) {
		return x >= h[0] - le && x <= h[3] + 1 + le && z >= h[2] - le && z <= h[5] + 1 + le && y >= h[1] - 8 && y <= h[4] + 8;
	}

	private static String chuTen(String[] a) {
		return String.join(" ", a).replace("§", "").replaceAll("\\p{Cntrl}", "").strip();
	}

	/** "/dq ten <tên>": xong hai góc thì công trình vào danh sách chờ ghé xem. */
	static void ten(ServerPlayer p, String[] a) {
		if (tat(p)) return;
		Nhap n = NHAP.get(p.getUUID());
		if (n == null || n.goc1 == null || n.goc2 == null) {
			DqDuan.bao(p, "Chưa chọn xong hai góc. Đứng trong công trình, mở Bảng rồi bấm Khánh thành.", ChatFormatting.GRAY);
			return;
		}
		String ten = chuTen(a);
		if (ten.length() < 2 || ten.length() > 32) {
			DqDuan.bao(p, "Tên dài từ 2 tới 32 chữ nhé.", ChatFormatting.GRAY);
			return;
		}
		String trung = daKhanhThanh(hop(n.goc1, n.goc2), n.chieu); // bạn khác có thể vừa khánh thành xong chỗ này
		if (trung != null) {
			NHAP.remove(p.getUUID());
			DqDuan.bao(p, trung, ChatFormatting.GRAY);
			return;
		}
		String u = p.getUUID().toString();
		So.d.xay.removeIf(x -> !x.xong && x.chu.equals(u)); // mỗi người một công trình đang chờ
		So.Xay x = new So.Xay();
		x.id = So.d.xay.stream().mapToInt(y -> y.id).max().orElse(0) + 1;
		x.ten = ten;
		x.chieu = n.chieu;
		x.hop = hop(n.goc1, n.goc2);
		x.chu = u;
		So.d.xay.add(x);
		So.d.ten.put(u, p.getGameProfile().name());
		NHAP.remove(p.getUUID());
		So.luu();
		DqDuan.noi(DqDuan.hien(p.getGameProfile().name() + " khánh thành «" + ten + "» ở " + (x.hop[0] + x.hop[3]) / 2 + ", " + (x.hop[2] + x.hop[5]) / 2
			+ ". Tới tận nơi rồi bấm", ChatFormatting.GOLD).append(DqDuan.nut("Đã ghé xem", "/dq ghe " + x.id)));
		Bang.doiChu();
	}

	/** Nhóm dưới 4 người thì một bạn ghé là đủ. */
	static int canGhe() {
		int online = DqDuan.may == null ? 0 : DqDuan.may.getPlayerList().getPlayers().size();
		int nhom = Math.max(So.soNguoiHoatDong(), online);
		if (nhom < 2) nhom = So.d.n; // chưa đủ số đo
		return nhom < 4 ? 1 : 2;
	}

	static So.@Nullable Xay cua(int id) {
		return So.d.xay.stream().filter(x -> x.id == id).findFirst().orElse(null);
	}

	/** Người này đang đứng đủ gần để bấm Đã ghé xem. */
	static boolean dungCho(ServerPlayer p, So.Xay x) {
		return x.chieu.equals(So.chieu(p.level())) && trong(x.hop, p.getX(), p.getY(), p.getZ(), 3);
	}

	static void ghe(ServerPlayer p, String[] a) {
		if (tat(p)) return;
		So.Xay x;
		try {
			x = a.length == 1 ? cua(Integer.parseInt(a[0])) : null;
		} catch (NumberFormatException e) {
			x = null;
		}
		String u = p.getUUID().toString();
		String trung = x == null || x.xong ? null : daKhanhThanh(x.hop, x.chieu);
		if (trung != null) { // cùng một chỗ đã được tính qua đơn khác: bỏ đơn này
			So.d.xay.remove(x);
			So.luu();
			Bang.doiChu();
			DqDuan.bao(p, trung, ChatFormatting.GRAY);
			return;
		}
		String loi = x == null ? "Không thấy công trình này." : x.xong ? "Công trình này đã khánh thành xong."
			: x.chu.equals(u) ? "Của bạn mà. Nhờ một bạn khác tới xem nhé." : x.ghe.contains(u) ? "Bạn đã ghé xem rồi."
			: !dungCho(p, x) ? "Bạn chưa tới nơi. Tới tận công trình rồi bấm lại." : null;
		if (loi != null) {
			DqDuan.bao(p, loi, ChatFormatting.GRAY);
			return;
		}
		x.ghe.add(u);
		So.d.ten.put(u, p.getGameProfile().name());
		int can = canGhe();
		if (x.ghe.size() < can) {
			So.luu();
			DqDuan.noi(p.getGameProfile().name() + " đã ghé xem «" + x.ten + "». Cần thêm " + (can - x.ghe.size()) + " bạn nữa.", ChatFormatting.GREEN);
			return;
		}
		x.xong = true;
		So.d.xayDem++;
		SoDo.ghi("khanhThanh", p.getUUID(), Map.of("id", x.id));
		So.ghiNhatKy("Khánh thành «" + x.ten + "» của " + So.ten(x.chu) + ".");
		DqDuan.noi("★ «" + x.ten + "» đã khánh thành và có tên trên bản đồ! Thanh Xây: " + Math.min(So.d.xayDem, So.mucXay()) + "/" + So.mucXay() + ".", ChatFormatting.GOLD);
		So.kiemDay();
		So.luu();
		Bang.doiChu();
	}

	/** "/dq tenkyquan <tên>": đang ở Kỳ Quan thì cả nhóm đặt tên được. */
	static void tenKyQuan(ServerPlayer p, String[] a) {
		if (tat(p)) return;
		String ten = chuTen(a);
		if (So.d.chuong <= 3) DqDuan.bao(p, "Chưa tới lúc đặt tên Kỳ Quan.", ChatFormatting.GRAY);
		else if (ten.length() < 2 || ten.length() > 32) DqDuan.bao(p, "Gõ /dq tenkyquan <tên>, tên dài từ 2 tới 32 chữ.", ChatFormatting.GRAY);
		else {
			So.d.tenKyQuan = ten;
			So.luu();
			DqDuan.noi(p.getGameProfile().name() + " đặt tên Kỳ Quan: «" + ten + "».", ChatFormatting.GOLD);
			Bang.doiChu();
		}
	}
}
