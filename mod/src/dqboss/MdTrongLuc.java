package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Trọng lực: ba ô tròn quanh sân, một ô ngay dưới chân mục tiêu. Ô nặng (mũi tên đi xuống) ghì chân không cho nhảy, đi chậm, hết hạn mà còn
 * đứng trong thì ăn đòn. Ô nhẹ (mũi tên đi lên) hất người bước vào lên trời một lần. Né bằng cách ra khỏi vòng hoặc ở cao hơn vòng trên.
 */
final class MdTrongLuc implements MoDun {
	/** Cột trọng lực tính từ mặt ô: thấp nhất và cao nhất còn bị tính. */
	static final double DUOI = -2.5, CAO = 3.0;
	/** Khe hở tối thiểu giữa mép hai ô, để ra khỏi ô này không lọt ngay vào ô kia. */
	static final double KHE = 2.0;
	/** Vận tốc hất của ô nhẹ, khối mỗi tick. */
	static final double HAT = 0.9;
	/** Số tick rơi chậm tặng kèm cú hất. */
	static final int ROI_CHAM = 30;
	/** Người vào sân giữa chừng được bấy nhiêu tick nhìn ô rồi mới bị tính. */
	static final int KIP_NHIN = 24;
	/** Trận pháp dưới đất vẽ lại theo nhịp này, mỗi lượt chỉ dài chừng ấy. */
	private static final int NHIP_TRAN = 20;
	private static final int RGB_NANG = 0x6A1B9A, RGB_NHE = 0x80DEEA;

	static final AttributeModifier KHONG_NHAY = new AttributeModifier(Identifier.fromNamespaceAndPath("dqboss", "trong_luc_nhay"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	static final AttributeModifier CHAM_CHAN = new AttributeModifier(Identifier.fromNamespaceAndPath("dqboss", "trong_luc_cham"), -0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Cot(t, l, Mau.bao(t, l.bao), l.p.so("ban_kinh"), l.p.nguyen("lau"), nhe(l.p.so("nang")));
	}

	/** Một lượt chiêu: báo trước, ô mở trong lau tick, rồi trả lại chân cho mọi người. */
	private static final class Cot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, lau;
		private final double r;
		private final boolean nhe;
		private Vec3[] tam = new Vec3[0];
		/** Trận pháp đang nằm dưới đất, gỡ ngay khi chiêu bị cắt. */
		private final List<Entity> phap = new ArrayList<>();
		private final Map<UUID, Integer> thayTu = new HashMap<>();
		private final Set<UUID> da = new HashSet<>();
		/** Những người đang bị ô nặng ghì, giữ đúng đối tượng đã gắn chỉ số để gỡ. */
		private final Map<UUID, ServerPlayer> ghi = new HashMap<>();
		/** Tick gần nhất chiêu đã chạy, và chiêu đã xong hẳn chưa: việc nền canh chân đọc hai số này. */
		private int nhipCuoi;
		private boolean xong;

		Cot(Tran t, LuotChieu l, int bao, double r, int lau, boolean nhe) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			this.r = r;
			this.lau = lau;
			this.nhe = nhe;
		}

		@Override
		public boolean tick(int i) {
			nhipCuoi = i;
			if (i == 0 && !moDau()) return false;
			for (ServerPlayer p : t.gan) thayTu.putIfAbsent(p.getUUID(), i);
			int k = i - bao;
			if (i % NHIP_TRAN == 0 && k < lau) {
				phap.removeIf(Entity::isRemoved);
				for (Vec3 c : tam) phap.addAll(Ve.phapGiu(t, c, r, l.rgb, Math.min(NHIP_TRAN, lau - k) + 1));
			}
			ve(i);
			if (k < 0) {
				if (i % 5 == 0) Ve.am(t.w, tam[0], SoundEvents.NOTE_BLOCK_BIT, 1.2, caoDo(nhe, i, bao));
				return true;
			}
			if (k == 0) {
				t.vungTay();
				Ve.am(t.w, tam[0], l.he.tieng(), 1.4, 0.7);
				Ve.am(t.w, tam[0], nhe ? SoundEvents.BREEZE_WIND_CHARGE_BURST.value() : SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6, nhe ? 1.2 : 0.6);
			}
			if (k < lau) {
				if (nhe) hatBay(i);
				else ghiChan();
				return true;
			}
			dut(); // gỡ ghì trước, đòn sập không để lại gì trên người
			if (!nhe) sap(i);
			return false;
		}

		@Override
		public void dut() {
			xong = true;
			thaHet();
			phap.forEach(t::boVat);
			phap.clear();
		}

		private void thaHet() {
			ghi.values().forEach(MdTrongLuc::tha);
			ghi.clear();
		}

		private boolean moDau() {
			if (t.gan.isEmpty()) return false;
			ServerPlayer moc = t.muc != null ? t.muc : t.gan.getFirst();
			tam = choO(Mau.nen(t, moc.position()), t.nha, r, t.rnd.nextDouble() * 3, (t.rnd.nextDouble() - 0.5) * 60);
			for (int j = 1; j < tam.length; j++) tam[j] = Mau.nen(t, tam[j]);
			String loi = nhe ? "Ô nhẹ! Ra khỏi vòng kẻo bị hất lên trời." : "Ô nặng! Ra khỏi vòng hoặc trèo lên cao trước khi nó sập.";
			for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, ChatFormatting.LIGHT_PURPLE);
			if (!nhe) t.nenRieng(canhChan(() -> nhipCuoi, () -> xong, this::thaHet));
			return true;
		}

		/** Người đang nằm trong một trong ba cột. */
		private boolean trongCot(ServerPlayer p) {
			return t.trongTran(p) && trongMotO(p.position(), tam, r);
		}

		private void ghiChan() {
			t.tqVung();
			Map<UUID, ServerPlayer> moi = new HashMap<>();
			for (ServerPlayer p : t.gan) if (trongCot(p)) moi.put(p.getUUID(), p);
			ghi.forEach((id, p) -> {
				if (moi.get(id) != p) tha(p);
			});
			moi.forEach((id, p) -> {
				if (ghi.get(id) != p) Chu.nhanh(p, "Chân nặng trịch, không nhảy được! Bước ra khỏi vòng.", ChatFormatting.YELLOW);
				de(p);
			});
			ghi.clear();
			ghi.putAll(moi);
		}

		private void hatBay(int i) {
			t.tqVung();
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!trongCot(p) || !daNhin(i, thayTu.getOrDefault(p.getUUID(), i)) || !da.add(p.getUUID())) continue;
				l.trung(t, p); // trước lúc hất: đòn kèm cú đẩy riêng, vận tốc hất phải đè lên sau
				if (!t.trongTran(p)) continue;
				p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ROI_CHAM, 0));
				Vec3 v = p.getKnownMovement();
				Tran.day(p, new Vec3(v.x * 0.5, HAT, v.z * 0.5));
				p.fallDistance = 0;
				Ve.hat(t.w, ParticleTypes.GUST, p.position().add(0, 0.3, 0), 2, 0.3, 0);
				Chu.nhanh(p, "Bị hất bay! Bạn sẽ rơi chậm một lúc.", ChatFormatting.RED);
			}
		}

		/** Hết hạn ô nặng: ai còn trong cột thì ăn đòn một lần. */
		private void sap(int i) {
			for (Vec3 c : tam) {
				Ve.hat(t.w, l.he.hat(), c.add(0, 0.4, 0), (int) (r * 10), r * 0.45, 0.3, r * 0.45, 0.04);
				Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE.value(), 1.2, 0.6);
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!trongCot(p) || !daNhin(i, thayTu.getOrDefault(p.getUUID(), i)) || !da.add(p.getUUID())) continue;
				Chu.nhanh(p, "Ô nặng sập trúng bạn! Lần sau ra khỏi vòng sớm hơn.", ChatFormatting.RED);
				l.trung(t, p);
			}
		}

		/** Vòng dưới đất, vòng đỉnh cột (cao hơn nó là thoát) và ba mũi tên chạy theo chiều trọng lực. */
		private void ve(int i) {
			int mau = nhe ? RGB_NHE : RGB_NANG;
			if (i % 8 == 0) for (Vec3 c : tam) {
				Ve.vong(t.w, Ve.bui(mau, 1.5), c, r);
				Ve.vong(t.w, Ve.bui(mau, 0.8), c.add(0, CAO, 0), r);
			}
			if (i % 6 != 0) return;
			for (Vec3 c : tam) for (int j = 0; j < 3; j++) {
				double xa = j == 0 ? 0 : (j == 1 ? 0.6 : -0.6) * r;
				muiTen(c.add(xa, caoNgon(nhe, i), j == 0 ? 0 : xa * 0.5), mau);
			}
		}

		private void muiTen(Vec3 ngon, int mau) {
			double duoi = nhe ? -1 : 1; // đuôi nằm ngược chiều mũi tên chỉ
			Ve.duong(t.w, Ve.bui(mau, 1.2), ngon, ngon.add(0, 0.9 * duoi, 0), 0.3);
			for (int ben = -1; ben <= 1; ben += 2) {
				Ve.duong(t.w, Ve.bui(mau, 1.2), ngon, ngon.add(0.35 * ben, 0.35 * duoi, 0), 0.25);
				Ve.duong(t.w, Ve.bui(mau, 1.2), ngon, ngon.add(0, 0.35 * duoi, 0.35 * ben), 0.25);
			}
		}
	}

	// ---------- Ghì chân ----------
	private static void de(ServerPlayer p) {
		gan(p.getAttribute(Attributes.JUMP_STRENGTH), KHONG_NHAY);
		gan(p.getAttribute(Attributes.MOVEMENT_SPEED), CHAM_CHAN);
	}

	private static void tha(ServerPlayer p) {
		go(p.getAttribute(Attributes.JUMP_STRENGTH), KHONG_NHAY);
		go(p.getAttribute(Attributes.MOVEMENT_SPEED), CHAM_CHAN);
	}

	/** Chỉ gắn khi chưa có, kẻo tick nào cũng gửi lại chỉ số cho máy người chơi. */
	static void gan(@Nullable AttributeInstance a, AttributeModifier m) {
		if (a != null && !a.hasModifier(m.id())) a.addOrUpdateTransientModifier(m);
	}

	static void go(@Nullable AttributeInstance a, AttributeModifier m) {
		if (a != null) a.removeModifier(m.id());
	}

	/**
	 * Boss bị cho choáng từ ngoài chiêu này (ví dụ nửa kia của chiêu ghép) thì trận ngừng gọi tick mà không gọi dut(): người đã bước ra khỏi
	 * ô vẫn bị ghì. Việc nền này vẫn chạy lúc boss choáng, thấy chiêu đứng một nhịp thì trả chân; chiêu chạy lại thì ô ghì lại như thường.
	 */
	static Chieu.Dien canhChan(IntSupplier nhip, BooleanSupplier xong, Runnable tha) {
		int[] truoc = {-1};
		return x -> {
			if (xong.getAsBoolean()) return false;
			if (nhip.getAsInt() == truoc[0]) tha.run();
			truoc[0] = nhip.getAsInt();
			return true;
		};
	}

	// ---------- Phần tính thuần, thử được ngoài game ----------
	static boolean nhe(double nang) {
		return nang >= 0.5;
	}

	/** (dx, dy, dz): vị trí chân so với tâm ô. */
	static boolean trongO(double dx, double dy, double dz, double r) {
		return Math.hypot(dx, dz) < r + 0.25 && dy > DUOI && dy < CAO;
	}

	static boolean trongMotO(Vec3 chan, Vec3[] tam, double r) {
		for (Vec3 c : tam) if (trongO(chan.x - c.x, chan.y - c.y, chan.z - c.z, r)) return true;
		return false;
	}

	/** Ô đầu dưới chân mốc, hai ô kia thành tam giác đều ngả về giữa sân, mép cách nhau ít nhất KHE. */
	static Vec3[] choO(Vec3 moc, Vec3 nha, double r, double them, double lechDo) {
		Vec3 h = Mau.xoayNgang(Mau.huong(moc, nha), lechDo);
		double canh = 2 * r + KHE + them;
		return new Vec3[] {moc, moc.add(Mau.xoayNgang(h, 30).scale(canh)), moc.add(Mau.xoayNgang(h, -30).scale(canh))};
	}

	static boolean daNhin(int nay, int thayTu) {
		return nay - thayTu >= KIP_NHIN;
	}

	/** Tiếng báo đi lên cho ô nhẹ, đi xuống cho ô nặng. */
	static double caoDo(boolean nhe, int i, int bao) {
		double tien = 1.1 * i / bao;
		return nhe ? 0.6 + tien : 1.7 - tien;
	}

	/** Độ cao đầu mũi tên ở tick i: trôi lên với ô nhẹ, trôi xuống với ô nặng. */
	static double caoNgon(boolean nhe, int i) {
		double pha = (i % 24) / 24.0;
		return nhe ? 0.9 + 1.4 * pha : 1.8 - 1.4 * pha;
	}
}
