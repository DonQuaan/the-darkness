package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Phá bộ phận (CC-071): boss dữ liệu hạng A, S có 2 hoặc 3 mảnh mang quanh người (trang_suc). Đứng về phía một mảnh mà đánh đủ máu thì mảnh vỡ:
 * ai góp đòn vào mảnh ấy được nguyên liệu (trừ trận không quà: raid, thử lửa, cơ chế), và từ mảnh đầu tiên chiêu đánh đầu danh sách của boss yếu đi hẳn tới hết trận.
 * Loài không có chiêu vai "st" thì chiêu đau nhất yếu đi. Mảnh phá được có viền sáng để phân biệt với đồ đeo thường.
 * Chỉ nghe qua DlNghe. Mọi số chỉnh trong dq2/coche/pha_bo_phan.json; công tắc là nd.boss.
 */
final class DlBoPhan implements Goi2 {
	/** Món nằm sát trục thân thì không ai biết nó ở phía nào, nên không làm mảnh. */
	private static final double LECH_IT_NHAT = 0.2;
	private static final Map<Tran, So> SO = new HashMap<>();
	/** Trận nào đã trả nguyên liệu cho mảnh nào: trận làm lại từ đầu thì mảnh mọc lại nhưng không trả lần hai. */
	private static final Map<UUID, Set<Integer>> DA_TRA = new HashMap<>();

	/** Phần của một trận. */
	static final class So {
		/** Mảnh thứ k là khối trang sức thứ viTri[k]; tong là số khối trang sức của loài. */
		final int[] viTri;
		final int tong;
		final double[] tich;
		final boolean[] vo;
		final List<Set<UUID>> gop = new ArrayList<>();
		/** Khối trưng bày đang đeo, đúng thứ tự trang sức. */
		List<Entity> khoi = new ArrayList<>();
		/** Tên chiêu sẽ yếu đi; null là loài này không có chiêu nào gây sát thương. */
		final @Nullable String chieuYeu;
		final double giam;
		private boolean dangGiam;
		private double heStCu;

		/** lech: độ lệch khỏi trục thân của từng khối trang sức. */
		So(double[] lech, @Nullable String chieuYeu, double giam) {
			tong = lech.length;
			viTri = chonBoPhan(lech);
			tich = new double[viTri.length];
			vo = new boolean[viTri.length];
			for (int i = 0; i < viTri.length; i++) gop.add(new HashSet<>());
			this.chieuYeu = chieuYeu;
			this.giam = giam;
		}

		int soVo() {
			int n = 0;
			for (boolean b : vo) if (b) n++;
			return n;
		}

		/**
		 * Hạ hệ số sát thương của trận trong lúc chiêu yếu đang ra, gọi mỗi nhịp. Khuôn thả đạn bay tiếp sau khi chiêu xong thì còn việc nền, vẫn tính
		 * là đang ra; hết hẳn thì trả lại để nhát chém thường và quái phụ về đủ lực.
		 */
		void capNhat(Tran t) {
			boolean yeu = soVo() > 0 && !t.ranh() && t.chieuDang != null && t.chieuDang.ten().equals(chieuYeu);
			if (!yeu) tra(t);
			else if (!dangGiam) {
				dangGiam = true;
				heStCu = t.heSt;
				t.heSt *= 1 - giam;
			}
		}

		/** Trả hệ số sát thương nếu đang hạ. */
		void tra(Tran t) {
			if (dangGiam) t.heSt = heStCu;
			dangGiam = false;
		}

		/** Tắt viền sáng của các mảnh khi trận thôi phá bộ phận mà boss còn đeo bộ khối ấy. */
		void boVien() {
			if (khoi.size() == tong) for (int i : viTri) khoi.get(i).setGlowingTag(false);
		}
	}

	@Override
	public void dangKy() {
		DlNghe.them(new DlNghe.NgheTran() {
			@Override
			public void batDau(Tran t) {
				DlBoPhan.batDau(t);
			}

			@Override
			public void nhip(Tran t, int tuoi) {
				So s = con(t);
				if (s == null) return;
				dongBo(t, s);
				s.capNhat(t);
			}

			@Override
			public void danh(Tran t, ServerPlayer p, DamageSource nguon, float st) {
				DlBoPhan.danh(t, p, nguon, st);
			}

			@Override
			public void xong(Tran t) {
				DlBoPhan.xong(t);
			}
		});
		Nhip2.RA.add(p -> SO.values().forEach(s -> s.gop.forEach(g -> g.remove(p.getUUID()))));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> quen());
	}

	// ---------- Tính toán thuần ----------
	/** Số mảnh phá được của boss có soDo món trang sức: 2 hoặc 3, ít hơn hai món thì không có. */
	static int soBoPhan(int soDo) {
		return soDo < 2 ? 0 : Math.min(3, soDo);
	}

	/** Chọn các món làm mảnh trong số món chìa hẳn ra một phía, rải đều quanh người. */
	static int[] chonBoPhan(double[] lech) {
		int[] duoc = IntStream.range(0, lech.length).filter(i -> lech[i] >= LECH_IT_NHAT).toArray();
		int[] ra = new int[soBoPhan(duoc.length)];
		for (int i = 0; i < ra.length; i++) ra[i] = duoc[(int) Math.round((double) i * duoc.length / ra.length)];
		return ra;
	}

	/** Góc quay (độ, kiểu Minecraft) của hướng lệch dx, dz. */
	static double yawToi(double dx, double dz) {
		return Math.toDegrees(Math.atan2(-dx, dz));
	}

	/**
	 * Góc từ tâm boss tới chỗ thật của một mảnh: chỗ đeo lệch tâm (dx, dz), từ đó khối chìa ra lech theo hướng quay yaw của nó.
	 * Thân có một chỗ đeo ngay giữa lưng thì ra đúng yaw. Hai phần triệt tiêu nhau, khối nằm giữa thân, thì cũng lấy yaw.
	 */
	static double yawManh(double dx, double dz, double yaw, double lech) {
		double g = Math.toRadians(yaw), x = dx - Math.sin(g) * lech, z = dz + Math.cos(g) * lech;
		return Math.hypot(x, z) < LECH_IT_NHAT ? yaw : yawToi(x, z);
	}

	/** Khoảng cách giữa hai góc, trong 0 tới 180. */
	static double lechGoc(double a, double b) {
		double d = Math.abs(a - b) % 360;
		return d > 180 ? 360 - d : d;
	}

	/** Mảnh còn nguyên nằm gần phía người đánh nhất, lệch không quá cua độ; yaw NaN là mảnh đang không có. Không có thì -1. */
	static int manhTrung(double yawNguoi, double[] yaw, boolean[] vo, double cua) {
		int chon = -1;
		double gan = cua;
		for (int i = 0; i < yaw.length; i++) {
			if (vo[i] || Double.isNaN(yaw[i])) continue;
			double d = lechGoc(yawNguoi, yaw[i]);
			if (d <= gan) {
				gan = d;
				chon = i;
			}
		}
		return chon;
	}

	/** Mảnh đã nứt mấy phần tư (0 tới 4). */
	static int nac(double tich, double nguong) {
		return nguong > 0 ? (int) Math.clamp(tich * 4 / nguong, 0, 4) : 4;
	}

	/** Các khuôn của một phần tử "chieu". */
	static List<String> khuonCua(JsonObject chieu) {
		if (chieu.has("ghep")) return Json2.dsChu(chieu, "ghep");
		String m = Json2.chu(chieu, "modun", "");
		return m.isEmpty() ? List.of() : List.of(m);
	}

	/**
	 * Chiêu sẽ yếu đi khi vỡ mảnh, chỉ xét chiêu thật sự được nạp (coTen): chiêu đầu tiên trong tệp boss có một khuôn vai "st"; loài không có
	 * chiêu nào như thế thì lấy chiêu đau nhất. null là không chiêu nào gây sát thương.
	 */
	static @Nullable JsonObject chieuLamYeu(List<JsonObject> ds, Predicate<String> coTen, Function<String, String> vai) {
		JsonObject dau = null;
		for (JsonObject c : ds) {
			if (!coTen.test(Json2.chu(c, "ten", ""))) continue;
			if (khuonCua(c).stream().anyMatch(m -> "st".equals(vai.apply(m)))) return c;
			if (Json2.so(c, "st", 0) > (dau == null ? 0 : Json2.so(dau, "st", 0))) dau = c;
		}
		return dau;
	}

	/** Câu chỉ cách phá mảnh lúc vào trận. */
	static String loiMo(String ten, int so, @Nullable String chieuYeu, boolean khongRoi) {
		String dau = ten + " mang " + so + " mảnh viền sáng quanh người. Đứng về phía một mảnh rồi đánh boss từ phía đó tới khi mảnh vỡ";
		if (khongRoi) return dau + (chieuYeu == null ? "." : " để làm chiêu " + chieuYeu + " yếu đi.") + " Trận này mảnh vỡ không rơi nguyên liệu.";
		return dau + " để lấy nguyên liệu" + (chieuYeu == null ? "." : " và làm chiêu " + chieuYeu + " yếu đi.");
	}

	/** Nguyên liệu mỗi mảnh vỡ của trận này rơi ra; trận không quà thì không có gì. */
	static List<String> manhRoi(Tran t) {
		return t.khongRoi ? List.of() : List.of("than_hon", "tro_canh");
	}

	// ---------- Trận ----------
	private static double so(String ten, double macDinh) {
		JsonObject o = Kho2.mot("coche", "pha_bo_phan");
		return o != null && o.get("so") instanceof JsonObject s ? Json2.so(s, ten, macDinh) : macDinh;
	}

	private static void batDau(Tran t) {
		if (!Bat.co("nd.boss") || !t.loai.laDuLieu()) return;
		JsonObject o = Kho2.mot("boss", t.loai.ma);
		if (o == null || !Json2.chu(o, "hang", "B").matches("[AS]")) return;
		double[] lech = t.loai.trangSuc.stream().mapToDouble(LoaiBoss.TrangSuc::lech).toArray();
		if (chonBoPhan(lech).length == 0) return;
		DA_TRA.keySet().retainAll(SoTran.dang.keySet()); // trận đã tan lúc không còn ai thì không báo xong: dọn ở đây
		JsonObject c = chieuLamYeu(Json2.ds(o, "chieu"), ten -> t.loai.chieu.stream().anyMatch(x -> x.ten().equals(ten)), m -> {
			JsonObject k = Kho2.mot("modun", m);
			return k == null ? "" : Json2.chu(k, "vai", "");
		});
		So s = new So(lech, c == null ? null : Json2.chu(c, "ten", ""),
			Math.clamp(so("giam", 0.3), 0, 0.9));
		SO.put(t, s);
		String loi = loiMo(t.loai.ten, s.viTri.length, s.chieuYeu, t.khongRoi);
		for (ServerPlayer p : t.gan) Chu.chat(p, loi, ChatFormatting.AQUA);
	}

	/** Phần của trận khi công tắc còn bật; tắt giữa chừng thì trả lại như cũ rồi thôi. */
	private static @Nullable So con(Tran t) {
		So s = SO.get(t);
		if (s == null || Bat.co("nd.boss")) return s;
		SO.remove(t);
		s.tra(t);
		s.boVien();
		if (s.soVo() > 0) deoLai(t);
		return null;
	}

	/** Boss vừa ẩn rồi hiện (hoặc mới đeo lần đầu) thì có bộ khối mới: nhận bộ ấy, gỡ lại những mảnh đã vỡ, thắp viền những mảnh còn. */
	private static void dongBo(Tran t, So s) {
		if (t.boss == null || t.dangAn()) return;
		List<Entity> nay = new ArrayList<>();
		for (Entity e : t.boss.getPassengers()) if (e instanceof Display.BlockDisplay) nay.add(e);
		if (nay.size() != s.tong || s.khoi.containsAll(nay)) return;
		s.khoi = nay;
		for (int k = 0; k < s.viTri.length; k++) {
			Entity e = nay.get(s.viTri[k]);
			if (s.vo[k]) SoTran.xoa(e);
			else e.setGlowingTag(true);
		}
	}

	private static void danh(Tran t, ServerPlayer p, DamageSource nguon, float st) {
		So s = con(t);
		if (s == null || t.boss == null) return;
		dongBo(t, s);
		if (s.khoi.size() != s.tong) return;
		double[] yaw = new double[s.viTri.length];
		for (int k = 0; k < yaw.length; k++) {
			Entity e = s.khoi.get(s.viTri[k]);
			yaw[k] = e.isRemoved() ? Double.NaN
				: yawManh(e.getX() - t.boss.getX(), e.getZ() - t.boss.getZ(), e.getYRot(), t.loai.trangSuc.get(s.viTri[k]).lech());
		}
		Entity ai = nguon.getEntity() != null ? nguon.getEntity() : p; // thú nuôi cắn từ phía nào thì trúng mảnh phía ấy
		int k = manhTrung(yawToi(ai.getX() - t.boss.getX(), ai.getZ() - t.boss.getZ()), yaw, s.vo, so("cua", 50));
		if (k < 0) return;
		s.gop.get(k).add(p.getUUID());
		double nguong = t.boss.getMaxHealth() * Math.clamp(so("phan_mau", 0.06), 0.01, 0.5);
		int truoc = nac(s.tich[k], nguong);
		s.tich[k] += st;
		int sau = nac(s.tich[k], nguong);
		if (sau >= 4) voMot(t, s, k);
		else if (sau > truoc) {
			Chu.nhanh(p, "Mảnh bên này đã nứt " + sau * 25 + "%, đánh tiếp!", ChatFormatting.AQUA);
			Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5, 0.8 + 0.2 * sau);
		}
	}

	private static void voMot(Tran t, So s, int k) {
		s.vo[k] = true;
		Entity e = s.khoi.get(s.viTri[k]);
		LoaiBoss.TrangSuc ts = t.loai.trangSuc.get(s.viTri[k]);
		Vec3 cho = e.position().add(Vec3.directionFromRotation(0, e.getYRot()).scale(ts.lech())).add(0, ts.cao() + ts.co() / 2, 0);
		Block khoi = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(ts.khoi()));
		SoTran.xoa(e);
		Ve.vo(t.w, cho, khoi, 3, 0.6);
		Ve.am(t.w, cho, SoundEvents.ANVIL_LAND, 1, 1.4);
		Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, khoi.defaultBlockState()), cho, 40, 0.4, 0.2);
		int con = s.viTri.length - s.soVo();
		String loi = "Một mảnh trên người " + t.loai.ten + " vỡ tung!" + (con > 0 ? " Còn " + con + " mảnh." : " Không còn mảnh nào.")
			+ (s.soVo() == 1 && s.chieuYeu != null ? " Chiêu " + s.chieuYeu + " yếu đi " + Math.round(s.giam * 100) + "%." : "");
		Set<ServerPlayer> nghe = new HashSet<>(t.gan);
		List<ServerPlayer> nhan = new ArrayList<>();
		for (UUID u : s.gop.get(k)) {
			ServerPlayer p = t.w.getServer().getPlayerList().getPlayer(u);
			if (p != null) nhan.add(p);
		}
		nghe.addAll(nhan);
		for (ServerPlayer p : nghe) Chu.chat(p, loi, ChatFormatting.GOLD);
		List<String> roi = manhRoi(t);
		if (roi.isEmpty()) return;
		if (!DA_TRA.computeIfAbsent(t.id, x -> new HashSet<>()).add(k)) {
			for (ServerPlayer p : nhan) Chu.chat(p, "Mảnh này đã rơi nguyên liệu ở lượt trước rồi.", ChatFormatting.GRAY);
			return;
		}
		for (ServerPlayer p : nhan) {
			List<String> duoc = new ArrayList<>();
			for (String ma : roi) {
				long n = NguyenLieu.roi(p, ma, so(ma, 0));
				if (n > 0) duoc.add(n + " " + NguyenLieu.ten(ma));
			}
			if (!duoc.isEmpty()) Chu.chat(p, "Bạn nhặt được từ mảnh vỡ: " + String.join(", ", duoc) + ".", ChatFormatting.GREEN);
		}
	}

	/** Mảnh đã vỡ mọc lại: ẩn rồi hiện ngay thì trận đeo lại đủ đồ ở nhịp kế. */
	private static void deoLai(Tran t) {
		if (t.boss == null || t.dangAn()) return;
		t.an(true);
		t.an(false);
	}

	/** Trận xong, hoặc về lại từ đầu vì vắng người (khi ấy t.xong còn false, mảnh phải mọc lại). */
	private static void xong(Tran t) {
		if (t.xong) DA_TRA.remove(t.id);
		So s = SO.remove(t);
		if (s == null) return;
		s.tra(t);
		if (t.xong) return;
		s.boVien();
		if (s.soVo() > 0) deoLai(t);
	}

	private static void quen() {
		SO.clear();
		DA_TRA.clear();
	}
}
