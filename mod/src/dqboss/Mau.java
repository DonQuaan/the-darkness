package dqboss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Khuôn chiêu dùng chung. Mọi khuôn đều báo trước ít nhất Tran.baoItNhat() tick rồi mới gây sát thương. */
final class Mau {
	static final int BAO_IT_NHAT = 16;

	private Mau() {}

	static int bao(Tran t, int b) {
		int ra = Math.max(t.baoItNhat(), b);
		t.ghiBao(ra);
		return ra;
	}

	private static void tieng(Tran t, Vec3 c, int i, int bao) {
		if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
	}

	// ---------- Vị trí ----------
	/** Dưới chân từng người, kèm n chỗ ngẫu nhiên quanh mỗi người. */
	static List<Vec3> chan(Tran t, int n, double xa) {
		List<Vec3> ra = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			ra.add(nen(t, p.position()));
			for (int i = 0; i < n; i++) ra.add(nen(t, quanh(t, p.position(), 2.5, xa)));
		}
		return ra;
	}

	static Vec3 quanh(Tran t, Vec3 c, double tu, double den) {
		double g = t.rnd.nextDouble() * Math.PI * 2;
		double r = tu + t.rnd.nextDouble() * (den - tu);
		return c.add(Math.cos(g) * r, 0, Math.sin(g) * r);
	}

	/** Mặt sàn; dưới nước thì giữ nguyên độ cao. */
	static Vec3 nen(Tran t, Vec3 c) {
		if (t.loai.kieu == LoaiBoss.Kieu.BOI) return c;
		return t.loai.kieu == LoaiBoss.Kieu.BAY && t.loai.laDuLieu() ? nenSau(t.w, c) : Ve.tren(t.w, c);
	}

	/**
	 * Boss dữ liệu bay lượn cao hơn người tới 7,5 khối, quá một tầm dò: dò tiếp tầm dưới cho trận pháp nằm trên đất, không treo giữa trời.
	 * Lôi Điểu là boss gốc, giữ tầm dò cũ: chỗ vòng nổ của nó không được đổi khi mọi công tắc 2.0 tắt.
	 */
	static Vec3 nenSau(ServerLevel w, Vec3 c) {
		Vec3 o = Ve.tren(w, c);
		if (coSan(w, o)) return o;
		Vec3 duoi = Ve.tren(w, c.add(0, -8, 0));
		return coSan(w, duoi) ? duoi : o;
	}

	private static boolean coSan(ServerLevel w, Vec3 c) {
		return Ve.ran(w, c.x, c.y - 0.2, c.z);
	}

	static Vec3 huong(Vec3 a, Vec3 b) {
		Vec3 v = b.subtract(a).horizontal();
		return v.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : v.normalize();
	}

	static Vec3 xoayNgang(Vec3 v, double doGoc) {
		return v.yRot((float) Math.toRadians(doGoc));
	}

	// ---------- Ghép ----------
	/** Diễn như tick, bị cắt thì chạy dut. */
	static Chieu.Dien coDut(Chieu.Dien tick, Runnable dut) {
		return new Chieu.Dien() {
			@Override
			public boolean tick(int t) {
				return tick.tick(t);
			}

			@Override
			public void dut() {
				dut.run();
			}
		};
	}

	/** Vệt báo ghi trong v đi cùng chiêu: chiêu bị cắt thì gỡ ngay, không để lại vòng báo của đòn sẽ không nổ. */
	static Chieu.Dien coVet(Tran tr, List<Entity> v, Chieu.Dien tick) {
		return coDut(tick, () -> {
			v.forEach(tr::boVat);
			v.clear();
		});
	}

	/** Các phần nối nhau, phần thứ i bắt đầu ở tick i x cach. */
	static Chieu.Dien noi(List<Chieu.Dien> ds, int cach) {
		boolean[] het = new boolean[ds.size()];
		return new Chieu.Dien() {
			@Override
			public boolean tick(int t) {
				boolean con = false;
				for (int i = 0; i < het.length; i++) {
					if (het[i]) continue;
					if (t < i * cach || ds.get(i).tick(t - i * cach)) con = true;
					else het[i] = true;
				}
				return con;
			}

			@Override
			public void dut() {
				ds.forEach(Chieu.Dien::dut);
			}
		};
	}

	/** Cho d chạy nền, boss chỉ bận giu tick. */
	static Chieu.Dien nenRoi(Tran tr, Chieu.Dien d, int giu) {
		return t -> {
			if (t == 0) tr.nen(d);
			return t < giu;
		};
	}

	// ---------- Vòng nổ ----------
	static Chieu.Dien vongNo(Tran tr, List<Vec3> tam, double r, int baoTruoc, int rgb, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		return vongNo(tr, tam, r, baoTruoc, rgb, no, trung, new HashSet<>());
	}

	/** da: danh sách "đã trúng" dùng chung cho nhiều đợt của một lượt chiêu. */
	static Chieu.Dien vongNo(Tran tr, List<Vec3> tam, double r, int baoTruoc, int rgb, Consumer<Vec3> no, Consumer<ServerPlayer> trung, Set<UUID> da) {
		int bao = bao(tr, baoTruoc);
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			if (t < bao) {
				for (Vec3 c : tam) {
					if (t == 0) vet.addAll(Ve.phapGiu(tr, c, r, rgb, bao + 1));
					if (t % 5 == 0) Ve.vong(tr.w, Ve.bui(rgb, 1.3), c, r * (1 - 0.75 * t / bao));
				}
				if (!tam.isEmpty()) tieng(tr, tam.getFirst(), t, bao);
				return true;
			}
			for (Vec3 c : tam) {
				no.accept(c);
				for (ServerPlayer p : tr.trong(c, r)) if (da.add(p.getUUID())) trung.accept(p);
			}
			return false;
		});
	}

	/** Hàng vòng nổ chạy dọc theo một hướng từ a. */
	static Chieu.Dien hangNo(Tran tr, Vec3 a, Vec3 huong, int so, double cachO, double r, int bao, int cachTick, int rgb, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int i = 1; i <= so; i++) ds.add(vongNo(tr, List.of(nen(tr, a.add(huong.scale(cachO * i)))), r, bao, rgb, no, trung));
		return noi(ds, cachTick);
	}

	// ---------- Vùng ở lại ----------
	/** Vùng độc, lửa...: báo trước, rồi cứ nhip tick lại cham người đứng trong. Nên chạy bằng nenRoi. */
	static Chieu.Dien vung(Tran tr, List<Vec3> tam, double r, int baoTruoc, int lau, int nhip, int rgb, ParticleOptions hat, Consumer<ServerPlayer> cham) {
		int bao = bao(tr, baoTruoc);
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			for (Vec3 c : tam) {
				if (t == 0) vet.addAll(Ve.phapGiu(tr, c, r, rgb, bao + lau));
				if (t < bao) {
					if (t % 5 == 0) Ve.vong(tr.w, Ve.bui(rgb, 1.2), c, r);
					continue;
				}
				if (t % 4 == 0) Ve.hat(tr.w, hat, c.add(0, 0.5, 0), (int) (r * 5), r * 0.5, 0.35, r * 0.5, 0.01);
				if ((t - bao) % nhip == 0) for (ServerPlayer p : tr.trong(c, r)) cham.accept(p);
			}
			if (t < bao && !tam.isEmpty()) tieng(tr, tam.getFirst(), t, bao);
			return t < bao + lau;
		});
	}

	// ---------- Sóng lan ----------
	/** Vòng sóng lan trên mặt đất, nhảy lên là né được. */
	static Chieu.Dien song(Tran tr, Supplier<Vec3> goc, double rMax, int baoTruoc, double toc, int rgb, ParticleOptions hat, Consumer<ServerPlayer> trung) {
		return song(tr, goc, rMax, baoTruoc, toc, rgb, hat, trung, new HashSet<>());
	}

	/** da: danh sách "đã trúng" dùng chung cho nhiều vòng của một lượt chiêu. */
	static Chieu.Dien song(Tran tr, Supplier<Vec3> goc, double rMax, int baoTruoc, double toc, int rgb, ParticleOptions hat, Consumer<ServerPlayer> trung, Set<UUID> da) {
		int bao = bao(tr, baoTruoc);
		Vec3[] c = new Vec3[1];
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			if (t == 0) {
				c[0] = goc.get();
				vet.addAll(Ve.phapGiu(tr, c[0], 2.2, rgb, bao));
			}
			if (t < bao) {
				if (t % 4 == 0) Ve.vong(tr.w, Ve.bui(rgb, 1.8), c[0], 2.4 - 1.6 * t / bao);
				tieng(tr, c[0], t, bao);
				return true;
			}
			if (t == bao) {
				tr.vungTay();
				Ve.am(tr.w, c[0], SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6);
			}
			double r = 1 + (t - bao) * toc;
			Ve.vong(tr.w, hat, c[0], r);
			if (t % 2 == 0) Ve.vong(tr.w, Ve.bui(rgb, 1.8), c[0].add(0, 0.25, 0), r);
			for (ServerPlayer p : tr.trong(c[0], r + 0.5)) {
				double xa = Math.hypot(p.getX() - c[0].x, p.getZ() - c[0].z);
				double cao = p.getY() - Ve.san(tr.w, p.getX(), p.getY(), p.getZ());
				if (xa > r - 0.9 && cao < 0.45 && da.add(p.getUUID())) trung.accept(p);
			}
			return r < rMax;
		});
	}

	// ---------- Lao ----------
	/** Boss chạy di bước rồi còn quét quanh thân: kẻ vệt đúng tới chỗ xa nhất còn trúng, rộng đúng tầm trúng hai bên. */
	static double daiLao(int di, double toc, double rong) {
		return di * toc + rong + 0.5;
	}

	static Entity vetLao(Tran tr, Vec3 a, Vec3 h, int di, double toc, double rong, int rgb, int song) {
		return tr.vatBao(Ve.dai(tr.w, a, Ve.yaw(h), daiLao(di, toc, rong), (rong + 0.5) * 2, rgb), song);
	}

	/** Đâm vào khối: mất hơn hai phần ba bước đi. Boss bơi, bay lao dốc thì tính cả chiều cao, không thì cú bổ thẳng xuống bị coi là đâm tường. */
	static boolean dam(Vec3 a, Vec3 b, double toc, boolean ngang) {
		Vec3 d = b.subtract(a);
		return (ngang ? d.horizontal() : d).length() < toc * 0.35;
	}

	/** Boss đi bộ, và cả 12 boss gốc (đường lao của Lôi Điểu, Hải Vương không được đổi), chỉ so độ dời ngang. */
	static boolean soNgang(LoaiBoss l) {
		return l.kieu == LoaiBoss.Kieu.BO || !l.laDuLieu();
	}

	/** Sàn phía trước thấp hơn chân boss quá chừng này khối thì là vực, không phải bậc hay dốc. */
	static final int VUC = 4;

	/**
	 * Bước tới toi là hết sàn: cả tâm thân lẫn mép trước đều không có khối đỡ. Xét cả mép trước để boss vẫn lướt qua được khe hẹp hơn nửa thân.
	 * toi: chỗ chân sau bước kế; h: hướng lao đã chuẩn hoá; nua: nửa bề ngang thân; ran: ô ở điểm ấy có va chạm không.
	 */
	static boolean hetSan(Vec3 toi, Vec3 h, double nua, Predicate<Vec3> ran) {
		for (Vec3 c : List.of(toi, toi.add(h.scale(nua)))) for (int i = -1; i <= VUC + 1; i++) if (ran.test(c.add(0, -i, 0))) return false;
		return true;
	}

	/** Boss dữ liệu đi bộ sắp lao ra khỏi mép vực. Boss bay, bơi và 12 boss gốc không xét: đường lao của boss gốc không được đổi khi công tắc 2.0 tắt. */
	static boolean toiMep(Tran t, Vec3 h, double toc) {
		if (t.loai.kieu != LoaiBoss.Kieu.BO || !t.loai.laDuLieu()) return false;
		return hetSan(t.boss.position().add(h.scale(toc)), h, t.boss.getBbWidth() / 2, c -> Ve.ran(t.w, c.x, c.y, c.z));
	}

	/** Lao theo đường kẻ sẵn, lặp soLan; boss dữ liệu đi bộ tới mép vực thì dừng như đâm tường. tuong chạy khi lượt lao bị chặn (true = dừng chuỗi). */
	static Chieu.Dien lao(Tran tr, int soLan, double dai, double rong, int baoTruoc, double toc, int rgb, @Nullable ParticleOptions vet, Consumer<ServerPlayer> trung, @Nullable Runnable tuong) {
		return lao(tr, soLan, dai, rong, baoTruoc, toc, rgb, vet, trung, tuong, h -> h, rgb);
	}

	/** doiHuong sửa hướng đã khoá; rgbNhay khác rgb thì đường báo nhấp nháy hai màu. */
	static Chieu.Dien lao(Tran tr, int soLan, double dai, double rong, int baoTruoc, double toc, int rgb, @Nullable ParticleOptions vet, Consumer<ServerPlayer> trung, @Nullable Runnable tuong, java.util.function.UnaryOperator<Vec3> doiHuong, int rgbNhay) {
		int bao = bao(tr, baoTruoc);
		int di = (int) Math.ceil(dai / toc);
		int vongMot = bao + di + 6;
		return new Chieu.Dien() {
			private Vec3 h = Vec3.ZERO;
			private final Set<UUID> da = new HashSet<>();
			private @Nullable Entity vetBao;
			private boolean dung;

			@Override
			public boolean tick(int t) {
				int k = t % vongMot;
				if (t >= vongMot * soLan || tr.muc == null && k == 0) return false;
				if (k == 0) {
					da.clear();
					dung = false;
					Vec3 a = tr.boss.position();
					h = tr.loai.kieu == LoaiBoss.Kieu.BO ? huong(a, tr.muc.position()) : tr.muc.position().add(0, tr.loai.kieu == LoaiBoss.Kieu.BOI ? 0 : 0.2, 0).subtract(a).normalize();
					h = doiHuong.apply(h);
					if (tr.loai.kieu == LoaiBoss.Kieu.BO) vetBao = vetLao(tr, a, h, di, toc, rong, rgb, bao + di);
					Ve.am(tr.w, a, SoundEvents.WARDEN_ANGRY, 1.2, 1.4);
				}
				Vec3 a = tr.boss.position();
				tr.nhinVe(a.add(h));
				if (k < bao) {
					if (k % 4 == 0) Ve.duong(tr.w, Ve.bui(k / 4 % 2 == 0 ? rgb : rgbNhay, 1.5), a.add(0, 0.6, 0), a.add(h.scale(daiLao(di, toc, rong))).add(0, 0.6, 0), 1);
					tieng(tr, a, k, bao);
					return true;
				}
				if (dung || k >= bao + di) return true;
				if (k == bao) {
					tr.vungTay();
					Ve.am(tr.w, a, SoundEvents.RAVAGER_ROAR, 1.3, 1.2);
				}
				boolean mep = toiMep(tr, h, toc);
				if (!mep) tr.boss.move(MoverType.SELF, h.scale(toc).add(0, tr.loai.kieu == LoaiBoss.Kieu.BO ? -0.08 : 0, 0));
				Vec3 b = tr.boss.position();
				if (vet != null) Ve.hat(tr.w, vet, b.add(0, 0.5, 0), 8, rong * 0.5, 0.4, rong * 0.5, 0.03);
				tr.tqVung();
				for (ServerPlayer p : tr.gan) {
					double cao = p.getY() - b.y;
					if (p.position().subtract(b).horizontal().length() < rong + 0.5 && cao > -2.5 && cao < tr.boss.getBbHeight() + 0.5 && da.add(p.getUUID())) {
						trung.accept(p);
						Tran.day(p, h.horizontal().scale(0.9).add(0, 0.45, 0));
					}
				}
				if (mep || k > bao + 1 && dam(a, b, toc, soNgang(tr.loai))) {
					dung = true;
					if (tuong != null) {
						tuong.run();
						return false;
					}
				}
				return true;
			}

			@Override
			public void dut() {
				if (vetBao != null) tr.boVat(vetBao);
			}
		};
	}

	// ---------- Khối che tia ----------
	/** Dò che chắn ở ngang ngực người: tường cao hai khối che được, bậc thềm hay khối thấp một ô thì không. */
	static final double CAO_CHE = 1.1;

	/** Chỗ đầu tiên đường từ a tới b chạm khối; null là đường thoáng. a nằm sẵn trong khối (boss ép sát vách) thì khối ấy không tính là che. */
	static @Nullable Vec3 chamKhoi(BlockGetter w, Vec3 a, Vec3 b) {
		BlockHitResult h = w.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		return h.getType() == HitResult.Type.MISS || h.isInside() ? null : h.getLocation();
	}

	/** Có khối chắn giữa gốc tia (tính ở chân) và người không. Chỉ hỏi khi DlTran.cheChan. */
	private static boolean biChe(Tran tr, Vec3 goc, ServerPlayer p) {
		Vec3 b = p.position().add(0, CAO_CHE, 0);
		return Ve.nap(tr.w, b.x, b.z) && chamKhoi(tr.w, goc.add(0, CAO_CHE, 0), b) != null;
	}

	/** Tia từ goc theo hướng ngang h đi được bao xa trước khi chạm khối, không quá dai: để vẽ tia dừng ở đúng chỗ bị chắn. */
	private static double tamTia(Tran tr, Vec3 goc, Vec3 h, double dai) {
		Vec3 a = goc.add(0, CAO_CHE, 0), b = a.add(h.scale(dai));
		Vec3 o = Ve.nap(tr.w, b.x, b.z) ? chamKhoi(tr.w, a, b) : null;
		return o == null ? dai : a.distanceTo(o);
	}

	// ---------- Tia thẳng ----------
	/** Các vệt cắt thẳng: goc[i] đi theo yaw[i], báo trước bằng dải màu rồi chém cả vệt trong một tick. */
	static Chieu.Dien tiaThang(Tran tr, Supplier<List<Vec3[]>> vet, double dai, double rong, int baoTruoc, int rgb, ParticleOptions hat, Runnable tieng, Consumer<ServerPlayer> trung) {
		return tiaThang(tr, vet, dai, rong, baoTruoc, rgb, hat, tieng, trung, new HashSet<>());
	}

	/** da: danh sách "đã trúng" dùng chung cho nhiều đợt của một lượt chiêu. */
	static Chieu.Dien tiaThang(Tran tr, Supplier<List<Vec3[]>> vet, double dai, double rong, int baoTruoc, int rgb, ParticleOptions hat, Runnable tieng, Consumer<ServerPlayer> trung, Set<UUID> da) {
		int bao = bao(tr, baoTruoc);
		List<Vec3[]> v = new ArrayList<>();
		List<Entity> dien = new ArrayList<>();
		return coVet(tr, dien, t -> {
			if (t == 0) {
				v.addAll(vet.get());
				for (Vec3[] x : v) dien.add(tr.vatBao(Ve.dai(tr.w, x[0], Ve.yaw(x[1]), dai, rong * 2, rgb), bao + 3));
			}
			if (t < bao) {
				if (t % 5 == 0) for (Vec3[] x : v) Ve.duong(tr.w, Ve.bui(rgb, 1.2), x[0].add(0, 0.5, 0), x[0].add(x[1].scale(dai)).add(0, 0.5, 0), 1.6);
				if (!v.isEmpty()) tieng(tr, v.getFirst()[0], t, bao);
				return true;
			}
			tieng.run();
			tr.vungTay();
			tr.tqVung();
			boolean che = DlTran.cheChan(tr);
			for (Vec3[] x : v) {
				double xa = che ? tamTia(tr, x[0], x[1], dai) : dai;
				Ve.duong(tr.w, hat, x[0].add(0, 1.1, 0), x[0].add(x[1].scale(xa)).add(0, 1.1, 0), 1);
				for (ServerPlayer p : tr.gan) {
					Vec3 q = p.position().subtract(x[0]);
					double doc = q.x * x[1].x + q.z * x[1].z;
					double ngang = Math.abs(q.x * x[1].z - q.z * x[1].x);
					if (doc > -0.5 && doc < dai && ngang < rong + 0.3 && Math.abs(q.y) < 5 && !(che && biChe(tr, x[0], p)) && da.add(p.getUUID())) trung.accept(p);
				}
			}
			return false;
		});
	}

	// ---------- Tia xoay ----------
	/** Chùm tia quét quanh boss như kim đồng hồ. */
	static Chieu.Dien tiaXoay(Tran tr, int soTia, double dai, int baoTruoc, int lau, double doMoiTick, int rgb, ParticleOptions hat, Consumer<ServerPlayer> trung) {
		return tiaXoay(tr, soTia, dai, baoTruoc, lau, doMoiTick, rgb, hat, 360.0 / soTia, k -> 1, trung);
	}

	/** lech: góc giữa hai tia liền nhau; quay(k): chiều quay ở tick k sau báo (1, -1, hoặc 0: dừng, tia trắng, không gây sát thương). */
	static Chieu.Dien tiaXoay(Tran tr, int soTia, double dai, int baoTruoc, int lau, double doMoiTick, int rgb, ParticleOptions hat, double lech, java.util.function.IntToDoubleFunction quay, Consumer<ServerPlayer> trung) {
		return tiaXoay(tr, soTia, dai, baoTruoc, lau, doMoiTick, rgb, hat, lech, quay, trung, (t, goc, chieu) -> {});
	}

	/** Vẽ thêm theo chùm tia: tick của chiêu, góc tia đầu, chiều quay đã bốc. */
	interface VeTia {
		void ve(int t, double goc, int chieu);
	}

	static Chieu.Dien tiaXoay(Tran tr, int soTia, double dai, int baoTruoc, int lau, double doMoiTick, int rgb, ParticleOptions hat, double lech, java.util.function.IntToDoubleFunction quay, Consumer<ServerPlayer> trung, VeTia them) {
		int bao = bao(tr, baoTruoc);
		List<Entity> v = new ArrayList<>();
		Map<UUID, Integer> da = new HashMap<>();
		double[] g = {tr.rnd.nextDouble() * 360};
		int chieu = tr.rnd.nextBoolean() ? 1 : -1;
		return new Chieu.Dien() {
			@Override
			public boolean tick(int t) {
				Vec3 c = tr.boss.position();
				if (t == 0) for (int i = 0; i < soTia; i++) v.add(tr.vatBao(Ve.dai(tr.w, c, (float) (g[0] + i * lech), dai, 1, rgb), bao + lau + 1));
				double q0 = t >= bao ? quay.applyAsDouble(t - bao) : 1;
				if (t >= bao) g[0] += doMoiTick * chieu * q0 * Math.min(1, (t - bao + 1) / 15.0);
				else tieng(tr, c, t, bao);
				boolean che = t >= bao && DlTran.cheChan(tr);
				for (int i = 0; i < soTia; i++) {
					double y = g[0] + i * lech;
					Vec3 h = Vec3.directionFromRotation(0, (float) y);
					Entity e = v.get(i);
					e.setPos(c.x, c.y + 0.1, c.z);
					e.setYRot((float) Mth.wrapDegrees(y + 180));
					if (t < bao) continue;
					tr.tqVung();
					double xa = che && t % 2 == 0 ? tamTia(tr, c, h, dai) : dai;
					if (t % 2 == 0) for (double d = 1.5; d < xa; d += 1.3) Ve.hat(tr.w, q0 == 0 ? Ve.bui(0xFFFFFF, 1.4) : hat, c.add(h.scale(d)).add(0, 0.7, 0), 1, 0.08, 0);
					if (q0 == 0) continue;
					for (ServerPlayer p : tr.gan) {
						Vec3 q = p.position().subtract(c);
						double doc = q.x * h.x + q.z * h.z;
						double ngang = Math.abs(q.x * h.z - q.z * h.x);
						if (doc > 0.5 && doc < dai && ngang < 0.75 && q.y > -2 && q.y < 2.2 && t - da.getOrDefault(p.getUUID(), -99) >= 15 && !(che && biChe(tr, c, p))) {
							da.put(p.getUUID(), t);
							trung.accept(p);
						}
					}
				}
				if (t == bao) Ve.am(tr.w, c, SoundEvents.BEACON_ACTIVATE, 2, 1.5);
				them.ve(t, g[0], chieu);
				return t < bao + lau;
			}

			@Override
			public void dut() {
				v.forEach(tr::boVat);
			}
		};
	}

	// ---------- Hút ----------
	/** Hút mọi người về tâm rồi nổ. Chạy ngược ra ngoài là thoát. */
	static Chieu.Dien hut(Tran tr, Supplier<Vec3> tam, double r, int baoTruoc, int lau, double luc, double rNo, int rgb, ParticleOptions hat, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		int bao = bao(tr, baoTruoc);
		Vec3[] c = new Vec3[1];
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			if (t == 0) {
				c[0] = tam.get();
				vet.addAll(Ve.phapGiu(tr, c[0], rNo, rgb, bao + lau));
			}
			if (t < bao) {
				if (t % 4 == 0) Ve.vong(tr.w, Ve.bui(rgb, 1.6), c[0], r);
				tieng(tr, c[0], t, bao);
				return true;
			}
			if (t < bao + lau) {
				if (t % 3 == 0) {
					for (int i = 0; i < 10; i++) {
						Vec3 a = quanh(tr, c[0], r * 0.5, r).add(0, 0.3 + tr.rnd.nextDouble() * 1.5, 0);
						Vec3 v = c[0].add(0, 1, 0).subtract(a).scale(0.12);
						tr.w.sendParticles(hat, true, true, a.x, a.y, a.z, 0, v.x, v.y, v.z, 1);
					}
					Ve.vong(tr.w, Ve.bui(rgb, 1.5), c[0], rNo);
				}
				if (t % 10 == 0) Ve.am(tr.w, c[0], SoundEvents.BEACON_AMBIENT, 2, 0.5 + 0.02 * (t - bao));
				if (t % 4 == 0) for (ServerPlayer p : tr.trong(c[0], r)) {
					Vec3 v = c[0].subtract(p.position());
					if (v.length() > 1) Tran.day(p, p.getKnownMovement().scale(0.5).add(v.normalize().multiply(luc, luc * 0.4, luc)).add(0, p.onGround() ? 0.06 : 0, 0));
				}
				return true;
			}
			no.accept(c[0]);
			for (ServerPlayer p : tr.trong(c[0], rNo)) trung.accept(p);
			return false;
		});
	}

	// ---------- Vòng an toàn ----------
	/** Cách vòng trôi: lúc nào đi, hướng đổi ra sao, vẽ thêm gì (k: số tick từ lúc hết báo, âm là đang báo). */
	interface Troi {
		default boolean di(int k) {
			return true;
		}

		default Vec3 xoay(Vec3 h) {
			return h;
		}

		default void ve(int k, List<Vec3> vong, List<Vec3> huong) {}
	}

	/** Cả sân sắp ăn đòn, chỉ vòng sáng là chỗ trốn. diChuyen: vòng trôi dần (tick -> độ dời). */
	static Chieu.Dien anToan(Tran tr, int soVong, double r, int baoTruoc, int lau, int nhip, int rgbVong, String loi, ParticleOptions nen, @Nullable Vec3 troi, Consumer<ServerPlayer> trung, Consumer<ServerPlayer> an) {
		return anToan(tr, soVong, r, baoTruoc, lau, nhip, rgbVong, loi, nen, troi, trung, an, new Troi() {});
	}

	static Chieu.Dien anToan(Tran tr, int soVong, double r, int baoTruoc, int lau, int nhip, int rgbVong, String loi, ParticleOptions nen, @Nullable Vec3 troi, Consumer<ServerPlayer> trung, Consumer<ServerPlayer> an, Troi kieu) {
		int bao = Math.max(40, baoTruoc);
		tr.ghiBao(bao);
		List<Vec3> c = new ArrayList<>();
		List<Vec3> h = new ArrayList<>(); // hướng trôi riêng của từng vòng
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			if (t == 0) {
				for (int i = 0; i < soVong; i++) {
					ServerPlayer p = tr.gan.get(i % tr.gan.size());
					Vec3 v = p.position();
					// chỗ trốn cách người từ 4 đến 8 khối, thử vài lần để không rơi vào vách hay vực
					for (int k = 0; k < 12; k++) {
						Vec3 x = nen(tr, quanh(tr, p.position(), 4, 8));
						if (Math.abs(x.y - p.getY()) < 3 && (tr.loai.kieu == LoaiBoss.Kieu.BOI ? Ve.nuoc(tr.w, x) && Ve.nuoc(tr.w, x.add(0, 1, 0)) : Ve.dungDuoc(tr.w, x))) {
							v = x;
							break;
						}
					}
					c.add(v);
					if (troi != null) h.add(xoayNgang(troi, i * 120));
				}
				for (Vec3 v : c) vet.addAll(Ve.phapGiu(tr, v, r, rgbVong, troi == null ? bao + lau : bao));
				for (ServerPlayer p : tr.gan) p.sendOverlayMessage(Component.literal(loi).withStyle(ChatFormatting.BOLD, ChatFormatting.RED));
				Ve.am(tr.w, tr.boss.position(), SoundEvents.BELL_RESONATE, 3, 0.6);
			}
			if (troi != null) kieu.ve(t - bao, c, h);
			if (t >= bao && troi != null) {
				for (int i = 0; i < c.size() && kieu.di(t - bao); i++) {
					h.set(i, kieu.xoay(h.get(i)));
					Vec3 a = c.get(i);
					Vec3 x = nen(tr, a.add(h.get(i)));
					Vec3 truoc = nen(tr, x.add(h.get(i).normalize().scale(1.5)));
					// sắp ra mép vực, vách đá hay dung nham thì đứng lại, đổi hướng: chỗ trốn duy nhất phải đứng được
					if (Ve.dungDuoc(tr.w, x) && Ve.dungDuoc(tr.w, truoc) && Math.abs(truoc.y - a.y) < 3) c.set(i, x);
					else h.set(i, xoayNgang(h.get(i), 120 + tr.rnd.nextInt(120)));
				}
				if ((t - bao) % 10 == 0) {
					vet.removeIf(Entity::isRemoved);
					for (Vec3 v : c) vet.addAll(Ve.phapGiu(tr, v, r, rgbVong, 11));
				}
			}
			if (t % 4 == 0) {
				for (Vec3 v : c) {
					Ve.vong(tr.w, Ve.bui(rgbVong, 1.7), v, r);
					Ve.hat(tr.w, ParticleTypes.END_ROD, v.add(0, 1.2, 0), 2, r * 0.3, 0.8, r * 0.3, 0.01);
				}
				for (ServerPlayer p : tr.gan) Ve.hat(tr.w, nen, p.position().add(0, 2, 0), 6, 4, 1.5, 4, 0.02);
			}
			for (ServerPlayer p : tr.gan) if (t % 10 == 0 && o(tr, c, r, p)) an.accept(p);
			if (t < bao) {
				if (t % 10 == 0) for (ServerPlayer p : tr.gan) Ve.am(tr.w, p.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.5 + 1.0 * t / bao);
				return true;
			}
			if ((t - bao) % nhip == 0) for (ServerPlayer p : List.copyOf(tr.gan)) if (!o(tr, c, r, p)) trung.accept(p);
			return t < bao + lau;
		});
	}

	private static boolean o(Tran tr, List<Vec3> c, double r, ServerPlayer p) {
		for (Vec3 v : c) if (tr.trong(v, r).contains(p)) return true;
		return false;
	}

	// ---------- Đứng yên ----------
	static Chieu.Dien dungYen(Tran tr, int baoTruoc, int kiem, String loi, Consumer<ServerPlayer> trung) {
		int bao = Math.max(30, baoTruoc);
		tr.ghiBao(bao);
		Map<UUID, Vec3> cho = new HashMap<>();
		Set<UUID> da = new HashSet<>();
		return t -> {
			if (t == 0) for (ServerPlayer p : tr.gan) p.sendOverlayMessage(Component.literal(loi).withStyle(ChatFormatting.BOLD, ChatFormatting.AQUA));
			if (t < bao) {
				if (t % 10 == 0) Ve.am(tr.w, tr.boss.position(), SoundEvents.WARDEN_HEARTBEAT, 3, 0.7 + 0.8 * t / bao);
				if (t % 5 == 0) for (ServerPlayer p : tr.gan) Ve.vong(tr.w, Ve.bui(0x2FD6D6, 1.2), p.position(), 1.5 - 1.2 * t / bao);
				return true;
			}
			if (t == bao) {
				for (ServerPlayer p : tr.gan) cho.put(p.getUUID(), p.position());
				Ve.am(tr.w, tr.boss.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 3, 0.8);
			}
			if (t > bao + 4) for (ServerPlayer p : List.copyOf(tr.gan)) {
				Vec3 a = cho.get(p.getUUID());
				if (a != null && p.position().distanceTo(a) > 0.7 && da.add(p.getUUID())) trung.accept(p);
			}
			return t < bao + kiem;
		};
	}

	// ---------- Đạn ----------
	static final class Dan {
		Vec3 p;
		Vec3 v;
		final Entity hinh;
		final @Nullable ServerPlayer duoi;
		int song;

		Dan(Vec3 p, Vec3 v, Entity hinh, @Nullable ServerPlayer duoi, int song) {
			this.p = p;
			this.v = v;
			this.hinh = hinh;
			this.duoi = duoi;
			this.song = song;
		}
	}

	/** Đạn tự chế bay bằng vật trưng bày: trúng khối thì tan, trúng người thì cham; no chạy ở chỗ tan (nếu có). */
	static Chieu.Dien bay(Tran tr, List<Dan> ds, double r, @Nullable ParticleOptions vet, Consumer<ServerPlayer> cham, @Nullable Consumer<Vec3> no) {
		List<Dan> con = new ArrayList<>(ds);
		return t -> {
			for (Iterator<Dan> i = con.iterator(); i.hasNext();) {
				Dan d = i.next();
				if (d.duoi != null && tr.trongTran(d.duoi)) {
					Vec3 m = d.duoi.position().add(0, 1, 0).subtract(d.p).normalize().scale(d.v.length());
					d.v = d.v.lerp(m, 0.14).normalize().scale(d.v.length());
				}
				Vec3 b = d.p.add(d.v);
				boolean het = --d.song <= 0 || !Ve.nap(tr.w, b.x, b.z);
				var h = het ? BlockHitResult.miss(b, net.minecraft.core.Direction.UP, net.minecraft.core.BlockPos.containing(b)) : tr.w.clip(new ClipContext(d.p, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, tr.boss));
				if (h.getType() != HitResult.Type.MISS) {
					b = h.getLocation();
					het = true;
				}
				Vec3 a = d.p;
				d.p = b;
				d.hinh.setPos(b.x, b.y, b.z);
				if (vet != null) Ve.hat(tr.w, vet, b, 1, 0.05, 0);
				tr.tqVung();
				for (ServerPlayer p : tr.gan) {
					if (!Tran.hopLe(p)) continue;
					if (p.getBoundingBox().inflate(r).clip(a, b).isPresent() || p.getBoundingBox().inflate(r).contains(b)) {
						cham.accept(p);
						het = true;
						break;
					}
				}
				if (!het) continue;
				if (no != null) no.accept(b);
				tr.boVat(d.hinh);
				i.remove();
			}
			return !con.isEmpty();
		};
	}

	/** Ngắm: kẻ đường báo trước theo hướng đã khoá, rồi bắn cả loạt (đạn bay nền, boss rảnh tay ngay). */
	static Chieu.Dien banLoat(Tran tr, Supplier<List<Vec3>> huong, int baoTruoc, double toc, double tam, int rgb, java.util.function.BiFunction<Vec3, Vec3, Entity> hinh, double r, @Nullable ParticleOptions vet, Runnable tieng, Consumer<ServerPlayer> cham, @Nullable Consumer<Vec3> no) {
		int bao = bao(tr, baoTruoc);
		List<Vec3> h = new ArrayList<>();
		return t -> {
			Vec3 a = tr.bung();
			if (t == 0) h.addAll(huong.get());
			if (t < bao) {
				if (t % 4 == 0) for (Vec3 v : h) Ve.duong(tr.w, Ve.bui(rgb, 1.1), a.add(v), a.add(v.scale(tam * 0.6)), 1.2);
				tieng(tr, a, t, bao);
				return true;
			}
			tr.vungTay();
			tieng.run();
			List<Dan> ds = new ArrayList<>();
			int song = (int) (tam / toc);
			for (Vec3 v : h) ds.add(new Dan(a.add(v), v.scale(toc), tr.vatBao(hinh.apply(a.add(v), v), song + 2), null, song));
			tr.nen(bay(tr, ds, r, vet, cham, no));
			return false;
		};
	}

	/** Hướng tới từng người, thêm hai bên lệch góc. */
	static List<Vec3> quat(Tran tr, int moiBen, double goc) {
		List<Vec3> ra = new ArrayList<>();
		if (tr.muc == null) return ra;
		Vec3 v = tr.muc.position().add(0, 0.9, 0).subtract(tr.bung()).normalize();
		for (int i = -moiBen; i <= moiBen; i++) ra.add(xoayNgang(v, i * goc));
		return ra;
	}

	// ---------- Gọi quái ----------
	static Chieu.Dien goi(Tran tr, int so, int baoTruoc, int rgb, BiConsumer<Integer, Vec3> sinh) {
		return goi(tr, so, baoTruoc, rgb, null, sinh);
	}

	/** cho: tự chọn chỗ gọi; null thì rải ngẫu nhiên quanh boss. */
	static Chieu.Dien goi(Tran tr, int so, int baoTruoc, int rgb, @Nullable Supplier<List<Vec3>> cho, BiConsumer<Integer, Vec3> sinh) {
		int bao = bao(tr, baoTruoc);
		List<Vec3> c = new ArrayList<>();
		List<Entity> vet = new ArrayList<>();
		return coVet(tr, vet, t -> {
			if (t == 0) {
				if (cho != null) for (Vec3 v : cho.get()) {
					c.add(v);
					vet.addAll(Ve.phapGiu(tr, v, 1, rgb, bao));
				}
				for (int i = 0; cho == null && i < so; i++) {
					Vec3 v = tr.boss.position();
					for (int k = 0; k < 8; k++) {
						Vec3 x = nen(tr, quanh(tr, tr.boss.position(), 2.5, 6));
						if (tr.w.noCollision(net.minecraft.world.entity.EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z))) {
							v = x;
							break;
						}
					}
					c.add(v);
					vet.addAll(Ve.phapGiu(tr, v, 1, rgb, bao));
				}
				Ve.am(tr.w, tr.boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.8);
			}
			if (t < bao) {
				if (t % 4 == 0) for (Vec3 v : c) Ve.hat(tr.w, ParticleTypes.PORTAL, v.add(0, 0.8, 0), 10, 0.3, 0.4);
				return true;
			}
			for (int i = 0; i < c.size(); i++) sinh.accept(i, c.get(i));
			return false;
		});
	}
}
