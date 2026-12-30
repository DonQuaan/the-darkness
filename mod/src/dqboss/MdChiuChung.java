package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chịu chung: một vòng trắng cách boss 6 khối, trên đầu vòng đếm số người đứng trong ("1/2"). Đủ người thì đòn chia đều cho người trong vòng,
 * thiếu thì cả sân ăn trọn. Né bằng cách tụm vào vòng, ngược với mọi vòng màu khác. Một mình thì có cột đá đứng sẵn làm người thứ hai.
 */
final class MdChiuChung implements MoDun {
	private static final double CACH_BOSS = 6;
	/** Trắng là chỗ nên đứng (như vòng yên của vành khuyên), xanh là đã đủ người. */
	private static final int TRANG = 0xFFFFFF, XANH = 0x7CFC8A;
	/** Người ở xa thì báo lâu thêm cho kịp chạy tới, nhưng không quá 8 giây: đủ cho người bắn cung ở rìa sân 48 khối. */
	private static final int BAO_DAI_NHAT = 160;
	private static final double TOC_CHAY = 0.25;
	private static final int PHAN_XA = 20;
	/** Vào sân muộn hơn chừng này tick trước lúc nổ thì chưa kịp đọc vòng, không phạt. */
	private static final int KIP_NHIN = 24;
	/** Dòng chữ trên thanh đồ tắt sau 3 giây, báo dài thì nhắc lại cho người còn ở ngoài. */
	private static final int NHAC = 40;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		return new Luot(t, l, bao);
	}

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final double r;
		private final int nguoi;
		private int bao;
		private Vec3 c = Vec3.ZERO;
		/** Số người của trận tính cho chiêu này: chỉ giảm, để người vào sau không làm vòng đang đủ hoá thiếu. */
		private int dong;
		private int dem = -1, can;
		private String chuBang = "";
		private final Map<UUID, Integer> thay = new HashMap<>();
		private final List<Entity> vat = new ArrayList<>();
		private @Nullable Entity bang;
		private boolean coCot;

		Luot(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			r = l.p.so("ban_kinh");
			nguoi = l.p.nguyen("nguoi");
		}

		@Override
		public boolean tick(int i) {
			if (t.gan.isEmpty()) {
				dut();
				return false;
			}
			if (i == 0) mo();
			ghiThay(thay, t.gan.stream().map(ServerPlayer::getUUID).toList(), i);
			dong = Math.min(dong, t.gan.size());
			if (cot(dong) && !coCot) dungCot(i);
			List<ServerPlayer> trong = trongVong();
			if (i < bao) {
				if (i % 4 == 0 || i >= bao - 4) veBang(i, trong.size());
				if (i % 4 == 0) {
					boolean du = du(can, trong.size(), coCot);
					Ve.vong(t.w, Ve.bui(du ? XANH : TRANG, 1.6), c, r);
					Ve.vong(t.w, Ve.bui(l.rgb, 1.3), c, r + 5 * (1 - (double) i / bao)); // vành màu khép vào mép vòng: tới nơi là nổ
				}
				if (i % 8 == 0) Ve.duong(t.w, Ve.bui(TRANG, 1.4), c.add(0, 4.5, 0), c.add(0, 11, 0), 0.7); // cột sáng để thấy vòng từ xa
				if (i > 0 && i % NHAC == 0 && bao - i >= PHAN_XA) for (ServerPlayer p : t.gan) if (!trong.contains(p)) nhac(p);
				if (i % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.0 * i / bao);
				return true;
			}
			no(trong);
			return false;
		}

		private void mo() {
			dong = t.gan.size();
			c = chonCho(t, r);
			double[] xa = t.gan.stream().mapToDouble(p -> Math.max(0, p.position().subtract(c).horizontalDistance() - r)).toArray();
			bao = Mau.bao(t, baoDu(bao, xaCan(xa, canNguoi(nguoi, dong))));
			for (int k = 0; k < 2; k++) { // hai ô vuông lệch 45 độ thành hình tròn, giữ lại để gỡ ngay khi chiêu bị cắt
				double canh = r * 1.55;
				Vec3 h = Vec3.directionFromRotation(0, 45 * k);
				vat.add(t.vatBao(Ve.dai(t.w, c.subtract(h.scale(canh / 2)).add(0, 0.015 * k, 0), 45 * k, canh, canh, TRANG), bao + 2));
			}
			t.gan.forEach(this::nhac);
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 2, 1.2);
		}

		private void nhac(ServerPlayer p) {
			Chu.nhanh(p, cot(dong) ? "Bước vào vòng trắng, cột đá chịu đòn cùng bạn!" : "Tụm vào vòng trắng, đủ " + can(nguoi, dong) + " người mới chia được đòn!", ChatFormatting.YELLOW);
		}

		private void dungCot(int i) {
			coCot = true;
			Vec3 o = Mau.nen(t, c.add(Mau.huong(c, t.boss.position()).scale(r * 0.55)));
			for (int k = 0; k < 3; k++) vat.add(t.vatBao(Ve.khoi(t.w, k == 2 ? "chiseled_stone_bricks" : "stone_bricks", o.add(0, 0.8 * k, 0), 0.8), bao - i + 2));
			Ve.vo(t.w, o, Blocks.STONE, 1.2, 0.7);
		}

		private List<ServerPlayer> trongVong() {
			boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
			List<ServerPlayer> ra = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (t.trongTran(p) && trong(p.getX() - c.x, p.getY() - c.y, p.getZ() - c.z, r, boi)) ra.add(p);
			return ra;
		}

		/** Thay bảng số chỉ khi chữ đổi. So cả chữ vì cột đá mọc lên giữa chừng làm bảng đổi dù số người thật vẫn thế. */
		private void veBang(int i, int moi) {
			can = can(nguoi, dong);
			String chu = bangSo(tong(moi, coCot), can);
			if (bang != null && chu.equals(chuBang)) return;
			chuBang = chu;
			if (dem >= 0 && moi != dem) Ve.am(t.w, c, moi > dem ? SoundEvents.NOTE_BLOCK_CHIME : SoundEvents.NOTE_BLOCK_BASS, 1.4, moi > dem ? 1.4 : 0.7);
			dem = moi;
			if (bang != null) t.boVat(bang);
			bang = t.vatBao(Ve.tao(t.w, EntityTypes.TEXT_DISPLAY, chu, c.add(0, 3.2, 0), 0), bao - i + 2);
		}

		private void no(List<ServerPlayer> trong) {
			can = can(nguoi, dong);
			boolean du = du(can, trong.size(), coCot);
			dut();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, l.he.tieng(), 1.6, du ? 1.1 : 0.6);
			Ve.hat(t.w, l.he.hat(), c.add(0, 0.5, 0), (int) (r * 14), r * 0.4, 0.5, r * 0.4, 0.05);
			if (coCot) Ve.vo(t.w, c, Blocks.STONE, 1.4, 0.8);
			if (!du) for (double x = r + 3; x <= r + 18; x += 3) Ve.vong(t.w, l.he.hat(), c, x);
			String loi = du ? "Đòn đã chia đều cho người trong vòng." : coCot ? "Vòng không có ai, bạn ăn trọn đòn!" : "Vòng thiếu người (" + tong(trong.size(), false) + "/" + can + "), cả sân ăn trọn đòn!";
			for (ServerPlayer p : List.copyOf(t.gan)) { // chép ra: người bị hạ rời danh sách ngay giữa chừng
				boolean o = trong.contains(p);
				if (!o && !kip(thay.getOrDefault(p.getUUID(), bao), bao)) continue;
				double nhan = nhan(can, trong.size(), coCot, o);
				if (!du || o) Chu.nhanh(p, loi, du ? ChatFormatting.GREEN : ChatFormatting.RED);
				if (nhan > 0) l.trung(t, p, nhan);
			}
		}

		@Override
		public void dut() {
			vat.forEach(t::boVat);
			vat.clear();
			if (bang != null) t.boVat(bang);
			bang = null;
		}
	}

	// ---------- Chỗ đặt vòng ----------
	/** Cách boss 6 khối về phía cả nhóm; vướng tường, vực hay mép sân thì xoay dần sang hai bên, chuộng chỗ không bị tường ngăn với boss. */
	private static Vec3 chonCho(Tran t, double r) {
		Vec3 b = t.boss.position();
		Vec3 giua = Vec3.ZERO;
		for (ServerPlayer p : t.gan) giua = giua.add(p.position().scale(1.0 / t.gan.size()));
		Vec3 h = Mau.huong(b, giua);
		ServerPlayer moc = t.muc != null ? t.muc : t.gan.getFirst();
		double y = t.loai.kieu == LoaiBoss.Kieu.BO ? b.y : moc.getY(); // boss bay, bơi thì vòng nằm ngang tầm người
		Vec3 nhat = null;
		int diem = 1; // ít nhất hai chỗ đứng được
		for (int k = 0; k < 12 && diem < DIEM_DU; k++) {
			Vec3 x = Mau.xoayNgang(h, goc(k)).scale(CACH_BOSS);
			Vec3 c = Mau.nen(t, new Vec3(b.x + x.x, y, b.z + x.z));
			if (Math.hypot(c.x - t.nha.x, c.z - t.nha.z) > t.banKinh() - r || !duocDung(t, c)) continue;
			int n = 1;
			for (int q = 0; q < 4; q++) if (duocDung(t, Mau.nen(t, c.add(Mau.xoayNgang(h, 90 * q).scale(r * 0.6))))) n++;
			int d = diem(n, thoang(t, b, c));
			if (d > diem) {
				diem = d;
				nhat = c;
			}
		}
		if (nhat != null) return nhat;
		// quanh boss không đâu đứng được: chỗ người bị nhắm, rồi chỗ người khác, rồi chân boss. Người đang bay thì dưới chân không có sàn, vòng sẽ treo giữa trời
		List<Vec3> cho = new ArrayList<>(List.of(moc.position()));
		for (ServerPlayer p : t.gan) cho.add(p.position());
		cho.add(b);
		for (Vec3 x : cho) if (duocDung(t, Mau.nen(t, x))) return Mau.nen(t, x);
		return Mau.nen(t, moc.position());
	}

	/** Boss nhìn thấy chỗ đó. c đã nạp chunk (duocDung hỏi rồi) và chỉ cách boss vài khối. */
	private static boolean thoang(Tran t, Vec3 b, Vec3 c) {
		return t.w.clip(new ClipContext(b.add(0, 1.5, 0), c.add(0, 1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss)).getType() == HitResult.Type.MISS;
	}

	private static boolean duocDung(Tran t, Vec3 c) {
		return t.loai.kieu == LoaiBoss.Kieu.BOI ? Ve.nuoc(t.w, c) && Ve.nuoc(t.w, c.add(0, 1, 0)) : Ve.dungDuoc(t.w, c);
	}

	// ---------- Phần tính ----------
	private static final int DIEM_DU = 10;

	/** Điểm một chỗ đặt vòng: n là số điểm đứng được (1 tới 5). Chỗ khuất sau tường luôn thua chỗ thoáng, nhưng vẫn hơn không có chỗ nào. */
	static int diem(int n, boolean thoang) {
		return n < 2 ? 0 : thoang ? n + 5 : n;
	}

	/** Ghi lúc từng người bắt đầu thấy vòng. Ai rời trận (gục, hồi sinh) rồi quay lại thì tính lại từ đầu. */
	static void ghiThay(Map<UUID, Integer> thay, Collection<UUID> co, int i) {
		thay.keySet().retainAll(co);
		for (UUID u : co) thay.putIfAbsent(u, i);
	}

	/** Góc thử thứ k: 0, 30, -30, 60, -60... tới 180. */
	static double goc(int k) {
		return (k % 2 == 0 ? -1 : 1) * 30.0 * ((k + 1) / 2);
	}

	/** Đứng trong vòng: rộng tay 0,4 khối cho người chơi ở mép; nhảy tại chỗ vẫn tính. Dưới nước là hình cầu quanh giữa thân. */
	static boolean trong(double dx, double dy, double dz, double r, boolean boi) {
		if (boi) return Math.sqrt(dx * dx + (dy + 0.9) * (dy + 0.9) + dz * dz) < r + 0.6;
		return Math.hypot(dx, dz) < r + 0.4 && dy > -2.5 && dy < 3.6;
	}

	/** Trận một người thì có cột đá đứng cùng. */
	static boolean cot(int dong) {
		return dong <= 1;
	}

	/** Số cần hiện trên vòng, tính cả cột đá: một mình là 2 (bạn và cột). */
	static int can(int nguoi, int dong) {
		return cot(dong) ? 2 : Math.min(nguoi, dong);
	}

	/** Số người thật phải bước vào. */
	static int canNguoi(int nguoi, int dong) {
		return can(nguoi, dong) - (cot(dong) ? 1 : 0);
	}

	static int tong(int trong, boolean coCot) {
		return trong + (coCot ? 1 : 0);
	}

	/** Cột đá không bao giờ đủ một mình: phải có người thật trong vòng. */
	static boolean du(int can, int trong, boolean coCot) {
		return trong > 0 && tong(trong, coCot) >= can;
	}

	/** Phần sát thương một người phải chịu; o: người đó có đứng trong vòng không. */
	static double nhan(int can, int trong, boolean coCot, boolean o) {
		if (!du(can, trong, coCot)) return 1;
		return o ? 1.0 / tong(trong, coCot) : 0;
	}

	static boolean kip(int lucThay, int bao) {
		return bao - lucThay >= KIP_NHIN;
	}

	/** Quãng đường của người thứ can gần vòng nhất: chờ vừa đủ người tới, không chờ người đứng tít ngoài rìa. */
	static double xaCan(double[] xa, int can) {
		if (xa.length == 0) return 0;
		double[] x = xa.clone();
		Arrays.sort(x);
		return x[Math.clamp(can, 1, x.length) - 1];
	}

	/** Số tick báo đủ để nhìn ra vòng rồi chạy hết quãng xa, không ngắn hơn số đã khai. */
	static int baoDu(int bao, double xa) {
		return Math.max(bao, Math.min(BAO_DAI_NHAT, PHAN_XA + (int) Math.ceil(xa / TOC_CHAY)));
	}

	/** Bảng số trên đầu vòng (SNBT của text display), luôn quay mặt về người nhìn. */
	static String bangSo(int dem, int can) {
		boolean du = dem >= can;
		return "{text:{text:\"" + dem + "/" + can + "\",bold:1b,color:\"" + (du ? "green" : "yellow") + "\",extra:[{text:\"\\n" + (du ? "Đủ rồi, đứng yên!" : "Vào vòng!")
			+ "\",bold:0b,color:\"white\"}]},billboard:\"center\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:"
			+ Ve.so(2.4, 2.4, 2.4) + "},brightness:{sky:15,block:15},view_range:2f,Tags:[\"" + DqBoss.VAT + "\"]}";
	}
}
