package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.KhoiTam;
import dq2nen.Kho2;
import dq2nen.Qua2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lõi thành: một khối có máu trong sân, quái tới gần thì bỏ người mà quay sang đập. Ai cần lõi thì gọi dung(); từ tầng 3 gói này tự dựng
 * một lõi phụ lệch về một cửa, giữ được trên nửa máu thì thêm quà. Số ở dq2/coche/loi_thanh_can_giu.json. Mỗi trận một lõi, để trong Tran.nho().
 */
public final class LoiThanh implements Goi2, MoRaid.Nghe {
	private static final String GOI = "raid-cong-su.loi", KEO = "loi_thanh";
	/** Lõi của chiến dịch này do gói chiến dịch lo, không dựng thêm cái thứ hai cho rối. */
	private static final String GIU_THANH = "cd_giu_thanh";
	/** Người đứng sát con quái trong tầm này thì nó quay ra đánh người thay vì đập lõi. */
	private static final double CHAN = 2.5;
	private static final int SONG_KHOI = 20 * 60 * 60 * 4;

	static final class Loi {
		/** Chỗ định dựng; khối mọc rồi thì là đúng chỗ khối đứng. */
		Vec3 cho;
		final double toiDa;
		final boolean phu;
		final List<BlockPos> o = new ArrayList<>();
		double mau;
		int nhac;
		boolean moc, xong;

		Loi(Vec3 cho, double mau, boolean phu) {
			this.cho = cho;
			this.toiDa = mau;
			this.mau = mau;
			this.phu = phu;
		}
	}

	/** Dựng lõi ở chỗ cho với máu mau; trận đã có lõi thì thay lõi cũ. Khối mọc ở nhịp kế tiếp. */
	public static void dung(MoRaid.Tran t, Vec3 cho, double mau) {
		dung(t, cho, mau, false);
	}

	/** Máu còn lại; 0 khi trận không có lõi hoặc lõi đã vỡ. */
	public static double con(MoRaid.Tran t) {
		Loi l = loi(t);
		return l == null ? 0 : l.mau;
	}

	private static void dung(MoRaid.Tran t, Vec3 cho, double mau, boolean phu) {
		if (t == null || cho == null || !(mau > 0) || !Double.isFinite(mau)) return;
		Loi cu = loi(t);
		if (cu != null) go(t, cu);
		t.nho().put(GOI, new Loi(cho, mau, phu));
	}

	static @Nullable Loi loi(MoRaid.Tran t) {
		return t.nho().get(GOI) instanceof Loi l ? l : null;
	}

	// ---------- luật thuần ----------
	static double so(String ten, double macDinh) {
		JsonObject o = Kho2.mot("coche", "loi_thanh_can_giu");
		return o == null || !o.has("so") ? macDinh : Json2.so(o.getAsJsonObject("so"), ten, macDinh);
	}

	static boolean tuDung(int tang, String chienDich, int tangToiThieu) {
		return tang >= tangToiThieu && !GIU_THANH.equals(chienDich);
	}

	static double mauLoi(int nguoi, double goc, double them) {
		return goc + them * Math.max(0, nguoi - 1);
	}

	/** Trừ máu; true đúng một lần, lúc lõi vỡ. */
	static boolean trung(Loi l, double st) {
		if (l.mau <= 0 || !(st > 0)) return false;
		l.mau = Math.max(0, l.mau - st);
		return l.mau == 0;
	}

	/** Chỉ lõi phụ, trận không thua, đã đánh tới đợt 3 (rút ngay đầu trận không tính) và lõi còn trên nửa máu. */
	static boolean duocThuong(Loi l, MoRaid.KetQua kq, int dot) {
		return l.phu && kq != MoRaid.KetQua.THUA && dot >= 3 && l.mau > l.toiDa / 2;
	}

	/** Con quái ở v đứng đủ sát để đập lõi: kề bên và không cách tầng. */
	static boolean dapToi(Vec3 v, Vec3 loi) {
		return CongSu.ngang(v, loi) <= 2.2 && Math.abs(v.y - loi.y) <= 2;
	}

	/** Lõi phụ nằm trên đường từ tâm ra một cửa. */
	static Vec3 choPhu(Vec3 tam, List<Vec3> cua, int chon) {
		return cua.isEmpty() ? tam.add(10, 0, 0) : tam.lerp(cua.get(Math.floorMod(chon, cua.size())), 0.35);
	}

	// ---------- mốc của trận ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
	}

	@Override
	public void batDau(MoRaid.Tran t) {
		if (!Bat.co("raid2") || loi(t) != null || !tuDung(t.tang(), t.chienDich(), (int) so("tang", 3))) return;
		double mau = mauLoi(t.nguoi().size(), so("mau", 160), so("mau_them", 50));
		dung(t, choPhu(t.san().tam(), t.san().cua(), t.id().hashCode()), mau, true);
		for (ServerPlayer p : t.nguoi()) {
			Chu.chat(p, "Lõi phụ mọc lệch về một cửa. Còn trên nửa máu khi trận xong thì cả đội có thêm quà.", ChatFormatting.AQUA);
			Chu.chat(p, "Quái tới gần sẽ quay sang đập lõi. Đứng chắn sát mặt nó thì nó quay ra đánh bạn.", ChatFormatting.YELLOW);
		}
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		Loi l = loi(t);
		if (l == null || l.xong || l.mau <= 0 || t.w() == null || !Bat.co("raid2")) return;
		for (BlockPos o : List.copyOf(l.o)) {
			if (!t.w().getBlockState(o).isAir()) continue; // nổ phá mất khối thì dựng lại, không để lõi vô hình
			KhoiTam.go(t.w(), o);
			l.o.remove(o);
		}
		if (l.o.isEmpty()) {
			BlockPos day = CongSu.san(t.w(), BlockPos.containing(l.cho));
			if (day == null || !CongSu.trong(t.w(), day) || !CongSu.trong(t.w(), day.above())) return; // nhịp sau thử lại
			if (KhoiTam.dat(t.w(), day, Blocks.LODESTONE.defaultBlockState(), SONG_KHOI, t.id())) l.o.add(day);
			if (KhoiTam.dat(t.w(), day.above(), Blocks.SEA_LANTERN.defaultBlockState(), SONG_KHOI, t.id())) l.o.add(day.above());
			if (l.o.isEmpty()) return;
			l.cho = Vec3.atBottomCenterOf(day);
			l.moc = true;
		}
		double tam = so("tam_keo", 8);
		List<ServerPlayer> nguoi = t.nguoi();
		int dap = 0;
		for (Mob m : CongSu.quai(t)) {
			if (CongSu.choang(m) || CongSu.ngang(m.position(), l.cho) > tam || Math.abs(m.getY() - l.cho.y) > 5) {
				KeoQuai.tha(m, KEO);
				continue;
			}
			ServerPlayer chan = nguoi.stream().filter(p -> !p.isCreative() && !Guc.dangGuc(p) && p.distanceTo(m) <= CHAN).findFirst().orElse(null);
			if (chan != null) {
				KeoQuai.tha(m, KEO);
				m.setTarget(chan);
				continue;
			}
			boolean toi = dapToi(m.position(), l.cho);
			KeoQuai.keo(m, KEO, l.cho, toi);
			if (!toi) continue;
			if (tuoi % 20 == 0) m.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
			dap++;
		}
		if (tuoi % 20 != 0) return;
		CongSu.vong(t.w(), ParticleTypes.END_ROD, l.cho, tam);
		if (dap == 0) return;
		CongSu.hat(t.w(), ParticleTypes.CRIT, l.cho.add(0, 1.5, 0), 6 * dap, 0.6);
		CongSu.am(t.w(), l.cho, SoundEvents.ANVIL_LAND, 0.5f, 1.4f);
		if (trung(l, so("gam", 1.5) * Math.min(dap, (int) so("toi_da_gam", 5)))) {
			go(t, l);
			for (Mob m : CongSu.quai(t)) KeoQuai.tha(m, KEO); // không còn gì để đập, quay lại đánh người
			CongSu.am(t.w(), l.cho, SoundEvents.BELL_BLOCK, 3, 0.5f);
			t.bao("Lõi vỡ rồi!");
		} else if (tuoi >= l.nhac) {
			l.nhac = tuoi + 80;
			CongSu.am(t.w(), l.cho, SoundEvents.BELL_BLOCK, 3, 1.6f);
			t.bao("Lõi đang bị đập, còn " + (int) Math.ceil(l.mau * 100 / l.toiDa) + "% máu. Về giữ!");
		}
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		Loi l = loi(t);
		if (l == null || l.xong) return;
		l.xong = true;
		if (!l.moc || t.w() == null) return; // lõi chưa mọc được thì không ai phải giữ nó
		// tính cả người đã hết lượt đang ngồi xem: nguoi() bỏ họ ra, mà quà là của cả đội
		List<ServerPlayer> doi = new ArrayList<>();
		for (UUID u : t.doi()) if (t.w().getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.level() == t.w()) doi.add(p);
		if (!duocThuong(l, kq, t.dot())) {
			if (l.phu && l.mau > 0 && kq != MoRaid.KetQua.THUA)
				for (ServerPlayer p : doi) Chu.chat(p, "Lõi phụ không cho thêm quà: phải đánh tới đợt 3 và lõi còn trên nửa máu.", ChatFormatting.YELLOW);
			return;
		}
		int so = (int) so("tro_canh", 4);
		for (ServerPlayer p : doi) Qua2.trao(p, "nl:tro_canh", so, "giữ được lõi phụ");
	}

	@Override
	public void don(MoRaid.Tran t) {
		if (t.nho().remove(GOI) instanceof Loi l) go(t, l);
	}

	private static void go(MoRaid.Tran t, Loi l) {
		if (t.w() != null) for (BlockPos o : l.o) KhoiTam.go(t.w(), o);
		l.o.clear();
	}
}
