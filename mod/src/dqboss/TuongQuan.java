package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Tướng Quân Không Đầu bản 1.5: dạng chiêu, đòn giả Hư Trống, khoảng thở, đỡ khiên phá thế, dùng thói quen. */
final class TuongQuan {
	private static final int XANH = 0x40C4FF;
	private static final int CAM = 0xFFA040;
	private static final int DO = 0x00B0FF;
	/** Giơ khiên quá chừng này tick trước lúc chạm là sớm (0,7 giây). */
	private static final int KHIEN_SOM = 14;

	private TuongQuan() {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Lặng Tai đã gọi Âm Binh sớm ở giai đoạn 2. */
		boolean daGoi;
		/** Đầu đang bay của lượt gần nhất. */
		List<Mau.Dan> dau = List.of();
		/** Tâm các vòng Lệnh Xử Trảm của lượt gần nhất. */
		List<Vec3> vong = List.of();
	}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	private static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	private static boolean luatPha() {
		return CongTac.bat("boss15.pha");
	}

	/** Bên phải của người p khi quay mặt về boss. */
	static Vec3 phai(Tran t, ServerPlayer p) {
		Vec3 truoc = Mau.huong(p.position(), t.boss.position());
		return new Vec3(-truoc.z, 0, truoc.x);
	}

	/** "trai" / "phai" nếu boss dùng thói quen né của người này (và nói câu đoán); null là không. */
	private static @Nullable String doanBen(Tran t, ServerPlayer p) {
		String ne = t.doan(p, "huong_ne").orElse("");
		if (!ne.equals("trai") && !ne.equals("phai")) return null;
		t.noiDoan(p, "huong_ne", ne, Math.round(ThoiQuen.soMau(p.getUUID(), "huong_ne", ne)));
		return ne;
	}

	// ---------- Ném Đầu ----------
	/** Dạng 0 đuổi thẳng, 1 vòng cung, 2 theo tiếng chân. Cũng dùng khi chỉ bật boss15.pha để thở sau khi đầu tan. */
	static Chieu.@Nullable Dien nemDau(Tran t) {
		boolean nn = ngauNhien();
		if (!nn && !luatPha()) return null;
		int chon = t.bienThe(3);
		if (nn && t.epBienThe < 0 && t.tinhKhi() == TinhKhi.MUU_MO && t.rnd.nextBoolean()) chon = 1; // Đánh Tiếng ưu tiên Vòng Cung
		int dang = chon;
		int bao = Mau.bao(t, 20);
		ServerPlayer cuu = null;
		var q = nn && t.gan.size() >= 2 ? t.doanMot("cuu_ngay", (p, v) -> v.equals("co")).orElse(null) : null;
		if (q != null) {
			cuu = q.getKey();
			t.bamMuc(cuu);
			t.noiDoan(cuu, "cuu_ngay", "co", Math.round(ThoiQuen.soMau(cuu.getUUID(), "cuu_ngay", "co")));
		}
		ServerPlayer uuTien = cuu;
		int ben = t.rnd.nextBoolean() ? 1 : -1; // 1 là bên phải của người bị đuổi
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				Vec3 a = t.dinh();
				if (i < bao) {
					if (i % 3 == 0) {
						Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, 8, 0.3, 0.03);
						// lửa phụt sang phía đầu sẽ vòng
						if (dang == 1 && i >= bao - 12 && !t.gan.isEmpty()) Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, a.add(phai(t, t.gan.getFirst()).scale(ben * 2.5)), 0.3);
					}
					if (i == 0) Ve.am(t.w, a, SoundEvents.WITHER_SKELETON_AMBIENT, 2, 0.5);
					return true;
				}
				phong(t, dang, ben, uuTien, this::dut);
				return false;
			}

			@Override
			public void dut() {
				if (t.boss != null) BoChieu.cam(t.boss, EquipmentSlot.HEAD, Items.JACK_O_LANTERN);
			}
		};
	}

	private static final class Dau {
		final ServerPlayer p;
		final Mau.Dan d;
		final Chieu.Dien bay;
		Vec3 diem;
		int ngoi;
		boolean het;

		Dau(ServerPlayer p, Mau.Dan d, Chieu.Dien bay, @Nullable Vec3 diem) {
			this.p = p;
			this.d = d;
			this.bay = bay;
			this.diem = diem;
		}
	}

	private static void phong(Tran t, int dang, int benBoc, @Nullable ServerPlayer uuTien, Runnable tra) {
		Vec3 a = t.dinh();
		BoChieu.cam(t.boss, EquipmentSlot.HEAD, Items.AIR);
		List<ServerPlayer> nham = new ArrayList<>(t.gan);
		if (dang == 2) nham.sort(Comparator.comparingDouble((ServerPlayer p) -> -p.getKnownMovement().horizontalDistanceSqr()));
		if (uuTien != null && nham.remove(uuTien)) nham.addFirst(uuTien);
		List<Dau> ds = new ArrayList<>();
		Consumer<Vec3> no = c -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, c, 4, 0.8, 0);
			Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 1.5, 1.2);
			for (ServerPlayer p : t.gan) if (p.position().add(0, 1, 0).distanceTo(c) < 2.8 && t.danh(p, 11, false)) p.igniteForSeconds(3);
		};
		for (ServerPlayer p : nham) {
			if (ds.size() >= 3) break;
			Vec3 diem = null;
			if (dang == 1) {
				String ne = ngauNhien() ? doanBen(t, p) : null;
				int ben = ne == null ? benBoc : ne.equals("phai") ? 1 : -1;
				diem = p.position().add(phai(t, p).scale(ben * 6)).add(0, 1, 0);
			}
			Vec3 huong = (diem == null ? p.position() : diem).subtract(a).normalize().scale(0.3);
			Mau.Dan d = new Mau.Dan(a, huong, t.vatBao(Ve.khoi(t.w, "jack_o_lantern", a, 0.9), 104), dang == 0 ? p : null, 100);
			ds.add(new Dau(p, d, Mau.bay(t, List.of(d), 0.5, dang == 2 ? null : ParticleTypes.SOUL_FIRE_FLAME, x -> {}, no), diem));
		}
		rieng(t).dau = ds.stream().map(x -> x.d).toList();
		Ve.am(t.w, a, SoundEvents.WITCH_CELEBRATE, 2, 0.6);
		t.nen(k -> {
			boolean con = false;
			for (Dau x : ds) {
				if (x.het) continue;
				if (dang == 2) {
					boolean theo = t.trongTran(x.p);
					x.ngoi = theo && x.p.isShiftKeyDown() ? x.ngoi + 1 : 0;
					if (x.ngoi >= 20) { // ngồi thụp đủ một giây: đầu tắt lửa, không nổ
						Ve.hat(t.w, ParticleTypes.SMOKE, x.d.p, 8, 0.2, 0.01);
						t.boVat(x.d.hinh);
						x.het = true;
						continue;
					}
					if (k % 5 == 0 && theo && !x.p.isShiftKeyDown() && x.p.getKnownMovement().horizontalDistanceSqr() > 1e-4) {
						Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, x.d.p, 6, 0.25, 0.02);
						Ve.am(t.w, x.p.position(), SoundEvents.WITHER_SKELETON_STEP, 1.5, 0.8);
					}
				}
				if (dang != 0 && t.trongTran(x.p)) {
					if (x.diem != null && (k >= 35 || x.d.p.distanceTo(x.diem) < 1.5)) x.diem = null;
					Vec3 dich = x.diem != null ? x.diem : x.p.position().add(0, 1, 0);
					double toc = x.d.v.length();
					x.d.v = x.d.v.lerp(dich.subtract(x.d.p).normalize().scale(toc), 0.14).normalize().scale(toc);
				}
				if (x.bay.tick(k)) con = true;
				else x.het = true;
			}
			if (con) return true;
			tra.run();
			thoSauNem(t);
			return false;
		});
	}

	/** Mọi đầu đã nổ hoặc tắt: chờ boss xong chiêu đang dở rồi mới thở, không cắt ngang chiêu khác. */
	private static void thoSauNem(Tran t) {
		if (!luatPha()) return;
		t.nenRieng(i -> {
			if (t.boss == null) return false;
			if (t.dang != null) return true;
			if (t.tho(60 + t.thoThem(), null)) {
				Ve.am(t.w, t.boss.position(), SoundEvents.BREEZE_IDLE_AIR, 2, 0.6);
				trongLucTho(t, () -> Ve.hat(t.w, ParticleTypes.SMOKE, t.dinh(), 6, 0.3, 0.01));
			}
			return false;
		});
	}

	// ---------- Xung Phong ----------
	/** Dạng 0 lao dồn, 1 lao chéo, 2 lao nén; nhát cuối phá được khi boss15.pha bật. null là dùng bản gốc. */
	static Chieu.@Nullable Dien xungPhong(Tran t) {
		boolean nn = ngauNhien();
		boolean pha = luatPha();
		if (!nn && !pha) return null;
		int chon = t.bienThe(3);
		if (nn) {
			if (t.tinhKhi() == TinhKhi.HUNG_HANG) {
				ServerPlayer chay = t.gan.stream().filter(p -> p.getKnownMovement().horizontalDistanceSqr() > 1e-4)
						.max(Comparator.comparingDouble(p -> p.getKnownMovement().horizontalDistanceSqr())).orElse(null);
				if (chay != null) t.bamMuc(chay);
			}
			var q = t.doanMot("do_ne", (p, v) -> v.equals("khien_som")).orElse(null);
			if (q != null) {
				chon = 2;
				t.noiDoan(q.getKey(), "do_ne", "khien_som", Math.round(ThoiQuen.soMau(q.getKey().getUUID(), "do_ne", "khien_som")));
			}
		}
		return lao(t, chon, nn);
	}

	private static Chieu.Dien lao(Tran tr, int dang, boolean trong) {
		int soLan = tr.gd >= 3 ? 4 : 3;
		double dai = 13;
		double rong = 1.5;
		double toc = 0.85;
		int bao = Mau.bao(tr, 18);
		int di = (int) Math.ceil(dai / toc);
		return new Chieu.Dien() {
			private Vec3 h = Vec3.ZERO;
			private final Set<UUID> da = new HashSet<>();
			private @Nullable ServerPlayer nham;
			private @Nullable Entity vetBao;
			private boolean dung;
			private int lan;
			private int dau;

			@Override
			public boolean tick(int t) {
				boolean cuoi = lan == soLan - 1;
				int baoLan = bao + (dang == 2 && cuoi ? 16 : 0);
				int k = t - dau;
				if (k >= baoLan + di + 6) {
					lan++;
					dau = t;
					k = 0;
					cuoi = lan == soLan - 1;
					baoLan = bao + (dang == 2 && cuoi ? 16 : 0);
				}
				if (lan >= soLan || tr.muc == null && k == 0) return false;
				boolean phaDuoc = cuoi && luatPha();
				if (k == 0) {
					da.clear();
					dung = false;
					nham = tr.muc;
					if (dang == 1 && lan > 0) buocNgang(tr, h, lan % 2 == 0 ? 1 : -1);
					Vec3 a = tr.boss.position();
					h = Mau.huong(a, tr.muc.position());
					vetBao = Mau.vetLao(tr, a, h, di, toc, rong, XANH, baoLan + di);
					Ve.am(tr.w, a, SoundEvents.WARDEN_ANGRY, 1.2, 1.4);
					if (phaDuoc) Ve.am(tr.w, a, SoundEvents.BELL_BLOCK, 2, 1.8);
				}
				Vec3 a = tr.boss.position();
				tr.nhinVe(a.add(h));
				if (k < baoLan) {
					if (k % 4 == 0) Ve.duong(tr.w, Ve.bui(XANH, dang == 2 && cuoi ? 3 : 1.5), a.add(0, 0.6, 0), a.add(h.scale(Mau.daiLao(di, toc, rong))).add(0, 0.6, 0), 1);
					if (phaDuoc && k % 3 == 0) Ve.hat(tr.w, Ve.bui(CAM, 1.8), tr.bung().add(h.scale(0.8)), 5, 0.25, 0);
					// trống đều; lao nén: trống ngừng hẳn trong 16 tick giữ thêm
					if (k < bao && k % 5 == 0) Ve.am(tr.w, a, trong ? SoundEvents.NOTE_BLOCK_BASEDRUM : SoundEvents.NOTE_BLOCK_BIT, trong ? 2 : 0.9, trong ? 0.8 : 0.6 + 1.1 * k / bao);
					return true;
				}
				if (dung || k >= baoLan + di) return true;
				if (k == baoLan) {
					tr.vungTay();
					Ve.am(tr.w, a, SoundEvents.RAVAGER_ROAR, 1.3, 1.2);
				}
				tr.boss.move(MoverType.SELF, h.scale(toc).add(0, -0.08, 0));
				Vec3 b = tr.boss.position();
				Ve.hat(tr.w, ParticleTypes.SOUL_FIRE_FLAME, b.add(0, 0.5, 0), 8, rong * 0.5, 0.4, rong * 0.5, 0.03);
				tr.tqVung();
				for (ServerPlayer p : tr.gan) {
					double cao = p.getY() - b.y;
					if (p.position().subtract(b).horizontal().length() >= rong + 0.5 || cao <= -2.5 || cao >= tr.boss.getBbHeight() + 0.5 || !da.add(p.getUUID())) continue;
					if (phaDuoc && p == nham && tr.trongTran(p) && p.isBlocking() && p.getLookAngle().horizontal().normalize().dot(h.scale(-1)) > 0.5) {
						if (p.getTicksUsingItem() <= KHIEN_SOM) {
							dq2vai.VaiHiepSi.doSach(p);
							phaThe(tr, p);
							return false;
						}
						tr.noiPhu(Tran.LoiPhu.PHA_HUT);
					}
					tr.danh(p, 10, false);
					Tran.day(p, h.horizontal().scale(0.9).add(0, 0.45, 0));
				}
				if (b.subtract(a).horizontal().length() < toc * 0.35 && k > baoLan + 1) dung = true;
				return true;
			}

			@Override
			public void dut() {
				if (vetBao != null) tr.boVat(vetBao);
			}
		};
	}

	/** Bước ngang hai khối trước khi kẻ đường mới; bên đã chọn bị chắn thì bước bên kia. */
	private static void buocNgang(Tran t, Vec3 h, int ben) {
		Vec3 ngang = new Vec3(-h.z, 0, h.x).scale(2 * ben);
		if (!t.trong(t.boss.position().add(ngang))) ngang = ngang.scale(-1);
		t.boss.move(MoverType.SELF, ngang);
	}

	/** Đỡ đúng lúc: đòn không vào khiên nên khiên không mất độ bền; kiếm văng, boss choáng. */
	private static void phaThe(Tran t, ServerPlayer p) {
		t.tqCham(p);
		Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 2, 0.8);
		Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 1.2, 1.6);
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 25, 0.6, 0.4);
		t.pha(80, "Kiếm văng khỏi tay, " + t.loai.ten + " choáng!", null);
	}

	/** Dấu miễn choáng: vòng sóng âm mờ lan ra từ giáp ngực. */
	static void songAm(Tran t) {
		Vec3 c = t.bung();
		t.nen(i -> {
			if (t.boss == null) return false;
			if (i % 3 == 0) Ve.vong(t.w, Ve.bui(0xB0BEC5, 0.7), c, 0.6 + i * 0.2);
			return i < 9;
		});
	}

	// ---------- Đòn giả Hư Trống ----------
	/** Đường kẻ nét đứt, một hồi tù và, không trống. Chỉ vẽ. */
	static void huTrong(Tran t, int i) {
		if (i != 0 || t.muc == null) return;
		Vec3 a = t.boss.position();
		Vec3 h = Mau.huong(a, t.muc.position());
		for (int k = 0; k < 4; k++) t.vatBao(Ve.dai(t.w, a.add(h.scale(3.5 * k)), Ve.yaw(h), 2, 3, XANH), 16);
		Ve.am(t.w, a, SoundEvents.RAID_HORN.value(), 2, 1.6);
	}

	// ---------- Phong Ba Trảm ----------
	/** Dạng 1 chỉ chém vành ngoài, 2 xoay - ngưng 24 tick - xoay ngược. Tổng số nhát như bản gốc. */
	static Chieu.Dien phongBa(Tran t, int dang) {
		int bao = Mau.bao(t, 20);
		double trong = dang == 1 ? 2.4 : 0;
		return i -> {
			Vec3 c = t.boss.position();
			int k = i - bao;
			boolean ngung = dang == 2 && k >= 25 && k < 49;
			if (ngung) {
				if (i % 3 == 0) Ve.hat(t.w, Ve.bui(0xFFFFFF, 1.5), t.dinh(), 1, 0, 0);
				return true;
			}
			boolean nguoc = dang == 2 && k >= 49;
			int q = nguoc ? k - 24 : k;
			if (i % 4 == 0) {
				Ve.vong(t.w, Ve.bui(XANH, 1.7), c, 4.3);
				if (trong > 0) {
					Ve.vong(t.w, Ve.bui(XANH, 1.7), c, trong);
					Ve.vong(t.w, Ve.bui(0x0D2B3A, 1.2), c, trong * 0.5);
				}
			}
			if (k < 0) {
				if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + i * 0.05);
				return true;
			}
			if (i % 5 == 0) {
				t.vungTay();
				Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.7);
				int chieu = nguoc ? -i : i;
				for (int g = 0; g < 6; g++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, c.add(Math.cos(g * 1.05 + chieu) * 3, 1.3, Math.sin(g * 1.05 + chieu) * 3), 1, 0, 0);
			}
			if (q % 12 == 0) for (ServerPlayer p : t.trong(c, 4.3)) if (trong == 0 || Math.hypot(p.getX() - c.x, p.getZ() - c.z) >= trong) t.danh(p, 7, false);
			return q < 50;
		};
	}

	// ---------- Âm Binh ----------
	/** Dạng 1 hai cánh trái phải, 2 hai hồn trước rồi phần còn lại sau 2 giây. */
	static Chieu.Dien amBinh(Tran t, int dang) {
		int so = BoChieu.so(t, 3);
		List<Vec3> cho = new ArrayList<>();
		Vec3 b = t.boss.position();
		if (dang == 1) {
			Vec3 tam = Vec3.ZERO;
			for (ServerPlayer p : t.gan) tam = tam.add(p.position().scale(1.0 / t.gan.size()));
			Vec3 f = Mau.huong(b, tam);
			Vec3 ngang = new Vec3(-f.z, 0, f.x).scale(6);
			for (int i = 0; i < so; i++) cho.add(choDung(t, Mau.quanh(t, tam.add(i % 2 == 0 ? ngang : ngang.scale(-1)), 0, 1.2), b));
			return goi(t, cho, 0x4DD0E1);
		}
		for (int i = 0; i < so; i++) cho.add(choDung(t, Mau.quanh(t, b, 2.5, 6), b));
		return Mau.noi(List.of(goi(t, cho.subList(0, 2), 0x4DD0E1), goi(t, cho.subList(2, so), 0x1F5A63)), 40);
	}

	private static Vec3 choDung(Tran t, Vec3 x, Vec3 duPhong) {
		x = Mau.nen(t, x);
		return t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z)) ? x : duPhong;
	}

	private static Chieu.Dien goi(Tran t, List<Vec3> cho, int rgb) {
		return Mau.goi(t, cho.size(), 24, rgb, () -> cho, (i, c) -> t.goi(EntityTypes.VEX, "Âm Binh", c.add(0, 1.5, 0), 12, 5, 500, false, m -> BoChieu.cam(m, EquipmentSlot.MAINHAND, Items.IRON_AXE), null));
	}

	// ---------- Lệnh Xử Trảm ----------
	/** Dạng 1 đón đầu (lệch 3 khối về phía đang chạy), 2 hai vòng: dưới chân và lệch một bên. */
	static Chieu.Dien xuTram(Tran t, int dang) {
		List<Vec3> c = new ArrayList<>();
		List<Object[]> doan = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			if (dang == 1) {
				Vec3 di = p.getKnownMovement().horizontal();
				Vec3 h = di.lengthSqr() > 1e-3 ? di.normalize() : p.getLookAngle().horizontal().normalize();
				c.add(Mau.nen(t, o.add(h.scale(3))));
				continue;
			}
			String ne = ngauNhien() ? doanBen(t, p) : null;
			int ben = ne == null ? t.rnd.nextBoolean() ? 1 : -1 : ne.equals("phai") ? 1 : -1;
			if (ne != null) doan.add(new Object[] {p, o, Mau.huong(o, t.boss.position()), ne});
			c.add(Mau.nen(t, o));
			c.add(Mau.nen(t, o.add(phai(t, p).scale(4 * ben))));
		}
		rieng(t).vong = c;
		// đón đầu: vòng hẹp hơn để chỗ đang đứng còn trống
		Chieu.Dien no = Mau.vongNo(t, c, dang == 1 ? 2.5 : 3.1, 30, DO, x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.5, 0), 3, 0.8, 0);
			Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, x.add(0, 0.4, 0), 40, 1.5, 0.1);
			Ve.am(t.w, x, SoundEvents.ANVIL_LAND, 1.6, 0.5);
		}, p -> t.danh(p, 17, false));
		Chieu.Dien de = BoChieu.vatRoi(t, c, "damaged_anvil", 2.6, 30);
		return Mau.coDut(i -> {
			if (i == 0) t.nen(de);
			if (no.tick(i)) return true;
			for (Object[] x : doan) {
				Vec3 doi = ((ServerPlayer) x[0]).position().subtract((Vec3) x[1]).horizontal();
				if (doi.length() >= 1.5 && !Tran.huongDoi(doi, (Vec3) x[2]).equals(x[3])) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
			}
			return false;
		}, no::dut);
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	/** Chống kiếm, lồng đèn hồn lịm, giáp lanh canh. */
	static void dauXung(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 2, 0.8);
		trongLucTho(t, () -> {
			Ve.hat(t.w, ParticleTypes.SMOKE, t.bung(), 8, 0.9, 0.01);
			Ve.duong(t.w, Ve.bui(0x90A4AE, 1), t.bung(), t.boss.position(), 0.3);
			if (t.choangTho % 20 < 5) Ve.am(t.w, t.boss.position(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1, 1.4);
		});
	}

	/** Nghiêng cổ lắng nghe, tiếng sắt ngân tắt dần. */
	static void dauXu(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 2, 1.4);
		trongLucTho(t, () -> {
			Ve.hat(t.w, ParticleTypes.NOTE, t.dinh().add(0.6, 0, 0), 1, 0.1, 0);
			if (t.choangTho % 20 < 5) Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, t.choangTho / 100.0, 1.8);
		});
	}

	// ---------- Tính khí ----------
	/** Lặng Tai đứng giữ một chỗ. */
	static boolean giuCho(Tran t) {
		return t.tinhKhi() == TinhKhi.THU_THE;
	}

	/** Lặng Tai gọi Âm Binh ngay chiêu rút đầu tiên của giai đoạn 2. */
	static Chieu doiChieu(Tran t, Chieu c) {
		Rieng r = rieng(t);
		if (r.daGoi || t.gd < 2 || t.tinhKhi() != TinhKhi.THU_THE) return c;
		r.daGoi = true;
		for (Chieu x : t.loai.chieu) if (x.ten().equals("Âm Binh")) return x;
		return c;
	}
}
