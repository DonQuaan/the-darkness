package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Thạch Vệ Tháp Cổ bản 1.5: dạng chiêu, đòn giả, khoảng thở, cuốc gõ đúng chuông, dùng thói quen. */
final class ThachVe {
	private static final int TIM = 0xCE93D8;
	private static final int SANG = 0xE1BEE7;
	private static final int VANG = 0xFFD600;
	/** Tick (tính từ lúc khiên lên) của các nhịp chuông; dạng Ngắt Quãng chỉ có nhịp nằm trong lúc bật. */
	private static final int[] NHIP = {8, 24, 40, 56, 72};
	private static final int[] NHIP_NGAT = {8, 24, 58, 74};
	/** 0,6 giây quanh nhịp. */
	private static final int LECH = 6;
	private static final int CHOANG = 100;

	private static final String P2 = "Vỡ rồi. Vá được.";
	private static final String P3 = "{ten} cầm cuốc. Loại trước.";

	private ThachVe() {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Tick khiên đang bật tính từ lúc lên; -1 là khiên không bật. */
		int khienI = -1;
		int[] nhip = NHIP;
		int luot;
		int vet;
		int gdVet;
		int soLanVo;
		final Map<UUID, Integer> daGo = new HashMap<>();
		final Map<UUID, Integer> soNhip = new HashMap<>();
		/** Góc hiện tại và góc lệch giữa hai tia của Quang Trụ gần nhất. */
		double goc;
		double lech;
		int chieuTia;
		/** Tick trong chiêu lúc từng trụ rời tay. */
		final List<Integer> tha = new ArrayList<>();
		int dangBay;
		/** Số trụ còn chờ rời tay. */
		int conTha;
		/** Thói quen: số chiêu còn phải chờ, lượt Mưa kế ra dạng Rào, lời đoán chờ chấm. */
		int choDoi;
		boolean rao;
		@Nullable Doan doan;
	}

	record Doan(ServerPlayer p, String o) {}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	private static ParticleOptions vun(Block b) {
		return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState());
	}

	/** Dạng của chiêu; tính khí k thì nửa số lần ra dạng ua. */
	private static int dang(Tran t, TinhKhi k, int ua) {
		int d = t.bienThe(3);
		if (t.epBienThe < 0 && t.tinhKhi() == k && t.rnd.nextBoolean()) return ua;
		return d;
	}

	/** Đòn thật: cụm thạch anh vang hai tiếng. */
	private static void haiTieng(Tran t, int i) {
		if (i == 0 || i == 6) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.1);
	}

	/** Cụm thạch anh đứng sững trong lúc đòn giả. */
	static boolean dungTrang(Tran t) {
		return t.giaThat != null;
	}

	// ---------- Chấn Địa ----------
	static Chieu.Dien chanDia(Tran t) {
		int d = dang(t, TinhKhi.HUNG_HANG, 1);
		int so = t.gd >= 2 ? 3 : 2;
		int[] bd = new int[so];
		for (int k = 0; k < so; k++) bd[k] = 18 * k;
		if (d == 1) bd[so - 1] = bd[so - 2] + 14;
		if (d == 2) bd[so - 1] = bd[so - 2] + 30;
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 0; k < so; k++) ds.add(BoChieu.songDat(t));
		int bao = Math.max(t.baoItNhat(), 22);
		boolean[] het = new boolean[so];
		return cham(t, new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				haiTieng(t, i);
				boolean con = false;
				for (int k = 0; k < so; k++) {
					if (i == bd[k] + bao) Ve.am(t.w, t.boss.position(), SoundEvents.BELL_BLOCK, 3, 0.5);
					if (het[k]) continue;
					if (i < bd[k] || ds.get(k).tick(i - bd[k])) con = true;
					else het[k] = true;
				}
				// Dồn: vòng chân hai lớp
				if (d == 1 && i < bao && i % 4 == 0) {
					Ve.vong(t.w, Ve.bui(TIM, 1.6), t.boss.position(), 1.5);
					Ve.vong(t.w, Ve.bui(0x7E57C2, 1.6), t.boss.position(), 3);
				}
				// Hụt Nhịp: tay giữ trên cao, bụi rơi
				if (d == 2 && i > bd[so - 2] + bao && i < bd[so - 1] + bao) {
					if (i % 6 == 0) t.vungTay();
					if (i % 3 == 0) Ve.hat(t.w, vun(Blocks.PURPUR_BLOCK), t.dinh().add(0, 0.8, 0), 12, 0.7, 0.3, 0.7, 0);
				}
				return con;
			}

			@Override
			public void dut() {
				ds.forEach(Chieu.Dien::dut);
			}
		});
	}

	// ---------- Mưa Tinh Thể ----------
	static Chieu.Dien muaTinhThe(Tran t) {
		Rieng r = rieng(t);
		int d = dang(t, TinhKhi.MUU_MO, 1);
		if (r.rao) d = 1;
		r.rao = false;
		if (d == 1) return cham(t, rao(t));
		if (d == 2) return cham(t, lanLuot(t));
		return cham(t, BoChieu.muaRai(t));
	}

	private static void roi(Tran t, Vec3 x) {
		Ve.hat(t.w, vun(Blocks.AMETHYST_BLOCK), x.add(0, 0.4, 0), 25, 0.8, 0.4, 0.8, 0.1);
		Ve.vo(t.w, x, Blocks.AMETHYST_CLUSTER, 2, 0.6);
	}

	/** Một đợt tinh thể kèm bóng rơi. */
	private static Chieu.Dien dot(Tran t, List<Vec3> c, Set<UUID> da) {
		Chieu.Dien no = Mau.vongNo(t, c, 1.9, 24, TIM, x -> roi(t, x), p -> t.danh(p, 12, true), da);
		Chieu.Dien bong = BoChieu.vatRoi(t, c, "amethyst_cluster", 1.9, Math.max(t.baoItNhat(), 24));
		return Mau.coDut(i -> {
			if (i == 0) t.nen(bong);
			return no.tick(i);
		}, no::dut);
	}

	/** Bốn chỗ rơi thành một hàng chắn trước mặt. */
	private static Chieu.Dien rao(Tran t) {
		List<Vec3> c = new ArrayList<>();
		List<Vec3> dau = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 truoc = Mau.huong(p.position(), t.boss.position());
			Vec3 ngang = new Vec3(-truoc.z, 0, truoc.x);
			Vec3 giua = p.position().add(truoc.scale(2.6));
			for (int k = 0; k < 4; k++) c.add(Mau.nen(t, giua.add(ngang.scale(3 * k - 4.5))));
			dau.add(c.get(c.size() - 4));
			dau.add(c.get(c.size() - 1));
		}
		Chieu.Dien d = dot(t, c, new HashSet<>());
		int bao = Math.max(t.baoItNhat(), 24);
		return Mau.coDut(i -> {
			if (i < bao && i % 5 == 0) for (int k = 0; k + 1 < dau.size(); k += 2)
				Ve.duong(t.w, Ve.bui(TIM, 1.5), dau.get(k).add(0, 0.2, 0), dau.get(k + 1).add(0, 0.2, 0), 0.6);
			return d.tick(i);
		}, d::dut);
	}

	/** Rơi từ ngoài vào trong, cách nhau 6 tick; chỗ dưới chân rơi cuối. */
	private static Chieu.Dien lanLuot(Tran t) {
		List<List<Vec3>> dot = new ArrayList<>();
		for (int k = 0; k < 4; k++) dot.add(new ArrayList<>());
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			List<Vec3> c = new ArrayList<>();
			c.add(Mau.nen(t, o));
			for (int k = 0; k < 3; k++) c.add(Mau.nen(t, Mau.quanh(t, o, 2.5, 7)));
			c.sort(java.util.Comparator.comparingDouble((Vec3 v) -> v.distanceToSqr(o)).reversed());
			for (int k = 0; k < 4; k++) dot.get(k).add(c.get(k));
		}
		Set<UUID> da = new HashSet<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (List<Vec3> c : dot) {
			Chieu.Dien d = dot(t, c, da);
			ds.add(Mau.coDut(i -> {
				if (i == 0) {
					for (Vec3 v : c) Ve.vong(t.w, Ve.bui(0x7E57C2, 2), v, 1.9);
					Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.8);
				}
				return d.tick(i);
			}, d::dut));
		}
		return Mau.noi(ds, 6);
	}

	// ---------- Khiên Phản Chiếu ----------
	private static void vongKhien(Tran t, ParticleOptions p, double cao, boolean nua) {
		Vec3 c = t.boss.position().add(0, cao, 0);
		if (!nua) {
			Ve.vong(t.w, p, c, 2.4);
			return;
		}
		Vec3 mat = Vec3.directionFromRotation(0, t.boss.yBodyRot);
		for (int g = -84; g <= 84; g += 12) Ve.hat(t.w, p, c.add(Mau.xoayNgang(mat, g).scale(2.4)), 1, 0, 0);
	}

	static Chieu.Dien khienPhan(Tran t) {
		boolean nn = ngauNhien();
		int d = nn ? t.bienThe(3) : 0;
		int bao = Mau.bao(t, nn && CongTac.bat("boss15.khung") ? 26 : 20);
		Rieng r = rieng(t);
		r.luot++;
		r.khienI = -1;
		r.nhip = d == 1 ? NHIP_NGAT : NHIP;
		return cham(t, new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) for (ServerPlayer p : t.gan) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Khiên phản chiếu! Dừng tay, đánh là đau mình!").withColor(SANG));
				if (nn) haiTieng(t, i);
				int k = i - bao;
				boolean bat = k >= 0 && k < 80 && (d != 1 || k < 30 || k >= 50);
				// Ngắt Quãng: lúc báo chớp hai lần
				boolean hien = d != 1 || (k < 0 ? i * 4 / bao % 2 == 0 : bat);
				if (i % 4 == 0 && hien) vongKhien(t, k < 0 ? Ve.bui(SANG, 1.5) : ParticleTypes.END_ROD, 0.3 + (i % 12) * 0.2, d == 2);
				if (k < 0) {
					if (i % 5 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.6 + i * 0.04);
					return true;
				}
				if (d == 2 && k == 0) t.phanDonTruoc(80);
				else if (d == 1 && (k == 0 || k == 50)) t.phanDon(30);
				else if (d == 0 && k == 0) t.phanDon(80);
				r.khienI = bat ? k : -1;
				if (phaBat()) for (int n : r.nhip) {
					if (k == n - LECH) Ve.hat(t.w, Ve.bui(VANG, 2), t.bung(), 14, 0.7, 0.8, 0.7, 0);
					if (k == n) Ve.am(t.w, t.boss.position(), SoundEvents.BELL_BLOCK, 3, 1.2);
				}
				if (k < 80) return true;
				r.khienI = -1;
				return false;
			}

			@Override
			public void dut() {
				r.khienI = -1;
				t.phanDon(0);
			}
		});
	}

	/** Cuốc đánh vào boss lúc khiên bật: không phản, không trừ máu; đúng nhịp thì nứt. */
	static InteractionResult goCuoc(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		for (Tran t : SoTran.dang.values()) {
			if (t.w != w || t.boss != e || t.loai != LoaiBoss.THACH_VE) continue;
			if (!phaBat() || !(t.rieng instanceof Rieng r) || r.khienI < 0 || t.dang == null || !t.gan.contains(p)) return InteractionResult.PASS;
			if (!p.getMainHandItem().is(ItemTags.PICKAXES)) return InteractionResult.PASS;
			go(t, r, p);
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	private static void go(Tran t, Rieng r, ServerPlayer p) {
		int nhip = -1;
		for (int k = 0; k < r.nhip.length; k++) if (Math.abs(r.khienI - r.nhip[k]) <= LECH) nhip = k;
		if (nhip < 0) return;
		UUID u = p.getUUID();
		int khoa = r.luot * 10 + nhip;
		Integer cu = r.daGo.put(u, khoa);
		if (cu != null && cu == khoa) return;
		if (r.gdVet != t.gd) {
			r.gdVet = t.gd;
			r.vet = 0;
			r.soNhip.clear();
		}
		r.vet++;
		Ve.vo(t.w, t.bung(), Blocks.AMETHYST_BLOCK, 2, 0.6 + 0.1 * r.vet);
		Ve.hat(t.w, vun(Blocks.AMETHYST_BLOCK), t.bung(), 16, 0.4, 0.5, 0.4, 0.05);
		if (r.soNhip.merge(u, 1, Integer::sum) == 2) {
			XepLoi.Ca ca = new XepLoi.Ca();
			ca.ai = u;
			ca.ten = p.getGameProfile().name();
			t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c(P3)), t.gan.size(), ca, Set.of());
			t.bamMuc(p);
		}
		int can = Math.clamp(t.gan.size() + 2, 3, 8);
		if (r.vet < can) return;
		if (!t.pha(CHOANG, "Khiên vỡ, " + t.loai.ten + " choáng!", r.soLanVo == 1 ? P2 : null)) return;
		r.soLanVo++;
		r.vet = 0;
		t.phanDon(0);
		Ve.vo(t.w, t.boss.position(), Blocks.AMETHYST_CLUSTER, 3, 0.5);
		Ve.hat(t.w, ParticleTypes.END_ROD, t.bung(), 40, 0.5, 0.2);
	}

	/** Dấu miễn choáng: các vết nứt được trám trắng. */
	static void tramTrang(Tran t) {
		Ve.hat(t.w, Ve.bui(0xFFFFFF, 1.5), t.bung(), 12, t.boss.getBbWidth() * 0.45, t.boss.getBbHeight() * 0.25, t.boss.getBbWidth() * 0.45, 0);
	}

	// ---------- Quang Trụ ----------
	static Chieu.Dien quangTru(Tran t) {
		int d = dang(t, TinhKhi.MUU_MO, 1);
		Rieng r = rieng(t);
		double lech = d == 2 ? 70 : 90;
		int bao = Math.max(t.baoItNhat(), 26);
		List<Entity> tru = new ArrayList<>();
		java.util.function.IntToDoubleFunction quay = d == 1 ? k -> k < 35 ? 1 : k < 55 ? 0 : -1 : k -> 1;
		Chieu.Dien tia = Mau.tiaXoay(t, 4, 13, 26, 90, 2.4, 0xEA80FC, ParticleTypes.END_ROD, lech, quay, p -> t.danh(p, 11, true), (i, goc, chieu) -> {
			r.goc = goc;
			r.lech = lech;
			r.chieuTia = chieu;
			Vec3 c = t.boss.position();
			int k = i - bao;
			// lúc báo trụ đã xoay cùng chiều tia sẽ quét
			double g = k < 0 ? goc + chieu * 2.4 * i : goc;
			for (int n = 0; n < 4; n++) {
				Vec3 x = c.add(Vec3.directionFromRotation(0, (float) (g + n * lech)).scale(2));
				if (i == 0) tru.add(t.vatBao(Ve.khoi(t.w, "purpur_pillar", x, 0.7), bao + 91));
				if (n < tru.size()) tru.get(n).setPos(x.x, x.y, x.z);
			}
			if (d == 1 && k >= 20 && k < 55) {
				if (k == 20) Ve.am(t.w, c, SoundEvents.GRINDSTONE_USE, 3, 0.6);
				if (i % 3 == 0) for (int n = 0; n < 4; n++) {
					Vec3 h = Vec3.directionFromRotation(0, (float) (goc + n * lech));
					Ve.duong(t.w, Ve.bui(VANG, 1.6), c.add(h.scale(1.5)).add(0, 0.7, 0), c.add(h.scale(13)).add(0, 0.7, 0), 1.3);
				}
			}
		});
		return cham(t, new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				boolean con = tia.tick(i);
				if (!con) tru.forEach(t::boVat);
				return con;
			}

			@Override
			public void dut() {
				tia.dut();
				tru.forEach(t::boVat);
			}
		});
	}

	// ---------- Ném Tháp ----------
	/** da null là mỗi trụ tính riêng như bản gốc. */
	private static void noTru(Tran t, Vec3 c, @Nullable Set<UUID> da) {
		Ve.hat(t.w, vun(Blocks.PURPUR_BLOCK), c, 40, 1, 0.2);
		Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 1.5, 0.8);
		for (ServerPlayer p : t.gan) if (p.position().add(0, 1, 0).distanceTo(c) < 2.9 && (da == null || da.add(p.getUUID()))) {
			t.danh(p, 14, false);
			Tran.day(p, new Vec3(0, 0.45, 0));
		}
	}

	/** Chạy d ở nền, đếm số trụ còn trên không. */
	private static void chayTru(Tran t, Rieng r, Chieu.Dien d) {
		r.dangBay++;
		t.nen(i -> {
			boolean con = d.tick(i);
			// trụ cuối nổ thì boss thở (tho tự bỏ qua khi boss15.pha tắt)
			if (!con && --r.dangBay == 0 && r.conTha == 0 && t.tho(80 + t.thoThem(), null)) thoNem(t);
			return con;
		});
	}

	private static Mau.Dan truDuoi(Tran t, Vec3 a, ServerPlayer p, Entity hinh) {
		hinh.setPos(a.x, a.y, a.z);
		return new Mau.Dan(a, p.position().subtract(a).normalize().scale(0.36), hinh, p, 86);
	}

	private static void duoi(Tran t, Rieng r, List<Mau.Dan> ds, @Nullable Set<UUID> da) {
		Chieu.Dien bay = Mau.bay(t, ds, 0.6, ParticleTypes.PORTAL, p -> {}, c -> noTru(t, c, da));
		boolean xoay = ngauNhien();
		chayTru(t, r, i -> {
			if (xoay) for (Mau.Dan x : ds) x.hinh.setYRot(i * 3);
			return bay.tick(i);
		});
	}

	/** Vồng lên 20 tick, khoá chỗ người lúc ở đỉnh, hiện vòng rồi rơi. */
	private static void vong(Tran t, Rieng r, Vec3 a, ServerPlayer p, Set<UUID> da) {
		Entity e = t.vatBao(Ve.khoi(t.w, "purpur_pillar", a, 1.3), 90);
		Vec3 dinh = a.lerp(p.position(), 0.5).add(0, 9, 0);
		Vec3[] c = new Vec3[1];
		int roi = Mau.bao(t, 24);
		chayTru(t, r, i -> {
			if (i < 20) {
				double x = (i + 1) / 20.0;
				Vec3 q = a.lerp(dinh, x).add(0, 3 * x * (1 - x), 0);
				e.setPos(q.x, q.y, q.z);
				return true;
			}
			if (i == 20) {
				c[0] = Mau.nen(t, p.position());
				Ve.tranPhap(t, c[0], 2.7, TIM, roi);
				Ve.am(t.w, c[0], SoundEvents.NOTE_BLOCK_BIT, 2, 0.6);
			}
			int k = i - 20;
			if (k < roi) {
				double x = (double) k / roi;
				Vec3 q = dinh.lerp(c[0], x * x);
				e.setPos(q.x, q.y, q.z);
				if (k % 5 == 0) Ve.vong(t.w, Ve.bui(TIM, 1.5), c[0], 2.7);
				return true;
			}
			noTru(t, c[0], da);
			t.boVat(e);
			return false;
		});
	}

	static Chieu.Dien nemDa(Tran t) {
		boolean nn = ngauNhien();
		int d = nn ? t.bienThe(3) : 0;
		int bao = Mau.bao(t, nn && CongTac.bat("boss15.khung") ? 26 : 22);
		Rieng r = rieng(t);
		r.tha.clear();
		r.dangBay = 0;
		r.conTha = 0;
		Set<UUID> da = new HashSet<>();
		List<ServerPlayer> muc = new ArrayList<>();
		List<Entity> cho = new ArrayList<>();
		return cham(t, i -> {
			Vec3 a = t.dinh();
			if (i < bao) {
				if (i % 3 == 0) Ve.hat(t.w, vun(Blocks.PURPUR_BLOCK), a.add(0, 0.6, 0), 10, 0.5, 0.1);
				if (i == 0) Ve.am(t.w, a, SoundEvents.IRON_GOLEM_REPAIR, 2, 0.5);
				if (d == 2) {
					if (i == 0) for (int n = 0; n < Math.min(4, t.gan.size()); n++) cho.add(t.vatBao(Ve.khoi(t.w, "purpur_pillar", a.add(n * 1.4 - 2.1, 1, 0), 1.3), bao + 150));
					if (i % 5 == 0 && !cho.isEmpty()) Ve.hat(t.w, ParticleTypes.END_ROD, cho.get(i / 5 % cho.size()).position().add(0, 0.6, 0), 8, 0.3, 0.02);
				}
				return true;
			}
			if (i == bao) {
				for (ServerPlayer p : t.gan) if (muc.size() < 4) muc.add(p);
				if (d == 2) r.conTha = muc.size();
			}
			if (d == 2) {
				int n = (i - bao) / 16;
				if ((i - bao) % 16 == 0 && n < muc.size()) {
					t.vungTay();
					r.tha.add(i);
					r.conTha--;
					// người vào sân trong lúc báo chưa có trụ chờ sẵn
					Entity e = n < cho.size() ? cho.get(n) : t.vatBao(Ve.khoi(t.w, "purpur_pillar", a, 1.3), 90);
					duoi(t, r, new ArrayList<>(List.of(truDuoi(t, a, muc.get(n), e))), da);
				}
				if (n + 1 < muc.size()) return true;
			} else if (i == bao) {
				t.vungTay();
				r.tha.add(i);
				if (d == 1) for (ServerPlayer p : muc) vong(t, r, a, p, da);
				else {
					List<Mau.Dan> ds = new ArrayList<>();
					for (ServerPlayer p : muc) ds.add(truDuoi(t, a, p, t.vatBao(Ve.khoi(t.w, "purpur_pillar", a, 1.3), 90)));
					duoi(t, r, ds, null);
				}
			}
			return false;
		});
	}

	// ---------- Đòn giả: cụm thạch anh đứng sững, một tiếng ----------
	static void chanGia(Tran t, int i) {
		if (i == 0) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.1);
		if (i % 6 == 0) t.vungTay();
		if (i % 4 == 0) Ve.vong(t.w, Ve.bui(TIM, 1.8), t.boss.position(), 2.4 - 0.1 * i);
	}

	static void khienGia(Tran t, int i) {
		if (i == 0) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.1);
		if (i < 10 && i % 4 == 0) vongKhien(t, Ve.bui(SANG, 1.5), 0.3 + i * 0.2, false);
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	/** Hai nắm tay lún trong đất. */
	static void thoChan(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.GRINDSTONE_USE, 3, 0.5);
		trongLucTho(t, () -> {
			Vec3 mat = Vec3.directionFromRotation(0, t.boss.yBodyRot);
			for (int g : new int[] {-40, 40}) Ve.hat(t.w, vun(Blocks.ROOTED_DIRT), t.boss.position().add(Mau.xoayNgang(mat, g).scale(1.3)).add(0, 0.2, 0), 8, 0.3, 0.05);
		});
	}

	/** Cụm thạch anh xám đi, khói trắng. */
	static void thoTru(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.FIRE_EXTINGUISH, 3, 0.5);
		trongLucTho(t, () -> {
			Ve.hat(t.w, ParticleTypes.CLOUD, t.bung(), 6, 0.9, 0.02);
			Ve.hat(t.w, Ve.bui(0x9E9E9E, 1.5), t.bung(), 8, 0.9, 0.5, 0.9, 0);
		});
	}

	/** Vòng trụ quanh thân trống, tay buông. */
	static void thoNem(Tran t) {
		Ve.vo(t.w, t.boss.position(), Blocks.GRAVEL, 3, 0.6);
		trongLucTho(t, () -> Ve.hat(t.w, vun(Blocks.GRAVEL), t.boss.position().add(0, 0.6, 0), 8, 0.9, 0.3, 0.9, 0));
	}

	// ---------- Thói quen ----------
	/** Đứng xa: Ném Tháp hoặc Mưa dạng Rào; áp sát: Chấn Địa. Tối đa 1 lần mỗi 4 chiêu. */
	static Chieu doiChieu(Tran t, Chieu c) {
		Rieng r = rieng(t);
		r.doan = null;
		if (r.choDoi > 0) {
			r.choDoi--;
			return c;
		}
		String truoc = t.chieuTruoc == null ? "" : t.chieuTruoc.ten();
		var q = t.doanMot("khoang_cach", (p, v) -> v.equals("gan") ? !truoc.equals("Chấn Địa") : v.equals("xa") && (t.gd >= 3 || !truoc.equals("Mưa Tinh Thể"))).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String o = q.getValue();
			String muon = o.equals("gan") ? "Chấn Địa" : t.gd >= 3 && t.rnd.nextBoolean() ? "Ném Tháp" : "Mưa Tinh Thể";
			if (!truoc.equals(muon)) for (Chieu x : t.loai.chieu) if (x.ten().equals(muon)) {
				r.choDoi = 3;
				r.rao = muon.equals("Mưa Tinh Thể");
				r.doan = new Doan(p, o);
				t.bamMuc(p);
				UUID u = p.getUUID();
				if (o.equals("gan")) t.noiDoan(p, "khoang_cach", o, Math.round(10 * ThoiQuen.soMau(u, "khoang_cach", o) / ThoiQuen.soMau(u, "khoang_cach")));
				else if (t.gd >= 3) t.noiDoan(p, "khoang_cach", o, 1);
				return x;
			}
		}
		return c;
	}

	/** Chiêu xong mà người bị đoán đứng ngược hẳn lời đoán thì boss nhận sai. */
	private static Chieu.Dien cham(Tran t, Chieu.Dien d) {
		Rieng r = rieng(t);
		Doan x = r.doan;
		r.doan = null;
		if (x == null) return d;
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (d.tick(i)) return true;
				double xa = x.p.position().distanceTo(t.boss.position());
				if (x.o.equals("xa") ? xa <= 4 : xa >= 12) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
				return false;
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}
}
