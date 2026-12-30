package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Cân Đủ: mọi ô cân quanh boss phải có sức nặng cùng lúc. Người đứng vào là đủ nặng; thiếu người thì đẩy khối đe cạnh ô vào thay. */
final class CpCanDu implements CachPha {
	static final double BAN_KINH = 1.6;
	static final double CACH = 7;
	/** Đe nằm ngoài ô, thẳng hướng từ boss ra: người chơi vòng ra sau đẩy về phía boss. */
	static final double CACH_DE = 3;
	static final double DAY = 0.12;
	static final double TAM_DAY = 1.1;
	/** Đe không bị đẩy xa ô của nó quá chừng này, kẻo lạc mất. */
	static final double XA_NHAT = 7;
	/** Quá lâu chưa ai đẩy được đe nào thì dời ô về gần boss. */
	static final int DOI_CHO = 1800;
	private static final int VANG = 0xFFD54F;
	private static final int XANH = 0x69F0AE;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Can(t, p.nguyen("so"), p.nguyen("giu"), p.nguyen("choang"));
	}

	/** Sổ mở và nghỉ của một cách phá trong một trận: tối đa 3 lần, xong thì nghỉ ít nhất 25 giây. Thuần số. */
	static final class SoPha {
		static final int TOI_DA = 3;
		static final int NGHI = 500;
		/** Làm xong mà boss đang choáng hay đang thở vì chuyện khác thì đợi chừng này tick. */
		static final int DOI = 200;
		private int daPha;
		private int moLai;
		private int doi;

		SoPha(int moDau) {
			moLai = moDau;
		}

		/** mien: số tick boss còn miễn choáng; phá lúc ấy chỉ được một nhịp thở nên chưa mở. */
		boolean duoc(int nay, int mien) {
			return !het() && nay >= moLai && mien <= 0;
		}

		boolean het() {
			return daPha >= TOI_DA;
		}

		void xong(int nay, int nghi) {
			daPha++;
			hoan(nay, Math.max(NGHI, nghi));
		}

		void hoan(int nay, int cho) {
			moLai = nay + cho;
			doi = 0;
		}

		/** Gọi mỗi tick với kết quả t.pha; true là khép lại (đã phá, hoặc đợi quá lâu nên bỏ lượt mà không tính vào ba lần). */
		boolean ghi(int nay, boolean trung, int nghi) {
			if (trung) xong(nay, nghi);
			else if (++doi >= DOI) hoan(nay, NGHI);
			else return false;
			return true;
		}
	}

	/** Một câu chỉ việc cho người chưa được nhắc, đợi lúc boss không ra chiêu để khỏi đè lên tên chiêu. */
	static void nhac(Tran t, Set<UUID> da, java.util.function.Function<ServerPlayer, String> loi) {
		if (t.dang != null) return;
		for (ServerPlayer p : t.gan) if (da.add(p.getUUID())) Chu.nhanh(p, loi.apply(p), ChatFormatting.GOLD);
	}

	/** Chỗ thứ i trong so chỗ chia đều trên vòng tròn. */
	static Vec3 choVong(Vec3 tam, int i, int so, double goc, double r) {
		double g = goc + Math.PI * 2 * i / so;
		return new Vec3(tam.x + Math.cos(g) * r, tam.y, tam.z + Math.sin(g) * r);
	}

	/** Đứng (hoặc đi) được ở c, còn trong sân, không lệch cao quá so với tâm. */
	static boolean choTot(Tran t, Vec3 c, double y) {
		if (c.subtract(t.nha).horizontal().length() > t.banKinh() - 1 || Math.abs(c.y - y) > 3 || !Ve.nap(t.w, c.x, c.z)) return false;
		return t.loai.kieu == LoaiBoss.Kieu.BOI ? !Ve.ran(t.w, c.x, c.y + 0.5, c.z) : Ve.dungDuoc(t.w, c);
	}

	static boolean trongO(double dx, double dz) {
		return dx * dx + dz * dz <= BAN_KINH * BAN_KINH;
	}

	/** Đe dời bao nhiêu khi người ở (px, pz) vừa bước (vx, vz) mà đe ở (dx, dz); null là không đẩy: đứng xa, đứng im hoặc đang đi ra khỏi đe. */
	static double @Nullable [] day(double px, double pz, double vx, double vz, double dx, double dz) {
		double lx = dx - px, lz = dz - pz, di = Math.hypot(vx, vz), xa = Math.hypot(lx, lz);
		if (di < 0.03 || di > 1.5 || xa > TAM_DAY) return null; // bước quá dài là vừa bị dịch chuyển
		if (xa > 0.3 && lx * vx + lz * vz <= 0) return null;
		return new double[] {vx / di * DAY, vz / di * DAY};
	}

	/** Mở đã lâu mà không ai làm được gì thì dời ô. Chỗ đặt vốn chật thì dời cả khi đã có đe nằm trong một ô, kẻo ô kia không ai tới được và cách phá kẹt tới hết trận. */
	static boolean boCuoc(int daMo, int du, boolean chat) {
		return daMo > DOI_CHO && (du == 0 || chat);
	}

	/** Số tick đủ nặng liên tục: thiếu một ô là đếm lại. */
	static int demGiu(int cu, int du, int so) {
		return du >= so ? cu + 1 : 0;
	}

	private static final class O {
		final Vec3 tam;
		Vec3 de;
		boolean khoa;
		@Nullable Entity hinh;

		O(Vec3 tam, Vec3 de) {
			this.tam = tam;
			this.de = de;
		}
	}

	private static final class Can implements Dang {
		private final Tran t;
		private final int so;
		private final int giu;
		private final int choang;
		private final SoPha sp = new SoPha(100);
		private final Set<UUID> daNhac = new HashSet<>();
		private final List<O> o = new ArrayList<>();
		private Map<UUID, Vec3> truoc = new HashMap<>();
		private int nay;
		private int lucMo;
		private int dem;
		private int duCu;
		private int thuCho;
		/** Lần này sân chật, có ô hay đe nằm chỗ khó tới. */
		private boolean chat;

		Can(Tran t, int so, int giu, int choang) {
			this.t = t;
			this.so = so;
			this.giu = giu;
			this.choang = choang;
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || t.gan.isEmpty()) return;
			nay++;
			if (o.isEmpty()) {
				if (sp.duoc(nay, t.mienChoang) && t.batTu == 0 && !t.dangChoang()) mo();
				return;
			}
			nhac(t, daNhac, p -> "Đè đủ " + so + " ô sáng cùng lúc! Thiếu người thì đi vào khối đe để đẩy nó vào ô.");
			dayDe();
			int du = 0;
			for (O x : o) {
				boolean nang = x.khoa || t.gan.stream().anyMatch(p -> Math.abs(p.getY() - x.tam.y) < 3 && trongO(p.getX() - x.tam.x, p.getZ() - x.tam.z));
				if (nang) du++;
				ve(x, nang);
			}
			dem = demGiu(dem, du, so);
			if (du != duCu) {
				duCu = du;
				for (ServerPlayer p : t.gan) Chu.nhanh(p, "Ô đủ nặng: " + du + "/" + so, du == so ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
			}
			if (dem > 0 && dem < giu && dem % 5 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BIT, 1.5, 0.6 + 1.1 * dem / giu);
			if (dem >= giu) {
				if (sp.ghi(nay, t.pha(choang, t.loai.ten + " bị ghì cứng tại chỗ, xông vào đánh!", null), 0)) khep();
			} else if (boCuoc(nay - lucMo, du, chat)) {
				khep();
				sp.hoan(nay, 60);
			}
		}

		private void mo() {
			boolean bo = t.loai.kieu == LoaiBoss.Kieu.BO;
			Vec3 b = t.boss.position();
			List<O> nhat = List.of();
			int diem = -1;
			tim:
			for (Vec3 tam : List.of(bo ? b : new Vec3(b.x, t.nha.y, b.z), t.nha)) for (int k = 0; k < 12; k++) {
				double goc = Math.PI * 2 / so * (k + t.rnd.nextDouble()) / 12;
				List<O> thu = new ArrayList<>();
				int tot = 0;
				for (int i = 0; i < so; i++) {
					Vec3 c = Mau.nen(t, choVong(tam, i, so, goc, CACH));
					Vec3 d = Mau.nen(t, choVong(new Vec3(tam.x, c.y, tam.z), i, so, goc, CACH + CACH_DE));
					if (choTot(t, c, tam.y) && choTot(t, d, c.y)) tot++;
					thu.add(new O(c, d));
				}
				if (tot > diem) {
					diem = tot;
					nhat = thu;
				}
				if (tot == so) break tim;
			}
			if (diem < so && ++thuCho < 5) { // boss đang đứng chỗ chật: đợi nó ra chỗ thoáng
				sp.hoan(nay, 100);
				return;
			}
			thuCho = 0;
			chat = diem < so;
			o.addAll(nhat);
			lucMo = nay;
			dem = duCu = 0;
			for (O x : o) Ve.am(t.w, x.tam, SoundEvents.NOTE_BLOCK_BELL, 1.5, 0.8);
		}

		/** Mỗi đe mỗi tick chỉ một người đẩy, để đông người không làm nó vọt khỏi ô. */
		private void dayDe() {
			Map<UUID, Vec3> gio = new HashMap<>();
			for (ServerPlayer p : t.gan) gio.put(p.getUUID(), p.position());
			for (O x : o) {
				if (x.khoa) continue;
				for (ServerPlayer p : t.gan) {
					Vec3 cu = truoc.get(p.getUUID());
					if (cu == null || Math.abs(p.getY() - x.de.y) > 2) continue;
					double[] d = day(p.getX(), p.getZ(), p.getX() - cu.x, p.getZ() - cu.z, x.de.x, x.de.z);
					if (d == null || !truot(x, d)) continue;
					if (nay % 6 == 0) Ve.am(t.w, x.de, SoundEvents.GRINDSTONE_USE, 0.6, 0.6);
					break;
				}
			}
			truoc = gio;
		}

		private boolean truot(O x, double[] d) {
			double nx = x.de.x + d[0], nz = x.de.z + d[1];
			if (Math.hypot(nx - x.tam.x, nz - x.tam.z) > XA_NHAT) return false;
			Vec3 toi = Mau.nen(t, new Vec3(nx, x.de.y, nz));
			if (Math.abs(toi.y - x.de.y) > 1.1 || Ve.ran(t.w, toi.x, toi.y + 0.5, toi.z)) return false; // vướng tường hoặc mép vực
			x.de = toi;
			if (x.hinh != null) x.hinh.setPos(toi.x, toi.y, toi.z);
			if (trongO(toi.x - x.tam.x, toi.z - x.tam.z)) {
				x.khoa = true;
				Ve.am(t.w, toi, SoundEvents.ANVIL_LAND, 1, 0.8);
				Ve.hat(t.w, Ve.bui(XANH, 1.6), toi.add(0, 0.8, 0), 12, 0.5, 0);
			}
			return true;
		}

		private void ve(O x, boolean nang) {
			if (x.hinh == null || nay % 20 == 0 && !VatCham.con(t, x.hinh)) x.hinh = t.vatBao(Ve.khoi(t.w, "anvil", x.de, 1.1), 1200);
			int mau = nang ? XANH : VANG;
			if ((nay - lucMo) % 40 == 1) Ve.tranPhap(t, x.tam, BAN_KINH, mau, 41);
			if (nay % 4 == 0) Ve.vong(t.w, Ve.bui(mau, 1.4), x.tam, BAN_KINH);
			if (nay % 10 == 0 && !x.khoa) Ve.duong(t.w, Ve.bui(0xB0BEC5, 0.8), x.de.add(0, 0.2, 0), x.tam.add(0, 0.2, 0), 0.7);
		}

		private void khep() {
			for (O x : o) if (x.hinh != null) t.boVat(x.hinh);
			o.clear();
			truoc.clear();
			dem = duCu = 0;
		}

		@Override
		public void don() {
			khep();
		}
	}
}
