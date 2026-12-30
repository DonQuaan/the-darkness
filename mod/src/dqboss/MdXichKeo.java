package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Xích kéo: boss quăng xích vào những người đứng xa nhất rồi lôi dần về. Giữa mỗi sợi có một khớp xích chém (hay bắn) được:
 * đủ nhát thì đứt, không ai mất máu; bị lôi tới sát thì ăn một nhát; hết giờ thì xích tự bung. Một mình chỉ cần tối đa ba nhát.
 * Người đang ở trong nước gần như không ghì lại được, nên mỗi nhát trúng làm xích chùng một nhịp cho kịp chém nhát sau.
 */
final class MdXichKeo implements MoDun {
	/** Bị lôi tới gần hơn chừng này khối thì ăn chém (tính từ sát thân boss). */
	static final double CHEM = 3;
	/** Xích mới móc chưa đủ chừng này tick thì chưa chém: người đang đứng sát boss vẫn kịp chặt xích hay lùi ra. */
	static final int CHO = 35;
	/** Cạnh khung nhận đòn giữa dây. */
	static final double RONG = 1.3;
	/** Số nhát nhiều nhất phải chém khi trong sân chỉ có một người. */
	static final int MOT_MINH = 3;
	/** Nhịp kéo người về boss. */
	static final int NHIP_KEO = 4;
	/** Số tick xích thôi kéo sau một nhát trúng khi người bị xích đang ở trong nước (dài hơn một lần hồi kiếm). */
	static final int CHUNG = 12;
	/** Đã sát hơn chừng này thì thôi kéo, khỏi giật người qua lại trong thân boss. */
	private static final double SAT = 1.5;
	private static final double CO = 0.9;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		return new Keo(t, l, bao, l.p.nguyen("so"), l.p.nguyen("mau"), l.p.so("luc"), l.p.nguyen("lau"));
	}

	/** Một người đang bị nhắm hay đang bị xích. */
	private static final class Soi {
		final ServerPlayer p;
		@Nullable Entity khung;
		@Nullable Entity hinh;
		double nhat;
		int chung;

		Soi(ServerPlayer p) {
			this.p = p;
		}
	}

	/** Cả lượt chiêu: báo trước, móc, lôi, chém hoặc bung. */
	private static final class Keo implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, so, mau, lau;
		private final double luc;
		private final List<Soi> ds = new ArrayList<>();
		private int can;
		private boolean xong;

		Keo(Tran t, LuotChieu l, int bao, int so, int mau, double luc, int lau) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			this.so = so;
			this.mau = mau;
			this.luc = luc;
			this.lau = lau;
		}

		@Override
		public boolean tick(int i) {
			if (xong) return false;
			if (t.xong || t.boss == null) {
				dut();
				return false;
			}
			if (i == 0) nham();
			for (Soi s : List.copyOf(ds)) if (!t.trongTran(s.p)) bo(s);
			if (i < bao) baoTruoc(i);
			else {
				if (i == bao) for (Soi s : List.copyOf(ds)) moc(s);
				keoVe(i - bao);
			}
			if (ds.isEmpty()) xong = true;
			return !xong;
		}

		@Override
		public void dut() {
			xong = true;
			for (Soi s : List.copyOf(ds)) bo(s);
		}

		private boolean boi() {
			return t.loai.kieu == LoaiBoss.Kieu.BOI;
		}

		private void nham() {
			List<ServerPlayer> nguoi = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (t.trongTran(p)) nguoi.add(p);
			can = canChem(mau, nguoi.size());
			for (ServerPlayer p : xaNhat(nguoi, p -> p.distanceToSqr(t.boss), so)) {
				ds.add(new Soi(p));
				Chu.nhanh(p, "Xích sắp móc vào bạn, chuẩn bị chém giữa dây!", ChatFormatting.YELLOW);
			}
			if (!ds.isEmpty()) Ve.vo(t.w, t.boss.position(), Blocks.IRON_CHAIN, 2, 0.5);
		}

		/** Sợi xích hờ vươn dần từ boss tới người bị nhắm, vòng dưới chân khép lại. */
		private void baoTruoc(int i) {
			if (!ds.isEmpty() && i % 4 == 0) t.nhinVe(ds.getFirst().p.position());
			double phan = Math.min(1, (i + 4.0) / bao);
			for (Soi s : ds) {
				if (i % 4 == 0) {
					Vec3 a = dauBoss(t.bung(), s.p.position(), t.boss.getBbWidth());
					Ve.duong(t.w, Ve.bui(l.rgb, 1), a, a.lerp(s.p.position().add(0, 1, 0), phan), 0.9);
					Ve.vong(t.w, Ve.bui(l.rgb, 1.4), s.p.position(), 1.8 - i * 1.2 / bao);
				}
				if (i % 5 == 0) Ve.am(t.w, s.p.position(), SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
			}
		}

		private void moc(Soi s) {
			Vec3 a = dauBoss(t.bung(), s.p.position(), t.boss.getBbWidth());
			Vec3 m = giua(a, s.p.position(), boi());
			s.khung = VatCham.dat(t, m.add(0, -RONG / 2, 0), RONG, RONG, lau + 4, (ai, manh, bam) -> chem(s, ai, manh, bam));
			if (!VatCham.con(t, s.khung)) { // không dựng được khung thì không có gì để chém: tha
				bo(s);
				return;
			}
			var xich = Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
			s.hinh = t.vatBao(Ve.tao(t.w, EntityTypes.BLOCK_DISPLAY, MdDayTroi.snbt(xich, CO, l.rgb), m, Ve.yaw(s.p.position().subtract(a))), lau + 4);
			veDay(a, m, s.p);
			t.vungTay();
			Ve.vo(t.w, s.p.position(), Blocks.IRON_CHAIN, 2, 0.6);
			Ve.am(t.w, s.p.position(), l.he.tieng(), 1, 0.8);
			Chu.nhanh(s.p, "Bị xích! Chạy ngược ra và chém vào giữa dây.", ChatFormatting.RED);
		}

		/** tuoi: số tick từ lúc móc. */
		private void keoVe(int tuoi) {
			for (Soi s : List.copyOf(ds)) {
				if (xong || t.boss == null) return; // nhát chém trước đó có thể đã làm trận đặt lại
				if (s.khung == null) continue;
				if (tuoi >= lau) {
					bo(s);
					Chu.nhanh(s.p, "Xích tự bung ra.", ChatFormatting.GREEN);
					continue;
				}
				if (!VatCham.con(t, s.khung)) { // mất khung thì không chém được nữa: thả
					bo(s);
					continue;
				}
				Vec3 lech = t.boss.position().subtract(s.p.position());
				if (trung(s.nhat, can, tuoi, lech, t.boss.getBbWidth(), boi())) {
					chop(s);
					continue;
				}
				if (s.chung > 0) s.chung--;
				else if (tuoi % NHIP_KEO == 0 && lech.length() > SAT) Tran.day(s.p, keo(s.p.getKnownMovement(), lech, luc, boi(), s.p.onGround()));
				if (tuoi % 2 == 0) {
					Vec3 a = dauBoss(t.bung(), s.p.position(), t.boss.getBbWidth());
					Vec3 m = giua(a, s.p.position(), boi());
					s.khung.setPos(m.x, m.y - RONG / 2, m.z);
					if (s.hinh != null) {
						s.hinh.setPos(m.x, m.y, m.z);
						s.hinh.setYRot(Ve.yaw(s.p.position().subtract(a)));
					}
					if (tuoi % 4 == 0) veDay(a, m, s.p);
				}
				if (tuoi % 10 == 0) {
					t.nhinVe(s.p.position());
					Ve.vo(t.w, s.p.position(), Blocks.IRON_CHAIN, 0.7, 0.8 + 0.6 * tuoi / lau);
				}
				if (tuoi % 20 == 10) Chu.nhanh(s.p, "Chém vào giữa sợi xích, còn " + conLai(s.nhat, can) + " nhát.", ChatFormatting.YELLOW);
			}
		}

		private void veDay(Vec3 a, Vec3 m, ServerPlayer p) {
			var hat = Ve.bui(l.rgb, 1.2);
			Ve.duong(t.w, hat, a, m, 0.55);
			Ve.duong(t.w, hat, m, p.position().add(0, 1, 0), 0.55);
			Ve.hat(t.w, ParticleTypes.END_ROD, m.add(0, 0.5, 0), 1, 0.05, 0.005); // đốm sáng chỉ chỗ chém
		}

		/** Người bị lôi tới sát: boss chém một nhát rồi xích đứt. */
		private void chop(Soi s) {
			bo(s);
			t.nhinVe(s.p.position());
			t.vungTay();
			Vec3 c = s.p.position().add(0, 1, 0);
			Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, c, 3, 0.4, 0);
			Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.7);
			Chu.nhanh(s.p, "Bị lôi tới sát, ăn trọn một nhát!", ChatFormatting.RED);
			l.trung(t, s.p);
		}

		/** Một nhát trúng khớp xích, của người bị xích hay đồng đội. */
		private void chem(Soi s, ServerPlayer ai, double manh, boolean bam) {
			if (xong || t.xong || !ds.contains(s) || s.khung == null) return;
			if (bam) {
				Chu.nhanh(ai, "Phải chém hoặc bắn mới đứt được xích.", ChatFormatting.GRAY);
				return;
			}
			s.nhat += VatCham.nhat(manh);
			Vec3 cho = s.khung.position().add(0, RONG / 2, 0);
			Ve.vo(t.w, cho, Blocks.IRON_CHAIN, 1.2, 1.4);
			Ve.hat(t.w, ParticleTypes.CRIT, cho, 8, 0.3, 0.2);
			if (!daDut(s.nhat, can)) {
				s.chung = chung(s.p.isInWater());
				if (s.chung > 0) Tran.day(s.p, Vec3.ZERO); // dừng luôn đà đang trôi, chỉ thôi kéo thì vẫn lướt tới chỗ boss
				Chu.nhanh(ai, "Xích còn " + conLai(s.nhat, can) + " nhát nữa.", ChatFormatting.YELLOW);
				return;
			}
			bo(s);
			Ve.am(t.w, cho, SoundEvents.ITEM_BREAK, 1.2, 1.1);
			Chu.nhanh(s.p, "Đứt xích rồi!", ChatFormatting.GREEN);
			if (ai != s.p) Chu.nhanh(ai, "Bạn đã chém đứt xích cho đồng đội.", ChatFormatting.GREEN);
		}

		private void bo(Soi s) {
			ds.remove(s);
			if (s.khung != null) t.boVat(s.khung);
			if (s.hinh != null) t.boVat(s.hinh);
		}
	}

	// ---------- Phần tính thuần, thử được ngoài game ----------
	/** so người xa nhất trước, theo số đo xa của từng người. */
	static <T> List<T> xaNhat(List<T> nguoi, ToDoubleFunction<T> xa, int so) {
		return nguoi.stream().sorted(Comparator.comparingDouble(xa).reversed()).limit(Math.max(0, so)).toList();
	}

	static int chung(boolean trongNuoc) {
		return trongNuoc ? CHUNG : 0;
	}

	static int canChem(int mau, int soNguoi) {
		return soNguoi <= 1 ? Math.min(mau, MOT_MINH) : mau;
	}

	static boolean daDut(double tongNhat, int can) {
		return tongNhat >= can - 1e-9;
	}

	static int conLai(double tongNhat, int can) {
		return Math.max(0, (int) Math.ceil(can - tongNhat - 1e-9));
	}

	/** Tầm chém tính từ tâm boss: boss to thì cộng phần thân lồi ra, để "ba khối" là ba khối trước mặt nó. */
	static double tamChem(double rong) {
		return CHEM + Math.max(0, rong / 2 - 0.5);
	}

	/** lech: từ chân người tới chân boss. Trên cạn tính khoảng cách ngang (lệch cao quá thì không với tới), dưới nước tính cả ba chiều. */
	static boolean toi(Vec3 lech, double rong, boolean boi) {
		return boi ? lech.length() < tamChem(rong) : lech.horizontalDistance() < tamChem(rong) && Math.abs(lech.y) < 4;
	}

	static boolean trung(double tongNhat, int can, int tuoi, Vec3 lech, double rong, boolean boi) {
		return !daDut(tongNhat, can) && tuoi >= CHO && toi(lech, rong, boi);
	}

	/** Đầu sợi xích phía boss: ngang ngực, ngay mặt thân quay về phía người (không chôn khung trong bụng boss to). */
	static Vec3 dauBoss(Vec3 nguc, Vec3 chan, double rong) {
		Vec3 v = chan.subtract(nguc).horizontal();
		double xa = v.length();
		return xa < 1e-4 ? nguc : nguc.add(v.scale(Math.min(rong / 2, xa) / xa));
	}

	/** Khớp xích giữa dây. Trên cạn giữ trong tầm tay người bị xích dù boss cao mấy. */
	static Vec3 giua(Vec3 dauBoss, Vec3 chan, boolean boi) {
		Vec3 m = dauBoss.lerp(chan.add(0, 1, 0), 0.5);
		return boi ? m : new Vec3(m.x, Math.max(chan.y + 0.8, Math.min(m.y, chan.y + 1.5)), m.z);
	}

	/** Vận tốc mới sau một nhịp kéo: giữ nửa đà đang đi nên ghì ngược lại vẫn được. */
	static Vec3 keo(Vec3 dangDi, Vec3 lech, double luc, boolean boi, boolean cham) {
		return dangDi.scale(0.5).add(lech.normalize().multiply(luc, boi ? luc : luc * 0.4, luc)).add(0, cham ? 0.06 : 0, 0);
	}
}
