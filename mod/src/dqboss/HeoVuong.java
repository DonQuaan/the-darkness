package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Heo Vương Cuồng Nộ bản 1.5: dạng chiêu, đòn giả, khoảng thở, cột đá, dùng thói quen. */
final class HeoVuong {
	static final String DAM = "Heo Vương đâm sầm vào tường, choáng rồi! Đánh đi, đau thêm một nửa!";
	private static final int CAM = 0xFF7043;
	private static final int LUA = 0xFF6D00;
	private static final int DO = 0xFF3D00;
	private static final int VANG = 0xFFD600;
	private static final int TOI = 0x1A1A1A;
	private static final int SONG = 0xFF5722;
	private static final int COT_CAO = 4;
	private static final int SO_COT = 3;
	/** Cột vỡ thì 40 giây sau mọc cột khác. */
	private static final int COT_LAI = 800;
	/** Số tick boss chạy vòng của Húc Vòng. */
	private static final int VONG = 16;
	/** Số chỗ đứng gần nhất được nhớ để biết ai bước ngang quá sớm. */
	private static final int NHO = 20;

	private HeoVuong() {}

	/** Cột đá trưng bày, o là ô đáy. Không đặt khối nào: boss đâm vào là tính bằng khung va chạm. */
	static final class Cot {
		BlockPos o;
		final List<Entity> khoi = new ArrayList<>();
		boolean vo;
		int moc;

		Cot(BlockPos o) {
			this.o = o;
		}
	}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		final List<Cot> cot = new ArrayList<>();
		final ArrayDeque<Vec3> vet = new ArrayDeque<>();
		@Nullable ServerPlayer aiVet;
		/** Vừa đâm vào đá trong lượt húc đang chạy. */
		boolean dam;
		/** Số nhịp cào đất của lượt húc gần nhất; bên vòng (1 phải, -1 trái). */
		int cao;
		int ben;
		/** Ô lửa của lượt Dung Nham gần nhất và hướng hở của Móng Ngựa. */
		List<Vec3> o = List.of();
		Vec3 ho = Vec3.ZERO;
		/** Người bị Chặn Đường Lui. */
		@Nullable ServerPlayer chan;
		/** Đang thở sau Đại Địa Chấn: khối vàng quay chậm. */
		boolean cham;
		boolean truot;
	}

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

	// ---------- Cột đá ----------
	private static Vec3 giua(BlockPos p) {
		return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
	}

	/** Chỗ trống đủ cao cho một cột, cách cột khác, boss và người. */
	private static @Nullable BlockPos choCot(Tran t, Rieng r, @Nullable BlockPos cu) {
		for (int lan = 0; lan < 30; lan++) {
			Vec3 g = Mau.nen(t, Mau.quanh(t, t.nha, 6, 14));
			if (!Ve.dungDuoc(t.w, g)) continue;
			BlockPos p = BlockPos.containing(g.add(0, 0.01, 0));
			Vec3 c = giua(p);
			boolean duoc = cu == null || c.distanceTo(giua(cu)) >= 4;
			for (int i = 0; i < COT_CAO; i++) duoc &= t.w.getBlockState(p.above(i)).isAir();
			for (Cot x : r.cot) duoc &= x.vo || c.distanceTo(giua(x.o)) >= 6;
			duoc &= c.distanceTo(t.boss.position()) >= 4;
			for (ServerPlayer n : t.gan) duoc &= c.distanceTo(n.position()) >= 3;
			if (duoc) return p;
		}
		return null;
	}

	private static void dung(Tran t, Cot c) {
		goCot(t, c);
		for (int i = 0; i < COT_CAO; i++) c.khoi.add(t.vat(Ve.khoi(t.w, "basalt", giua(c.o).add(0, i, 0), 1), 72000));
	}

	private static void goCot(Tran t, Cot c) {
		for (Entity e : c.khoi) t.boVat(e);
		c.khoi.clear();
	}

	/** Chỉ cho bộ tự kiểm: dời cột thứ i tới ô p. */
	static void datCot(Tran t, int i, BlockPos p) {
		Cot c = rieng(t).cot.get(i);
		c.o = p;
		c.vo = false;
		dung(t, c);
	}

	/** Gọi mỗi tick boss hoạt động: giữ cột, mọc lại cột vỡ, nhớ chỗ đứng của người bị nhắm. */
	static void nhip(Tran t) {
		if (!phaBat()) {
			if (t.rieng instanceof Rieng r && !r.cot.isEmpty()) {
				r.cot.forEach(c -> goCot(t, c));
				r.cot.clear();
			}
			return;
		}
		Rieng r = rieng(t);
		if (t.muc != null) {
			if (r.aiVet != t.muc) {
				r.vet.clear();
				r.aiVet = t.muc;
			}
			r.vet.add(t.muc.position());
			if (r.vet.size() > NHO) r.vet.removeFirst();
		}
		if (r.cot.size() < SO_COT) {
			BlockPos p = choCot(t, r, null);
			if (p != null) {
				Cot c = new Cot(p);
				r.cot.add(c);
				dung(t, c);
			}
		}
		for (Cot c : r.cot) {
			if (c.vo) {
				if (t.tuoi < c.moc) continue;
				BlockPos p = choCot(t, r, c.o);
				if (p == null) continue;
				c.o = p;
				c.vo = false;
				dung(t, c);
			} else if (c.khoi.isEmpty() || c.khoi.stream().anyMatch(Entity::isRemoved)) dung(t, c);
		}
	}

	private static @Nullable Cot chamCot(Tran t, Rieng r) {
		AABB b = t.boss.getBoundingBox();
		for (Cot c : r.cot) if (!c.vo && b.intersects(new AABB(c.o.getX(), c.o.getY(), c.o.getZ(), c.o.getX() + 1, c.o.getY() + COT_CAO, c.o.getZ() + 1))) return c;
		return null;
	}

	/** Đường từ a qua b, kéo dài tới hết tầm húc, có đâm vào đá phía sau b không. */
	private static boolean coDa(Tran t, Rieng r, Vec3 a, Vec3 b) {
		Vec3 h = Mau.huong(a, b);
		double nua = 0.5 + t.boss.getBbWidth() / 2;
		for (double d = Math.hypot(b.x - a.x, b.z - a.z) + 0.5; d <= 18; d += 0.5) {
			Vec3 q = a.add(h.scale(d));
			if (Ve.ran(t.w, q.x, a.y + 1.2, q.z)) return true;
			for (Cot c : r.cot) if (!c.vo && Math.hypot(q.x - c.o.getX() - 0.5, q.z - c.o.getZ() - 0.5) < nua) return true;
		}
		return false;
	}

	private static Runnable dam(Tran t) {
		return () -> {
			rieng(t).dam = true;
			Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 1.5, 0.6);
			Ve.hat(t.w, ParticleTypes.EXPLOSION, t.bung(), 3, 1, 0);
			if (phaBat()) t.pha(90, DAM, null);
			else t.choang(90, DAM);
		};
	}

	/** Dấu miễn choáng: mảnh bazan còn găm trên trán, rụng dần theo thời gian miễn. */
	static void manhBazan(Tran t) {
		if (!phaBat()) {
			Ve.vong(t.w, ParticleTypes.SCRAPE, t.bung(), t.boss.getBbWidth() * 0.6 + 0.4);
			return;
		}
		int so = (int) Math.ceil(3.0 * t.mienChoang / Math.max(1, CauHinh.choangMien));
		Vec3 truoc = Vec3.directionFromRotation(0, t.boss.getYRot());
		Vec3 tran = t.boss.position().add(truoc.scale(t.boss.getBbWidth() * 0.55)).add(0, t.boss.getBbHeight() * 0.8, 0);
		for (int i = 0; i < so; i++) Ve.hat(t.w, vun(Blocks.BASALT), tran.add(Mau.xoayNgang(truoc, 90).scale(0.45 * (i - 1))), 3, 0.05, 0);
	}

	// ---------- Thói quen ----------
	private static void noiNe(Tran t, ServerPlayer p, String ne) {
		UUID u = p.getUUID();
		double lan = ThoiQuen.soMau(u, "huong_ne", ne);
		long so = ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan);
		t.noiDoan(p, "huong_ne", ne, so);
	}

	/** Thói quen của cả nhóm (từ 2 người): đúng thì boss nói câu đoán. */
	private static boolean nhomHay(Tran t, String kieu) {
		if (!ngauNhien() || t.gan.size() < 2) return false;
		ServerPlayer p = t.gan.getFirst();
		if (!t.doan(p, ThoiQuen.DOI_HINH).orElse("").equals(kieu)) return false;
		t.noiDoan(p, ThoiQuen.DOI_HINH, kieu, Math.round(ThoiQuen.soMau(p.getUUID(), ThoiQuen.DOI_HINH, kieu)));
		return true;
	}

	/** Người hay đứng xa bầy (từ 2 người trong sân). */
	private static @Nullable ServerPlayer hayDungXa(Tran t) {
		if (!ngauNhien() || t.gan.size() < 2) return null;
		ServerPlayer p = t.doanMot("khoang_cach", (x, v) -> v.equals("xa")).map(java.util.Map.Entry::getKey).orElse(null);
		if (p != null) t.noiDoan(p, "khoang_cach", "xa", Math.round(ThoiQuen.soMau(p.getUUID(), "khoang_cach", "xa")));
		return p;
	}

	/** Chiêu xong mà người bị đoán né sang hướng khác thì boss nhận đoán sai. */
	private static Chieu.Dien chamDoan(Tran t, ServerPlayer p, String ne, Chieu.Dien d) {
		Vec3 cho = p.position();
		Vec3 truoc = Mau.huong(cho, t.boss.position());
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (d.tick(i)) return true;
				Vec3 doi = p.position().subtract(cho).horizontal();
				if (doi.length() >= 1.5 && !Tran.huongDoi(doi, truoc).equals(ne)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
				return false;
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}

	/** Người bị nhắm: thói quen đứng xa trước, rồi tính khí Lùa Bầy chọn người xa bạn nhất. */
	static @Nullable ServerPlayer mucXa(Tran t) {
		if (!ngauNhien() || t.gan.size() < 2) return null;
		ServerPlayer quen = hayDungXa(t);
		if (quen != null) return quen;
		if (t.tinhKhi() != TinhKhi.MUU_MO) return null;
		ServerPlayer ra = null;
		double xa = -1;
		for (ServerPlayer p : t.gan) {
			double gan = Double.MAX_VALUE;
			for (ServerPlayer q : t.gan) if (q != p) gan = Math.min(gan, p.distanceTo(q));
			if (gan > xa) {
				xa = gan;
				ra = p;
			}
		}
		return ra;
	}

	static boolean giuSan(Tran t) {
		return t.tinhKhi() == TinhKhi.THU_THE;
	}

	/** Canh Hang: không húc về phía có vách gần, đổi sang Giậm Đất. */
	static Chieu doiChieu(Tran t, Chieu c) {
		if (!c.ten().equals("Húc Điên Cuồng") || t.tinhKhi() != TinhKhi.THU_THE || t.muc == null) return c;
		Vec3 a = t.boss.position();
		Vec3 b = t.muc.position();
		Vec3 h = Mau.huong(a, b);
		double toi = Math.hypot(b.x - a.x, b.z - a.z);
		for (double d = 1.5; d <= Math.min(18, toi + 6); d += 0.5) {
			Vec3 q = a.add(h.scale(d));
			if (Ve.ran(t.w, q.x, a.y + 1.2, q.z)) return t.loai.chieu.stream().filter(x -> x.ten().equals("Giậm Đất")).findFirst().orElse(c);
		}
		return c;
	}

	// ---------- Húc Điên Cuồng ----------
	/** Dạng 0 thẳng, 1 vòng, 2 nấn. Dùng khi ngaunhien hoặc pha bật. */
	static Chieu.Dien huc(Tran t) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(3);
		Rieng r = rieng(t);
		r.dam = false;
		r.cao = 0;
		ServerPlayer m = t.muc;
		String doan = null;
		int ben = 1;
		if (nn) {
			ben = t.rnd.nextBoolean() ? 1 : -1;
			if (m != null) {
				String ne = t.doan(m, "huong_ne").orElse("");
				if (ne.equals("trai") || ne.equals("phai")) {
					dang = 1;
					ben = ne.equals("phai") ? 1 : -1;
					doan = ne;
					noiNe(t, m, ne);
				}
				// Đuổi Riết: bám một người suốt hai chiêu liền
				if (t.tinhKhi() == TinhKhi.HUNG_HANG && t.uuTien == null) t.nhamUuTien(m, 1);
			}
		}
		r.ben = ben;
		int n = t.gd >= 2 ? 3 : 2;
		int d0 = dang;
		List<Chieu.Dien> cu = new ArrayList<>();
		List<Integer> bao = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			int b = d0 == 2 && i == n - 1 ? 34 : 22;
			cu.add(Mau.lao(t, 1, 18, 1.7, b, 0.95, CAM, ParticleTypes.CRIMSON_SPORE, p -> t.danh(p, 13, false), dam(t)));
			bao.add(Math.max(t.baoItNhat(), b));
		}
		Chieu.Dien d = new Chieu.Dien() {
			private int cuSo;
			private int k;
			private int vong;
			private Vec3 buoc = Vec3.ZERO;
			private Vec3 tam = Vec3.ZERO;
			private final List<Vec3> cung = new ArrayList<>();

			@Override
			public boolean tick(int i) {
				if (vong > 0) {
					vong--;
					t.boss.move(MoverType.SELF, buoc.add(0, -0.08, 0));
					t.nhinVe(new Vec3(tam.x, t.boss.getY(), tam.z));
					if (vong % 4 == 0) veCung();
					return true;
				}
				while (cuSo < n) {
					if (k == 0 && phaBat()) voi(t, r);
					if (nn) cao(t, r, d0 == 2 && cuSo == n - 1, k, bao.get(cuSo));
					Vec3 truoc = t.boss.position();
					boolean con = cu.get(cuSo).tick(k);
					if (r.dam) return false;
					if (con && k >= bao.get(cuSo) && phaBat() && t.boss.position().subtract(truoc).horizontal().length() > 0.2) {
						Cot c = chamCot(t, r);
						if (c != null) {
							c.vo = true;
							c.moc = t.tuoi + COT_LAI;
							goCot(t, c);
							Ve.hat(t.w, vun(Blocks.BASALT), giua(c.o).add(0, 2, 0), 60, 0.5, 1.5, 0.5, 0.1);
							Ve.vo(t.w, giua(c.o), Blocks.BASALT, 2, 0.6);
							dam(t).run();
							return false;
						}
					}
					if (con) {
						k++;
						return true;
					}
					cuSo++;
					k = 0;
					if (cuSo < n && d0 == 1 && t.muc != null) {
						batDauVong(t.muc);
						return true;
					}
				}
				return false;
			}

			/** Chạy vòng quanh người bị nhắm 60 độ về phía đã chọn rồi mới kẻ đường mới. */
			private void batDauVong(ServerPlayer p) {
				tam = p.position();
				Vec3 a = t.boss.position();
				double xa = Math.clamp(a.subtract(tam).horizontalDistance(), 6, 10);
				Vec3 truoc = Mau.huong(tam, a);
				Vec3 canh = new Vec3(-truoc.z, 0, truoc.x).scale(r.ben);
				cung.clear();
				for (int g = 0; g <= 60; g += 6) cung.add(tam.add(truoc.scale(Math.cos(Math.toRadians(g)) * xa)).add(canh.scale(Math.sin(Math.toRadians(g)) * xa)));
				buoc = cung.getLast().subtract(a).horizontal().scale(1.0 / VONG);
				vong = VONG;
				veCung();
				Ve.am(t.w, a, SoundEvents.HOGLIN_STEP, 2, 0.6);
			}

			private void veCung() {
				for (Vec3 q : cung) Ve.hat(t.w, Ve.bui(0xD32F2F, 1.6), q.add(0, 0.4, 0), 3, 0.2, 0);
			}

			@Override
			public void dut() {
				cu.forEach(Chieu.Dien::dut);
			}
		};
		return doan == null || m == null ? d : chamDoan(t, m, doan, d);
	}

	/** Lúc đường khoá hướng: người vừa đứng trước đá mà đã bước ngang thì boss nhận ra. */
	private static void voi(Tran t, Rieng r) {
		ServerPlayer m = t.muc;
		if (m == null || r.aiVet != m || r.vet.isEmpty()) return;
		Vec3 a = t.boss.position();
		Vec3 nay = m.position();
		if (coDa(t, r, a, nay)) return;
		for (Vec3 cu : r.vet) if (cu.distanceTo(nay) >= 1.5 && coDa(t, r, a, cu)) {
			t.noiPhu(Tran.LoiPhu.PHA_HUT);
			return;
		}
	}

	/** Nhịp cào đất: ba nhịp đều; Húc Nấn bốn nhịp, nhịp cuối chậm và nặng. */
	private static void cao(Tran t, Rieng r, boolean nan, int k, int bao) {
		int[] luc = nan ? new int[] {0, bao / 6, bao / 3, bao * 3 / 4} : new int[] {0, bao / 3, bao * 2 / 3};
		for (int j = 0; j < luc.length; j++) {
			if (k != luc[j]) continue;
			r.cao++;
			boolean nang = nan && j == 3;
			Ve.vo(t.w, t.boss.position(), Blocks.GRAVEL, nang ? 3 : 1.8, nang ? 0.4 : 0.9);
			Ve.hat(t.w, vun(Blocks.NETHERRACK), t.boss.position(), nang ? 40 : 16, 0.8, 0.2, 0.8, 0.1);
		}
	}

	/** Đòn giả Cào Hờ: chỉ hai nhịp cào, đường kẻ mờ và ngắn bằng nửa. Chỉ vẽ. */
	static void caoHo(Tran t, int i) {
		if (t.muc == null) return;
		Vec3 a = t.boss.position();
		Vec3 h = Mau.huong(a, t.muc.position());
		t.nhinVe(a.add(h).add(0, -0.6, 0));
		if (i == 0 || i == 8) {
			Ve.vo(t.w, a, Blocks.GRAVEL, 1.8, 0.9);
			Ve.hat(t.w, vun(Blocks.NETHERRACK), a, 16, 0.8, 0.2, 0.8, 0.1);
		}
		if (i % 4 == 0) Ve.duong(t.w, Ve.bui(0x8D5A4A, 0.6), a.add(0, 0.6, 0), a.add(h.scale(9)).add(0, 0.6, 0), 1.2);
	}

	// ---------- Giậm Đất ----------
	private static java.util.function.Consumer<ServerPlayer> hat(Tran t) {
		return p -> {
			t.danh(p, 11, false);
			Tran.day(p, new Vec3(0, 0.75, 0));
		};
	}

	/** Sóng chạy từ rìa ngoài thu về chân boss, nhảy vẫn là né. */
	static Chieu.Dien songVao(Tran t) {
		int bao = Mau.bao(t, 22);
		Set<UUID> da = new HashSet<>();
		java.util.function.Consumer<ServerPlayer> trung = hat(t);
		Vec3[] c = new Vec3[1];
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				c[0] = t.boss.position();
				vet.addAll(Ve.phapGiu(t, c[0], 11, SONG, bao));
			}
			if (i < bao) {
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(SONG, 1.8), c[0], 11);
				// đất rung từ xa tới
				if (i % 5 == 0) for (int g = 0; g < 4; g++) Ve.am(t.w, c[0].add(Mau.xoayNgang(new Vec3(11, 0, 0), 90 * g)), SoundEvents.WARDEN_HEARTBEAT, 1.2, 0.6);
				return true;
			}
			if (i == bao) {
				t.vungTay();
				Ve.am(t.w, c[0], SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6);
			}
			double r = 11 - (i - bao) * 0.55;
			Ve.vong(t.w, vun(Blocks.NETHERRACK), c[0], r);
			if (i % 2 == 0) Ve.vong(t.w, Ve.bui(SONG, 1.8), c[0].add(0, 0.25, 0), r);
			for (ServerPlayer p : t.trong(c[0], r + 0.9)) {
				double xa = Math.hypot(p.getX() - c[0].x, p.getZ() - c[0].z);
				double cao = p.getY() - Ve.san(t.w, p.getX(), p.getY(), p.getZ());
				if (xa > r - 0.5 && cao < 0.45 && da.add(p.getUUID())) trung.accept(p);
			}
			return r - 0.55 > 0;
		});
	}

	/** Hai vòng cách nhau 24 tick, chung danh sách đã trúng. */
	static Chieu.Dien songDoi(Tran t) {
		Set<UUID> da = new HashSet<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int i = 0; i < 2; i++) ds.add(Mau.song(t, () -> t.boss.position(), 11, 22, 0.55, SONG, vun(Blocks.NETHERRACK), hat(t), da));
		Chieu.Dien noi = Mau.noi(ds, 24);
		List<Entity> vet = new ArrayList<>();
		return Mau.coDut(i -> {
			if (i == 0) {
				vet.addAll(Ve.phapGiu(t, t.boss.position(), 3.4, SONG, 24));
				Ve.vong(t.w, Ve.bui(SONG, 1.8), t.boss.position(), 3.4);
			}
			if (i == 0 || i == 8) Ve.am(t.w, t.boss.position(), SoundEvents.RAVAGER_STEP, 3, 0.5);
			return noi.tick(i);
		}, () -> {
			noi.dut();
			vet.forEach(t::boVat);
		});
	}

	// ---------- Gầm Thét ----------
	/** Chọn dạng và người bị chặn (thói quen đứng xa thắng số bốc). */
	static int dangGam(Tran t) {
		int dang = t.bienThe(3);
		Rieng r = rieng(t);
		ServerPlayer quen = hayDungXa(t);
		r.chan = quen != null ? quen : t.muc;
		return quen != null ? 2 : dang;
	}

	/** Chỗ mọc Cận Vệ: dạng 1 kẹp hai bên nhóm, dạng 2 sau lưng người bị nhắm. */
	static List<Vec3> choVe(Tran t, int so, int dang) {
		Vec3 b = t.boss.position();
		Vec3 g = Vec3.ZERO;
		for (ServerPlayer p : t.gan) g = g.add(p.position().scale(1.0 / t.gan.size()));
		ServerPlayer m = rieng(t).chan;
		if (dang == 2 && m != null) g = m.position();
		Vec3 h = Mau.huong(b, g);
		Vec3 ngang = Mau.xoayNgang(h, 90);
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) {
			int ben = i % 2 == 0 ? 1 : -1;
			Vec3 x = dang == 1 ? g.add(ngang.scale(4 * ben)).add(h.scale(1.5 * (i / 2)))
				: g.add(h.scale(3.5 + i / 2)).add(ngang.scale(1.2 * ben));
			x = Mau.nen(t, x);
			ra.add(t.w.noCollision(net.minecraft.world.entity.EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z)) ? x : b);
		}
		if (dang == 2 && !ra.isEmpty()) Ve.am(t.w, ra.getFirst(), SoundEvents.HOGLIN_AMBIENT, 3, 0.7);
		return ra;
	}

	// ---------- Dung Nham Tràn ----------
	/** Dạng 1 so le, 2 móng ngựa; trả null là dạng gốc (nan quạt). */
	static Chieu.@Nullable Dien lanDungNham(Tran t) {
		int dang = t.bienThe(3);
		ServerPlayer m = t.muc != null ? t.muc : t.gan.isEmpty() ? null : t.gan.getFirst();
		boolean lui = ngauNhien() && m != null && t.doan(m, "huong_ne").orElse("").equals("lui");
		if (lui) {
			dang = 2;
			noiNe(t, m, "lui");
		} else if (nhomHay(t, "tan")) dang = 0;
		if (dang == 0 || m == null) return null;
		Rieng r = rieng(t);
		Vec3 a = t.boss.position();
		List<Vec3> o = new ArrayList<>();
		double bk;
		if (dang == 1) {
			bk = 1.5;
			int so = 0;
			for (ServerPlayer p : t.gan) {
				if (so++ >= 3) break;
				Vec3 h = Mau.huong(a, p.position());
				Vec3 ngang = Mau.xoayNgang(h, 90);
				for (int i = 1; i <= 6; i++) o.add(Mau.nen(t, a.add(h.scale(i * 2.4)).add(ngang.scale(i % 2 == 0 ? 1.6 : -1.6))));
			}
		} else {
			bk = 1.2;
			Vec3 c = m.position();
			Vec3 truoc = Mau.huong(c, a);
			// hở trái, phải hoặc sau; người hay lùi thì bịt phía sau
			int ho = t.rnd.nextInt(lui ? 2 : 3);
			r.ho = ho == 2 ? truoc.scale(-1) : new Vec3(-truoc.z, 0, truoc.x).scale(ho == 0 ? 1 : -1);
			for (int k = 0; k < 12; k++) {
				Vec3 h = Mau.xoayNgang(r.ho, 30 * k);
				if (h.dot(r.ho) < 0.7) o.add(Mau.nen(t, c.add(h.scale(3.5))));
			}
		}
		r.o = o;
		Map<UUID, Integer> lan = new HashMap<>();
		Chieu.Dien vung = Mau.vung(t, o, bk, 22, 80, 12, LUA, ParticleTypes.FLAME, x -> {
			Integer cu = lan.put(x.getUUID(), t.tuoi);
			if (cu != null && cu == t.tuoi) return; // các ô chồng nhau: mỗi nhịp một lần
			if (t.danh(x, 5, true)) x.igniteForSeconds(2);
		});
		Chieu.Dien d = Mau.nenRoi(t, vung, 30);
		return lui ? chamDoan(t, m, "lui", d) : d;
	}

	// ---------- Đại Địa Chấn ----------
	/** Dạng 1 trượt, 2 vành; trả null là dạng gốc (giáng đứng). */
	static Chieu.@Nullable Dien daiDiaChan(Tran t) {
		int dang = t.bienThe(3);
		if (nhomHay(t, "chum")) dang = 1;
		rieng(t).truot = dang == 1;
		if (dang == 0) return null;
		boolean truot = dang == 1;
		int bao = Mau.bao(t, 28);
		int khoa = truot ? 20 : 8;
		return new Chieu.Dien() {
			private final List<Entity> vetBao = new ArrayList<>();
			private Vec3 c = Vec3.ZERO;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					Ve.am(t.w, t.boss.position(), SoundEvents.HOGLIN_ANGRY, 3, 0.5);
					Ve.hat(t.w, ParticleTypes.CLOUD, t.boss.position(), 40, 1, 0.2);
				}
				if (i >= 8 && i <= khoa && (i == 8 || truot)) c = Mau.nen(t, t.muc == null ? t.boss.position() : t.muc.position());
				if (i >= 8 && i < khoa && i % 2 == 0) Ve.vong(t.w, Ve.bui(VANG, 2), c, 4.6);
				if (i == khoa) {
					vetBao.addAll(Ve.phapGiu(t, c, 4.6, DO, bao));
					if (!truot) vetBao.addAll(Ve.phapGiu(t, c, 2, TOI, bao));
					else Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 2, 0.5);
				}
				if (i >= khoa && i % 4 == 0) {
					if (truot) Ve.vong(t.w, Ve.bui(DO, 2), c, 4.6 * (1 - 0.7 * (i - khoa) / bao));
					else {
						Ve.vong(t.w, Ve.bui(DO, 2), c, 4.6);
						Ve.vong(t.w, Ve.bui(TOI, 2), c, 2);
						Ve.vong(t.w, Ve.bui(TOI, 2), c, 1);
					}
				}
				if (i < khoa + bao) return true;
				if (t.trong(c)) t.boss.teleportTo(c.x, c.y, c.z);
				t.an(false);
				Ve.hat(t.w, ParticleTypes.EXPLOSION, c.add(0, 0.5, 0), 6, 1.8, 0);
				Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
				for (ServerPlayer p : t.trong(c, 4.6)) {
					if (!truot && Math.hypot(p.getX() - c.x, p.getZ() - c.z) < 2) continue;
					t.danh(p, 15, false);
					Tran.day(p, Mau.huong(c, p.position()).scale(0.7).add(0, 0.6, 0));
				}
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
				vetBao.forEach(t::boVat);
			}
		};
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, java.util.function.IntConsumer ve) {
		int[] i = {0};
		t.nen(k -> {
			if (t.boss == null || t.choangTho <= 0) {
				rieng(t).cham = false;
				return false;
			}
			ve.accept(i[0]++);
			return true;
		});
	}

	static void thoChan(Tran t) {
		rieng(t).cham = true;
		trongLucTho(t, i -> {
			if (i % 5 == 0) Ve.hat(t.w, vun(Blocks.NETHERRACK), t.boss.position().add(0, 0.2, 0), 14, 0.9, 0.05, 0.9, 0);
			// tiếng thở phì thưa dần
			if (i == 0 || i == 12 || i == 30 || i == 54 || i == 86) Ve.am(t.w, t.boss.position(), SoundEvents.HOGLIN_AMBIENT, 2, 0.5);
		});
	}

	static void thoHuc(Tran t) {
		float y = t.boss.getYRot();
		trongLucTho(t, i -> {
			t.boss.setYHeadRot(y + (i / 5 % 2 == 0 ? 35 : -35));
			if (i % 13 == 0) {
				Ve.vo(t.w, t.boss.position(), Blocks.GRAVEL, 1.2, 1.2);
				Ve.hat(t.w, vun(Blocks.GRAVEL), t.boss.position(), 8, 0.9, 0.05, 0.9, 0);
			}
		});
	}

	static void thoNham(Tran t) {
		trongLucTho(t, i -> {
			t.boss.setXRot(40);
			if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.SMOKE, t.bung(), 8, 0.9, 0.02);
			if (i % 20 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.LAVA_EXTINGUISH, 1.5, 0.7);
		});
	}

	static boolean quayCham(Tran t) {
		return t.choangTho > 0 && t.rieng instanceof Rieng r && r.cham && t.tuoi % 4 == 0;
	}
}
