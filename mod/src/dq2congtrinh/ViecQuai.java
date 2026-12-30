package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2nen.loi.TuiRut;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kiểu "o_quai": ba lượt 4, 6, 8 con; lượt cuối có một con đầu đàn. Khói bốc lên ở chỗ nào thì quái ra ở chỗ ấy. */
public final class ViecQuai implements KieuViec, Goi2 {
	static final int[] LUOT = {4, 6, 8};
	/** Chỗ ra không được cao hay thấp hơn bệ quá chừng này khối. */
	static final int LECH_CAO = 4, CHO_IT_NHAT = 4;

	@Override
	public void dangKy() {
		KieuViec.SO.put("o_quai", this);
	}

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		return new Dien(c);
	}

	// ---------- Phần thuần ----------
	/** Máy trạng thái của ổ, mỗi nhịp 10 tick. */
	static final class May {
		/** NGHI: sắp tới lượt; MO: vừa sang lượt mới; THA: còn con phải thả; DANH: chờ dọn sạch; XONG; TAC: không gọi được con nào. */
		enum Viec { NGHI, MO, THA, DANH, XONG, TAC }

		/** Nghỉ 4 giây trước mỗi lượt; gọi hụt liền 60 nhịp (30 giây) mà sân trống thì thôi; con biến mất không do bị hạ được thả bù tối đa 10 lần, quá nữa thì báo tắc chứ không tính là đã dọn. */
		static final int NGHI = 8, TAC = 60, BU = 10, HUT_DAU_DAN = 10;
		private int luot = -1, conTha, cho = NGHI, hut, bu;
		private boolean coDauDan, lac;

		int luot() {
			return luot;
		}

		int conTha() {
			return conTha;
		}

		Viec nhip(int song) {
			if (lac) return Viec.TAC;
			if (conTha > 0) return song == 0 && hut >= TAC ? Viec.TAC : Viec.THA;
			if (song > 0) return Viec.DANH;
			if (luot == LUOT.length - 1) return Viec.XONG;
			if (--cho > 0) return Viec.NGHI;
			conTha = LUOT[++luot];
			cho = NGHI;
			hut = 0;
			return Viec.MO;
		}

		/** Con sắp thả có phải đầu đàn không; gọi đầu đàn hụt mãi thì cho con thường ra trước. */
		boolean dauDan() {
			return luot == LUOT.length - 1 && !coDauDan && hut < HUT_DAU_DAN;
		}

		void daTha(boolean duoc, boolean dauDan) {
			if (!duoc) {
				hut++;
				return;
			}
			hut = 0;
			conTha--;
			coDauDan |= dauDan;
		}

		void thaBu() {
			if (bu >= BU) {
				lac = true;
				return;
			}
			bu++;
			conTha++;
		}
	}

	/** Loài của ổ: theo "quai" của tệp, tệp không có thì loài cùng vùng. dauDan: chỉ lấy tinh anh; ngược lại thì bỏ tinh anh. */
	static List<String> loai(Map<String, JsonObject> tat, List<String> tep, String vung, boolean dauDan) {
		List<String> ra = new ArrayList<>();
		for (String ma : tep) {
			JsonObject o = tat.get(ma);
			if (o != null && !Json2.co(o, "nhap", false) && Json2.chu(o, "loai", "").equals("tinh_anh") == dauDan) ra.add(ma);
		}
		if (ra.isEmpty()) tat.forEach((ma, o) -> {
			if (!Json2.co(o, "nhap", false) && Json2.chu(o, "vung", "").equals(vung) && Json2.chu(o, "loai", "").equals(dauDan ? "tinh_anh" : "thu_dich")) ra.add(ma);
		});
		return ra;
	}

	/** Chỗ quái ra, đều là chỗ đi bộ tới bệ được. Nhiều bệ thì ra sát quanh từng bệ; một bệ thì một vòng quanh bệ; không có bệ thì quanh tâm. */
	static List<Vec3> choTha(List<Vec3> be, Vec3 tam, double banKinh, ViecCT.DoSan san) {
		List<Vec3> goc = be.isEmpty() ? List.of(tam) : be, ra = new ArrayList<>();
		double r = goc.size() < 2 ? banKinh : 3;
		for (Vec3 g : goc) ra.addAll(ViecCT.toa(san, g, r, goc.size() < 2 ? 6 : Math.max(2, 6 / goc.size()), 2));
		// chỗ hẹp thì dò dày hướng hơn, để quái không dồn một góc
		if (ra.size() < CHO_IT_NHAT) for (Vec3 g : goc) for (Vec3 o : ViecCT.toa(san, g, Math.max(r, 5), 16, 2)) if (ra.size() < 2 * CHO_IT_NHAT && !ra.contains(o)) ra.add(o);
		return ra;
	}

	/** Chỗ ra: bốc trong những chỗ cách mọi người từ 5 khối; không có thì chỗ xa người nhất. ds phải khác rỗng. */
	static Vec3 choRa(List<Vec3> ds, List<Vec3> nguoi, RandomGenerator r) {
		List<Vec3> duoc = ds.stream().filter(d -> gan(d, nguoi) >= 5).toList();
		if (!duoc.isEmpty()) return duoc.get(r.nextInt(duoc.size()));
		Vec3 xa = ds.getFirst();
		for (Vec3 d : ds) if (gan(d, nguoi) > gan(xa, nguoi)) xa = d;
		return xa;
	}

	private static double gan(Vec3 d, List<Vec3> nguoi) {
		double g = Double.MAX_VALUE;
		for (Vec3 n : nguoi) g = Math.min(g, d.distanceTo(n));
		return g;
	}

	private static @Nullable TuiRut<String> tui(List<String> ds) {
		return ds.isEmpty() ? null : new TuiRut<>(ds);
	}

	// ---------- Trong game ----------
	private static final class Dien implements Phien {
		private final Cho c;
		private final May may = new May();
		private final UUID tran = UUID.randomUUID();
		private final List<Mob> quai = new ArrayList<>();
		private final @Nullable TuiRut<String> thuong, dauDan;
		private List<Vec3> cho = List.of();
		private int lau, daBao = -1;

		Dien(Cho c) {
			this.c = c;
			var tat = Kho2.tatCa("quai");
			List<String> tep = Json2.dsChu(c.o(), "quai");
			thuong = tui(loai(tat, tep, c.vung(), false));
			dauDan = tui(loai(tat, tep, c.vung(), true));
		}

		@Override
		public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
			soat();
			May.Viec v = may.nhip(quai.size());
			lau = v == May.Viec.DANH ? lau + 1 : 0;
			switch (v) {
				case NGHI -> khoi();
				case MO -> moLuot(trong);
				case THA -> {
					for (int i = 0; i < 2 && may.conTha() > 0 && tha(trong); i++) lau = 0;
				}
				case DANH -> duoi(trong);
				case XONG -> {
					return KetQua.XONG;
				}
				case TAC -> {
					for (ServerPlayer p : trong) Chu.chat(p, "Quái không ra được hoặc cứ biến mất nên ổ này phải dừng.", ChatFormatting.YELLOW);
					return KetQua.HONG;
				}
			}
			int con = quai.size() + may.conTha();
			if (may.luot() >= 0 && con != daBao) {
				daBao = con;
				for (ServerPlayer p : trong) Chu.nhanh(p, con == 0 ? "Hết lượt " + (may.luot() + 1) + " trên " + LUOT.length : "Lượt " + (may.luot() + 1) + " trên " + LUOT.length + ", còn " + con + " con", ChatFormatting.GOLD);
			}
			return KetQua.DANG;
		}

		/** Bỏ con đã chết khỏi danh sách; con biến mất mà không bị hạ (rời vùng nạp, bị xoá) thì thả bù. Creeper tự nổ coi như xong. */
		private void soat() {
			quai.removeIf(m -> {
				if (m.isAlive() && !m.isRemoved()) return false;
				if (m.isRemoved() && !m.isDeadOrDying() && !(m instanceof Creeper)) may.thaBu();
				ViecCT.quen(m);
				return true;
			});
		}

		private void timCho() {
			cho = new ArrayList<>(c.moc("quai"));
			if (cho.isEmpty()) cho = choTha(c.moc("be"), ViecCT.tam(c), ViecCT.banKinh(c.hop()), ViecCT.sanKho(c));
			if (cho.isEmpty()) cho.add(c.moc("be").isEmpty() ? ViecCT.tam(c) : c.moc("be").getFirst());
		}

		private void khoi() {
			if (cho.isEmpty()) timCho();
			for (Vec3 o : cho) c.w().sendParticles(ParticleTypes.LARGE_SMOKE, o.x, o.y + 0.3, o.z, 3, 0.3, 0.3, 0.3, 0.02);
		}

		private void moLuot(List<ServerPlayer> trong) {
			timCho();
			boolean cuoi = may.luot() == LUOT.length - 1;
			String chu = cuoi ? "Lượt cuối: " + LUOT[may.luot()] + " con, có một con đầu đàn." : "Lượt " + (may.luot() + 1) + ": " + LUOT[may.luot()] + " con đang ra từ chỗ có khói.";
			for (ServerPlayer p : trong) Chu.chat(p, chu, cuoi ? ChatFormatting.RED : ChatFormatting.GOLD);
			ViecCT.am(c.w(), cho.getFirst(), SoundEvents.RAID_HORN.value(), 2, cuoi ? 0.7 : 1.1);
		}

		private boolean tha(List<ServerPlayer> trong) {
			boolean dau = may.dauDan() && dauDan != null;
			TuiRut<String> tui = dau ? dauDan : thuong;
			var r = ThreadLocalRandom.current();
			Mob m = tui == null ? null : Noi.quai.goi(tui.rut(r), c.w(), choRa(cho, trong.stream().map(ServerPlayer::position).toList(), r), tran);
			may.daTha(m != null, dau);
			if (m == null) return false;
			ViecCT.giu(m);
			m.setPersistenceRequired();
			quai.add(m);
			List<ServerPlayer> dung = trong.stream().filter(p -> !Guc.dangGuc(p)).toList();
			if (!dung.isEmpty()) m.setTarget(dung.get(r.nextInt(dung.size())));
			c.w().sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 12, 0.4, 0.5, 0.4, 0.03);
			return true;
		}

		/** Con lạc ra ngoài thì kéo về, còn một hai con trốn lâu thì cho hiện viền. */
		private void duoi(List<ServerPlayer> trong) {
			if (lau % 20 != 0) return;
			var ngoai = c.hop().inflatedBy(6);
			for (Mob m : quai) {
				if (!ngoai.isInside(m.blockPosition())) {
					Vec3 o = choRa(cho, trong.stream().map(ServerPlayer::position).toList(), ThreadLocalRandom.current());
					m.teleportTo(o.x, o.y, o.z);
				}
				if (quai.size() <= 2 && lau >= 60) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, false));
			}
		}

		@Override
		public String nhac() {
			return may.luot() < 0 ? ViecCT.nhac(c, "ổ quái đang thức. Dọn sạch ba lượt, lượt cuối có con đầu đàn.")
				: ViecCT.ten(c) + ": đang ở lượt " + (may.luot() + 1) + " trên " + LUOT.length + ", vào giúp một tay.";
		}

		@Override
		public void don() {
			for (Mob m : quai) {
				ViecCT.quen(m);
				if (!m.isRemoved()) m.discard();
			}
			quai.clear();
		}
	}
}
