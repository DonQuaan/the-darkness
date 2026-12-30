package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tế Tư: giữ máu cho đội, xoá hiệu ứng xấu, đỡ người gục dậy từ xa. Mọi lượng hồi tính theo phần máu tối đa của NGƯỜI ĐƯỢC HỒI.
 * Đi một mình (không ai trong 48 khối) thì đánh mạnh hơn, Chuyền Lửa và Đèn Không Tắt quay về hồi cho chính mình.
 */
public final class VaiTeTu implements Vai {
	static final String CHUYEN_LUA = "chuyen_lua", GOI_SUONG = "goi_suong";
	/** Hơi Ấm mỗi nhịp 10 tick: 0,6 % mỗi giây. */
	static final double AM_NHIP = 0.003;
	static final double LUA = 0.14, LUA_NAY = 0.60, LUA_MINH = 0.20;
	static final double TRAN_HOI = 0.25;
	static final int CUA_SO = 200, SO_LUA = 3, MIEN = 80, GIU_AM = 20;
	static final double GAY_MOT_MINH = 1.32;
	private static final double TAM_AM = 10, TAM_LUA = 16, TAM_GOI = 10;
	/** Số tick ngọn lửa bay từ người này sang người kia. */
	private static final int BAY = 6;
	private static final int MAU_LUA = 0xFFC46B, MAU_SUONG = 0xBFEFFF;
	/** Tiếng riêng của vai, chồng lên tiếng của hệ vũ khí. */
	static final String TIENG_LUA = "block.campfire.crackle", TIENG_CHAM = "block.amethyst_block.chime", TIENG_GOI = "entity.generic.splash",
		TIENG_TRONG = "block.bell.resonate", TIENG_DEN = "block.bell.use", TIENG_DAY = "block.beacon.activate";

	/** Trạng thái của một Tế Tư. */
	private static final class Den {
		/** Điểm vừa kiếm được, nhip() chuyển sang vạch của khung. */
		double vach;
		boolean motMinh;
		int nhip, lucVe = -1000;
	}

	/** Một lượt Chuyền Lửa đang bay; chia là phần cho bạn được giữ khi quanh đây có Tế Tư khác. */
	private record Lua(Luot l, Den d, He h, List<ServerPlayer> ds, double chia) {}

	/** Ai đang sưởi cho người này, và lần gần nhất. */
	private record Am(UUID den, int luc) {}

	private static final Map<UUID, Den> DEN = new HashMap<>();
	/** Theo người ĐƯỢC hồi, chung cho mọi Tế Tư. */
	private static final Map<UUID, SoHoi> DA_HOI = new HashMap<>();
	private static final Map<UUID, Am> SUOI = new HashMap<>();

	// ---------- Tính toán thuần ----------

	/** Sổ hồi của một người trong 10 giây gần nhất, đơn vị phần máu tối đa. */
	static final class SoHoi {
		private record Lan(int luc, double phan) {}

		private final ArrayDeque<Lan> ds = new ArrayDeque<>();

		/** Bỏ các lần đã quá cửa sổ; đồng hồ quay về 0 (mở lại server) thì lần cũ cũng bỏ. */
		boolean trong(int nay) {
			ds.removeIf(x -> nay - x.luc >= CUA_SO || x.luc > nay);
			return ds.isEmpty();
		}

		/** Còn được hồi thêm bao nhiêu phần máu. */
		double con(int nay) {
			trong(nay);
			double t = 0;
			for (Lan x : ds) t += x.phan;
			return Math.max(0, TRAN_HOI - t);
		}

		void ghi(int nay, double phan) {
			if (phan > 0) ds.add(new Lan(nay, phan));
		}
	}

	/** Phần máu của lượt lửa thứ i (từ 0). */
	static double phanLua(int i, boolean motMinh, double hieuQua) {
		return (motMinh ? LUA_MINH : LUA * Math.pow(LUA_NAY, i)) * hieuQua;
	}

	/** Phần máu thật sự hồi: không quá chỗ đang thiếu, không quá phần còn được nhận. */
	static double phanHoi(double xin, double mauCon, double conNhan) {
		if (!Double.isFinite(xin) || !Double.isFinite(mauCon)) return 0;
		return Math.max(0, Math.min(xin, Math.min(1 - mauCon, conNhan)));
	}

	/**
	 * Thứ tự lửa đi: bạn thấp máu nhất trước, rồi những người thấp kế tiếp, kể cả chính Tế Tư (chỉ số 0). mau[i] từ 1 trở lên là không cần hồi.
	 * Tế Tư chỉ được nhận đầu tiên khi không bạn nào cần.
	 */
	static List<Integer> thuTuLua(double[] mau) {
		List<Integer> ds = new ArrayList<>();
		for (int i = 0; i < mau.length; i++) if (mau[i] < 0.999) ds.add(i);
		ds.sort(Comparator.comparingDouble(i -> mau[i]));
		if (ds.size() > 1 && ds.getFirst() == 0) {
			ds.removeFirst();
			ds.add(1, 0);
		}
		return List.copyOf(ds.subList(0, Math.min(SO_LUA, ds.size())));
	}

	/** Lời báo khi không còn ai để chuyền lửa. */
	static String khongAi(boolean motMinh, boolean dangTiec, boolean daDu) {
		if (motMinh) return "Bạn đang đầy máu, để dành lửa đã";
		if (dangTiec) return "Bạn ấy đang giữa Bữa Tiệc Tro, chưa hồi được";
		return daDu ? "Bạn bè vừa nhận đủ 25 % máu, đợi vài giây rồi chuyền tiếp" : "Chưa ai trong 16 khối cần thêm lửa";
	}

	/** Hơi Ấm không cộng: người đang được Tế Tư khác sưởi trong một giây vừa rồi thì thôi. */
	static boolean duocSuoi(boolean cungDen, int luc, int nay) {
		return cungDen || nay - luc >= GIU_AM || luc > nay;
	}

	/** Vạch chờ sau khi bù thêm chừng này phần máu: mỗi 1 % là một điểm, giữ tối đa 100. */
	static double vachSau(double vach, double phan) {
		return Math.min(100, vach + Math.max(0, phan) * 100);
	}

	/** Báo gì khi vạch đổi từ truoc sang sau: 2 vừa đầy, 1 qua một nấc mười điểm và đã 2 giây chưa vẽ, 0 im lặng. */
	static int baoVach(double truoc, double sau, int tuLanVe) {
		if (sau >= SoVai.VACH_DAY) return truoc < SoVai.VACH_DAY ? 2 : 0;
		return (int) (sau / 10) > (int) (truoc / 10) && tuLanVe >= 40 ? 1 : 0;
	}

	/** Số tick miễn hiệu ứng, ít nhất một giây để người được gội kịp bước ra. */
	static int soMien(double hieuQua) {
		return Math.max(20, (int) Math.round(MIEN * hieuQua));
	}

	/** Hiệu ứng xấu nào đáng xoá trước: số lớn hơn. cap từ 0; con là số tick còn lại. */
	static int nang(String ma, int cap, int con) {
		int goc = switch (ma) {
			case "minecraft:wither" -> 100;
			case "minecraft:poison", "minecraft:freezing" -> 80;
			case "minecraft:levitation" -> 70;
			case "minecraft:slowness", "minecraft:weakness" -> 60;
			case "minecraft:blindness" -> 55;
			case "minecraft:darkness" -> 50;
			case "minecraft:mining_fatigue", "minecraft:nausea" -> 35;
			case "minecraft:hunger", "minecraft:unluck", "minecraft:glowing" -> 10;
			default -> 45;
		};
		return goc + 8 * Math.clamp(cap, 0, 6) - (con <= 20 ? 40 : 0);
	}

	static double phanDay(int bac, double hieuQua) {
		return Math.max(0.10, (bac < 8 ? 0.20 : 0.35) * hieuQua);
	}

	static int soDay(int bac) {
		return bac < 8 ? 1 : Integer.MAX_VALUE;
	}

	static double tamDay(int bac) {
		return bac < 8 ? 12 : 20;
	}

	static double heDanh(boolean motMinh, boolean nguoiDanh) {
		return motMinh && nguoiDanh ? GAY_MOT_MINH : 1;
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!conDung(l.p())) return false;
		return switch (maChieu) {
			case CHUYEN_LUA -> chuyenLua(l);
			case GOI_SUONG -> goiSuong(l);
			default -> false;
		};
	}

	private static boolean chuyenLua(Luot l) {
		ServerPlayer p = l.p();
		Den d = den(p);
		d.motMinh = SoVai.motMinh(p);
		int nay = Nhip2.tick();
		List<ServerPlayer> ai = new ArrayList<>(List.of(p));
		boolean dangTiec = false;
		for (ServerPlayer q : ban(l, TAM_LUA)) {
			if (Guc.dangGuc(q)) continue;
			if (!VaiCuongChien.dangTiec(q)) ai.add(q);
			else if (mau(q) < 0.999) dangTiec = true;
		}
		double[] mau = new double[ai.size()];
		boolean daDu = false;
		for (int i = 0; i < mau.length; i++) {
			mau[i] = mau(ai.get(i));
			if (i == 0 || mau[i] >= 0.999 || conNhan(ai.get(i), nay) > 0.005) continue;
			mau[i] = 1;
			daDu = true;
		}
		List<ServerPlayer> ds = thuTuLua(mau).stream().map(ai::get).toList();
		if (ds.isEmpty()) {
			Chu.nhanh(p, khongAi(d.motMinh, dangTiec, daDu), ChatFormatting.GRAY);
			return false;
		}
		He h = he(p);
		tieng(p.level(), p.position(), TIENG_LUA, 1, 1.2);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 0.4f, 1.5f);
		double chia = SoVai.phanChoBan(p);
		if (chia < 1 && ds.getFirst() != p) Chu.nhanh(p, "Có Tế Tư khác ở gần, lửa của bạn chỉ còn " + Math.round(chia * 100) + " %", ChatFormatting.YELLOW);
		nayLua(new Lua(l, d, h, ds, chia), 0, tayDen(p));
		return true;
	}

	/** Lửa bay tới người thứ i, chạm thì hồi rồi bay tiếp từ đó. Người nhận mất giữa đường thì bay thẳng sang người sau. */
	private static void nayLua(Lua x, int i, Vec3 tu) {
		if (i >= x.ds.size()) return;
		ServerPlayer p = x.l.p(), q = x.ds.get(i);
		Den d = x.d;
		He h = x.h;
		ServerLevel w = p.level();
		ParticleOptions lua = new DustParticleOptions(MAU_LUA, 1.3f);
		Nhip2.lap(1, BAY, k -> {
			if (DEN.get(p.getUUID()) != d) return false;
			if (!conDung(q) || q.level() != w) {
				nayLua(x, i + 1, tu);
				return false;
			}
			Vec3 toi = giua(q);
			double t = (k + 1.0) / BAY;
			Vec3 c = tu.lerp(toi, t).add(0, Math.sin(t * Math.PI) * 1.2, 0);
			hat(w, lua, c, 4, 0.08, 0);
			hat(w, h.hat(), c, 2, 0.05, 0.01);
			if (k < BAY - 1) return true;
			hoi(p, d, q, phanLua(i, d.motMinh && q == p, x.l.hieuQua() * (q == p ? 1 : x.chia)));
			vong(w, lua, q.position(), 0.8, 12);
			hat(w, h.hat(), toi, 10, 0.35, 0.02);
			tieng(w, toi, TIENG_CHAM, 1, 1 + 0.25 * i);
			nayLua(x, i + 1, toi);
			return false;
		});
	}

	private static boolean goiSuong(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		He h = he(p);
		ParticleOptions suong = new DustParticleOptions(MAU_SUONG, 1.1f);
		double chia = SoVai.phanChoBan(p);
		int so = 0;
		List<ServerPlayer> ai = new ArrayList<>(ban(l, TAM_GOI));
		ai.add(p);
		for (ServerPlayer q : ai) {
			MobEffectInstance xau = Guc.dangGuc(q) ? null : nangNhat(q);
			if (xau == null) continue;
			so++;
			var loai = xau.getEffect();
			goHan(q, loai);
			Nhip2.lap(1, soMien(l.hieuQua() * (q == p ? 1 : chia)), k -> {
				if (!q.isAlive() || q.isRemoved()) return false;
				goHan(q, loai);
				if (k % 10 == 0 && q.level() instanceof ServerLevel qw) vong(qw, suong, q.position(), 0.7, 6);
				return true;
			});
			hat(w, suong, giua(q).add(0, 1.2, 0), 14, 0.3, 0);
			hat(w, h.hat(), giua(q), 8, 0.4, 0.02);
			q.sendOverlayMessage(Chu.hien("Đã gội sạch: ", ChatFormatting.AQUA).append(loai.value().getDisplayName())); // tên hiệu ứng theo tiếng của máy người chơi
		}
		if (so == 0) {
			Chu.nhanh(p, "Chưa ai trong 10 khối dính hiệu ứng xấu", ChatFormatting.GRAY);
			return false;
		}
		loang(p, suong, TAM_GOI);
		tieng(w, p.position(), TIENG_GOI, 0.8, 1.5);
		tieng(w, p.position(), TIENG_TRONG, 0.7, 1.7);
		return true;
	}

	/** Hiệu ứng vô hạn là luật của trận hay lời nguyền có chủ ý nên không đụng, kể cả trong lúc đang miễn. */
	static boolean xoaDuoc(@Nullable MobEffectInstance x) {
		return x != null && !x.isInfiniteDuration() && x.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
	}

	/** Gỡ phần có hạn. Game cất hiệu ứng yếu hơn mà dài hơn ở lớp dưới, removeEffect bỏ cả hai: phần vô hạn nằm dưới phải trả lại. */
	private static void goHan(ServerPlayer q, Holder<MobEffect> loai) {
		MobEffectInstance x = q.getEffect(loai);
		if (!xoaDuoc(x)) return;
		MobEffectInstance duoi = lopVoHan(x);
		q.removeEffect(loai);
		if (duoi != null) q.addEffect(duoi);
	}

	/** Lớp vô hạn đang bị x đè, null khi không có. Game giữ các lớp dưới ở trường kín, chỉ bản ghi của hiệu ứng mới cho thấy. */
	static @Nullable MobEffectInstance lopVoHan(MobEffectInstance x) {
		if (!(MobEffectInstance.CODEC.encodeStart(NbtOps.INSTANCE, x).result().orElse(null) instanceof CompoundTag goc)) return null;
		for (CompoundTag t = goc.getCompound("hidden_effect").orElse(null); t != null; t = t.getCompound("hidden_effect").orElse(null)) {
			if (t.getIntOr("duration", 0) != MobEffectInstance.INFINITE_DURATION) continue;
			CompoundTag rieng = t.copy();
			rieng.put("id", goc.get("id"));
			return MobEffectInstance.CODEC.parse(NbtOps.INSTANCE, rieng).result().orElse(null);
		}
		return null;
	}

	/** Hiệu ứng xấu nặng nhất còn xoá được. */
	private static @Nullable MobEffectInstance nangNhat(ServerPlayer q) {
		MobEffectInstance ra = null;
		int cao = Integer.MIN_VALUE;
		for (MobEffectInstance x : q.getActiveEffects()) {
			if (!xoaDuoc(x)) continue;
			int n = nang(x.getEffect().getRegisteredName(), x.getAmplifier(), x.getDuration());
			if (n > cao) {
				cao = n;
				ra = x;
			}
		}
		return ra;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		double tam = tamDay(l.bac()), phan = phanDay(l.bac(), l.hieuQua() * SoVai.phanChoBan(p));
		List<ServerPlayer> guc = new ArrayList<>(ban(l, tam));
		guc.removeIf(q -> !Guc.dangGuc(q));
		guc.sort(Comparator.comparingDouble(q -> q.distanceToSqr(p)));
		He h = he(p);
		int so = 0;
		for (ServerPlayer q : guc) {
			if (so >= soDay(l.bac())) break;
			if (!Guc.ep(q, false)) continue;
			dq2raid.DqRaid2.doDay(p, q); // điểm đỡ dậy của trận về đúng Tế Tư, không đoán cho người đứng gần
			float truoc = q.getHealth();
			q.setHealth(Math.max(q.getHealth(), (float) (q.getMaxHealth() * phan)));
			SoVai.ghiTro(p, q.getHealth() - truoc);
			so++;
			cot(q, h);
			Chu.nhanh(q, p.getGameProfile().name() + " vừa thắp lại đèn cho bạn. Đứng dậy, lùi ra uống máu đã!", ChatFormatting.GOLD);
		}
		if (so == 0) {
			Den d = den(p);
			d.motMinh = SoVai.motMinh(p);
			if (!d.motMinh || mau(p) >= 0.95) {
				Chu.nhanh(p, d.motMinh ? "Bạn còn khoẻ, giữ đèn cho lúc nguy" : "Chưa có bạn nào gục trong " + (int) tam + " khối", ChatFormatting.GRAY);
				return false;
			}
			double vach = d.vach;
			hoi(p, d, p, phan);
			d.vach = vach; // tuyệt kỹ không tự nạp lại vạch của chính nó
			cot(p, h);
		} else {
			Chu.nhanh(p, "Đã đỡ " + so + " người dậy", ChatFormatting.GOLD);
		}
		loang(p, new DustParticleOptions(MAU_LUA, 1.6f), tam);
		tieng(p.level(), p.position(), TIENG_DEN, 1.4, 0.8);
		tieng(p.level(), p.position(), TIENG_DAY, 1, 1.4);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 0.8f, 0.8f);
		return true;
	}

	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		int nay = Nhip2.tick();
		Den d = den(p);
		d.motMinh = SoVai.motMinh(p);
		if (++d.nhip % 20 == 0) {
			DA_HOI.values().removeIf(s -> s.trong(nay));
			SUOI.values().removeIf(a -> duocSuoi(false, a.luc, nay));
		}
		if (!conDung(p)) return;
		boolean ve = d.nhip % 4 == 0, coAi = false;
		for (ServerPlayer q : ban(l, TAM_AM)) {
			if (!conDung(q) || mau(q) >= 0.999) continue;
			Am a = SUOI.get(q.getUUID());
			if (a != null && !duocSuoi(a.den.equals(p.getUUID()), a.luc, nay)) continue;
			SUOI.put(q.getUUID(), new Am(p.getUUID(), nay));
			if (hoi(p, d, q, AM_NHIP * l.hieuQua()) <= 0) continue;
			coAi = true;
			if (ve) hat(p.level(), new DustParticleOptions(MAU_LUA, 0.8f), giua(q), 2, 0.3, 0);
		}
		if (ve && coAi) hat(p.level(), he(p).hat(), tayDen(p), 3, 0.1, 0.01);
		nopVach(l, d, nay);
	}

	/** Đưa điểm từ máu đã bù vào vạch của khung mỗi nửa giây, để người chỉ lo hồi máu cũng đầy vạch. datVach không tự báo nên báo ở đây. */
	private static void nopVach(Luot l, Den d, int nay) {
		if (d.vach <= 0) return;
		ServerPlayer p = l.p();
		double truoc = SoVai.vach(p), sau = vachSau(truoc, d.vach / 100);
		d.vach = 0;
		SoVai.datVach(p, sau);
		int bao = l.bac() < SoVai.BAC_TUYET_KY ? 0 : baoVach(truoc, sau, nay - d.lucVe);
		if (bao == 0) return;
		d.lucVe = nay;
		if (bao == 1) {
			Chu.nhanh(p, "Tuyệt kỹ " + SoVai.thanh((int) (sau / 10)) + " " + (int) sau + "/100", ChatFormatting.AQUA);
			return;
		}
		Chu.nhanh(p, ChieuVai.tenTuyetKy(l.vai()) + " đã sẵn sàng: nhìn lên trời rồi bấm phím đổi tay (F)", ChatFormatting.GOLD);
		ChieuVai.tieng(p, true);
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Den x = DEN.get(p.getUUID());
		return x == null ? 1 : heDanh(x.motMinh, d.nguoiDanh());
	}

	@Override
	public void roi(ServerPlayer p) {
		UUID u = p.getUUID();
		DEN.remove(u);
		SUOI.values().removeIf(a -> a.den.equals(u));
		if (DEN.isEmpty()) { // không còn Tế Tư nào: sổ hồi hết việc
			DA_HOI.clear();
			SUOI.clear();
		}
	}

	// ---------- Đồ dùng ----------

	private static Den den(ServerPlayer p) {
		return DEN.computeIfAbsent(p.getUUID(), u -> new Den());
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Bạn trong tầm, kể cả người đang gục, không kể chính mình. */
	private static List<ServerPlayer> ban(Luot l, double tam) {
		ServerPlayer p = l.p();
		List<ServerPlayer> ra = new ArrayList<>();
		for (ServerPlayer q : l.doi()) {
			if (q != p && q.isAlive() && !q.isRemoved() && !q.isSpectator() && q.level() == p.level() && q.distanceToSqr(p) <= tam * tam) ra.add(q);
		}
		return ra;
	}

	/** Phần máu đang còn; số hỏng thì coi như đầy để không đụng vào. */
	private static double mau(ServerPlayer q) {
		double v = q.getHealth() / (double) q.getMaxHealth();
		return Double.isFinite(v) ? v : 1;
	}

	private static double conNhan(ServerPlayer q, int nay) {
		SoHoi s = DA_HOI.get(q.getUUID());
		return s == null ? TRAN_HOI : s.con(nay);
	}

	/** Hồi cho q, trả phần máu thật sự bù được. Trần 25 % mỗi 10 giây chỉ tính với bạn; tự hồi đã có hồi chiêu giữ. */
	private static double hoi(ServerPlayer p, Den d, ServerPlayer q, double xin) {
		if (VaiCuongChien.dangTiec(q)) return 0; // máu vừa bù sẽ bị kéo về ngay tick sau, tính vạch là nạp không
		int nay = Nhip2.tick();
		double phan = phanHoi(xin, mau(q), q == p ? 1 : conNhan(q, nay));
		if (phan <= 0) return 0;
		float truoc = q.getHealth();
		q.heal((float) (phan * q.getMaxHealth()));
		double that = (q.getHealth() - truoc) / (double) q.getMaxHealth();
		if (!(that > 0)) return 0;
		if (q != p) {
			DA_HOI.computeIfAbsent(q.getUUID(), u -> new SoHoi()).ghi(nay, that);
			SoVai.ghiTro(p, q.getHealth() - truoc);
		}
		d.vach = vachSau(d.vach, that);
		return that;
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là quang. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		String ma = o == null ? "" : Json2.chu(o, "he", "");
		return He.cua(ma.isEmpty() ? "quang" : ma);
	}

	private static Vec3 giua(ServerPlayer q) {
		return q.position().add(0, q.getBbHeight() * 0.6, 0);
	}

	/** Chỗ ngọn đèn: ngang ngực, nhích ra trước. */
	private static Vec3 tayDen(ServerPlayer p) {
		return giua(p).add(p.getLookAngle().scale(0.5));
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, h, c.add(Math.cos(g) * r, 0.15, Math.sin(g) * r), 1, 0, 0);
		}
	}

	/** Vòng sáng loang từ chân người thắp đèn ra tới mép tầm, để ai cũng thấy chiêu với tới đâu. */
	private static void loang(ServerPlayer p, ParticleOptions h, double tam) {
		ServerLevel w = p.level();
		Vec3 c = p.position();
		Nhip2.lap(2, 5, k -> {
			vong(w, h, c, tam * (k + 1) / 5, 12 + 8 * k);
			return true;
		});
	}

	/** Cột sáng trên người vừa được thắp lại đèn, còn một giây rưỡi. */
	private static void cot(ServerPlayer q, He h) {
		ParticleOptions lua = new DustParticleOptions(MAU_LUA, 1.4f);
		Nhip2.lap(3, 10, k -> {
			if (!q.isAlive() || q.isRemoved()) return false;
			ServerLevel w = q.level();
			for (int i = 0; i < 6; i++) hat(w, lua, q.position().add(0, i * 0.6, 0), 1, 0.12, 0);
			hat(w, h.hat(), giua(q), 3, 0.3, 0.03);
			return true;
		});
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
