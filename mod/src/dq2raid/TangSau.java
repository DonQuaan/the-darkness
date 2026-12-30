package dq2raid;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tầng sâu vô hạn: tầng càng cao quái càng trâu và đau, cứ 5 tầng thêm một khế (dq2/raid/khe_*.json) đổi hẳn luật chơi, mỗi khế kèm một lợi.
 * Phép tính và luật đòn nằm ở hàm thuần và lớp Cuoc; phần đụng game chỉ dựng cảnh và báo người chơi. Tầng đã thắng (raid2.tang) do phần
 * khác ghi, ở đây chỉ đọc. Khế do phần khác thêm vào Tran.khe() cũng được thi hành.
 */
public final class TangSau implements Goi2, MoRaid.Nghe {
	private static final String GOI = "raid-sau", SO = "raid2_sau", TRANG = "raid2.sau", TRANG_KHE = "raid2.khe";
	private static final String THE_QUAI = "dq2raid", THE_TRUM = "dqboss";
	static final int TRAN_HE = 20, MOI_KHE = 5, TOP = 10, BUOC = 10;
	/** Chạy trước nhịp chung của 2.0 ở cuối tick, tức trước khi gói khác kịp dựng người vừa gục. */
	private static final Identifier TRUOC_NHIP = Identifier.fromNamespaceAndPath("dq2", "raid_sau");
	/** Mỗi mã là một luật có mã thi hành ở dưới; tệp khe_ nào không nằm đây thì không được bốc. */
	static final List<String> LUAT = List.of("khe_den_tat", "khe_xac_nuoi_trum", "khe_khat_chien", "khe_bay_lua", "khe_gio_xoay", "khe_con_mat",
		"khe_gio_nguoc", "khe_giap_day", "khe_tay_nang", "khe_quen_don", "khe_no_mau", "khe_vo_bay", "khe_nguoi_tay", "khe_dong_ho_cat",
		"khe_nhin_mieng", "khe_tro_tan");

	// ---------- Số thuần ----------
	static double heMau(int tang) {
		return Math.min(TRAN_HE, 1 + 0.18 * Math.pow(Math.max(0, tang - 1), 0.85));
	}

	static double heDau(int tang) {
		return Math.min(TRAN_HE, 1 + 0.10 * Math.pow(Math.max(0, tang - 1), 0.8));
	}

	static int soKhe(int tang, int co) {
		return Math.clamp(tang / MOI_KHE, 0, co);
	}

	/** Bốc can khế khác nhau, không lấy lại khế đang chịu. */
	static List<String> boc(Collection<String> tat, Collection<String> daCo, int can, RandomGenerator r) {
		List<String> con = new ArrayList<>(tat), ra = new ArrayList<>();
		con.removeAll(daCo);
		while (ra.size() < can && !con.isEmpty()) ra.add(con.remove(r.nextInt(con.size())));
		return ra;
	}

	/** Đồng hồ cát: 0 khi còn trong hạn, sau đó cứ mỗi buoc tick thêm một nấc. */
	static int capCat(int tuoi, int han, int buoc, int toiDa) {
		return tuoi < han ? 0 : Math.min(toiDa, 1 + (tuoi - han) / Math.max(1, buoc));
	}

	static double banKinh(int dot, double dau, double bot, double itNhat) {
		return Math.max(itNhat, dau - bot * Math.max(0, dot - 1));
	}

	/** Máu sau khi hạ quái: từ mức đang giữ cộng thêm, không quá tối đa. */
	static float hoiKhiHa(float tran, float mau, float hoi, float toiDa) {
		return Math.min(toiDa, Math.min(tran < 0 ? mau : tran, mau) + hoi);
	}

	/** Những con đứng cạnh đủ soCon con khác trong tầm r. */
	static Set<UUID> coBay(Map<UUID, Vec3> cho, double r, int soCon) {
		Set<UUID> ra = new HashSet<>();
		cho.forEach((u, v) -> {
			if (cho.values().stream().filter(x -> x != v && x.distanceToSqr(v) <= r * r).count() >= soCon) ra.add(u);
		});
		return ra;
	}

	static String phut(int giay) {
		return String.format(Locale.ROOT, "%d:%02d", giay / 60, giay % 60);
	}

	// ---------- Bảng kỷ lục ----------
	private static boolean hon(int tang, int giay, JsonObject cu) {
		int t = Json2.nguyen(cu, "tang", 0);
		return tang > t || tang == t && giay < Json2.nguyen(cu, "giay", Integer.MAX_VALUE);
	}

	/** doi: mã người (chuỗi) sang tên. Mỗi đội (đúng những người ấy) chỉ giữ thành tích tốt nhất; mỗi người một kỷ lục riêng. */
	static void ghiKyLuc(JsonObject so, Map<String, String> doi, int tang, int giay, int khe) {
		if (doi.isEmpty()) return;
		String ids = String.join(",", doi.keySet().stream().sorted().toList());
		List<JsonObject> bang = new ArrayList<>();
		if (so.get("doi") instanceof JsonArray a) a.forEach(e -> bang.add(e.getAsJsonObject()));
		JsonObject cu = bang.stream().filter(o -> Json2.chu(o, "ids", "").equals(ids)).findFirst().orElse(null);
		if (cu == null || hon(tang, giay, cu)) {
			bang.remove(cu);
			JsonObject o = muc(tang, giay, doi.values());
			o.addProperty("ids", ids);
			o.addProperty("khe", khe);
			bang.add(o);
		}
		bang.sort(Comparator.<JsonObject>comparingInt(o -> -Json2.nguyen(o, "tang", 0)).thenComparingInt(o -> Json2.nguyen(o, "giay", 0)));
		JsonArray moi = new JsonArray();
		bang.stream().limit(TOP).forEach(moi::add);
		so.add("doi", moi);
		if (!(so.get("nguoi") instanceof JsonObject)) so.add("nguoi", new JsonObject());
		JsonObject nguoi = so.getAsJsonObject("nguoi");
		doi.forEach((u, ten) -> {
			if (nguoi.get(u) instanceof JsonObject rieng && !hon(tang, giay, rieng)) return;
			JsonObject o = muc(tang, giay, doi.entrySet().stream().filter(x -> !x.getKey().equals(u)).map(Map.Entry::getValue).toList());
			o.addProperty("ten", ten);
			nguoi.add(u, o);
		});
	}

	private static JsonObject muc(int tang, int giay, Collection<String> ai) {
		JsonObject o = new JsonObject();
		o.addProperty("tang", tang);
		o.addProperty("giay", giay);
		JsonArray a = new JsonArray();
		ai.forEach(a::add);
		o.add("ai", a);
		return o;
	}

	// ---------- Trạng thái một trận ----------
	/** Đòn báo trước (lửa, gió, mắt) chia nhau một lịch: không bao giờ hai lệnh ngược nhau cùng lúc. */
	static final class Lich {
		private final Map<String, Integer> hen = new HashMap<>();
		private int ban;

		/** true: tới lượt đòn này. bao, keo: tick báo trước và tick đòn còn hiệu lực. */
		boolean toi(String ma, int tuoi, int chuKy, int bao, int keo) {
			if (tuoi < hen.computeIfAbsent(ma, k -> chuKy) || tuoi < ban) return false;
			hen.put(ma, tuoi + chuKy);
			ban = tuoi + bao + keo + 40;
			return true;
		}

		/** Đang có lệnh báo trước còn hiệu lực: chữ gợi ý khác đừng đè lên nó trên thanh đồ. */
		boolean dangBao(int tuoi) {
			return tuoi <= ban - 40;
		}
	}

	/** Số đếm riêng của một người. */
	static final class Ai {
		int no, noLuc, lan, vung = -10000, chem = -10000, nhac = -10000;
		@Nullable UUID mucTieu;
		float tran = -1;
		boolean nguoi, ngoai;
		@Nullable Vec3 cho;

		/** Con Mắt đang mở: true đúng lúc bắt gặp người này tự nhúc nhích. Đang chịu đòn (bị hất lùi) thì lấy mốc mới. */
		boolean nhucNhich(Vec3 nay, boolean biDanh, double lech) {
			if (cho == null || biDanh) {
				cho = nay;
				return false;
			}
			if (nguoi || Math.hypot(nay.x - cho.x, nay.z - cho.z) <= lech) return false;
			return nguoi = true;
		}
	}

	record Tro(Vec3 cho, int no) {}

	static final class Cuoc {
		final Map<String, JsonObject> khe = new LinkedHashMap<>();
		/** Khế do tầng sâu tự thêm, rút lại khi công tắc tắt. */
		final Set<String> cuaToi = new HashSet<>();
		final Map<UUID, Ai> ai = new HashMap<>();
		final Map<UUID, Mob> quai = new HashMap<>();
		final Set<UUID> che = new HashSet<>();
		final Map<UUID, String> ten = new LinkedHashMap<>();
		final List<Vec3> lua = new ArrayList<>();
		final List<Tro> tro = new ArrayList<>();
		final int batDau;
		boolean dang;
		int dot, tuoi, lucDot, catCap, luaNo, gioNo, matNo, matHet;
		Lich lich = new Lich();
		/** Lý do đòn vừa tính bị yếu đi, rỗng khi đủ sức. */
		String lyDo = "";

		Cuoc(int batDau) {
			this.batDau = batDau;
		}

		Ai ai(UUID u) {
			return ai.computeIfAbsent(u, k -> new Ai());
		}

		boolean co(String ma) {
			return khe.containsKey(ma);
		}

		double so(String ma, String k, double macDinh) {
			JsonObject o = khe.get(ma);
			return o != null && o.get("so") instanceof JsonObject s ? Json2.so(s, k, macDinh) : macDinh;
		}

		int tick(String ma, String k, double giay) {
			return (int) Math.round(so(ma, k, giay) * 20);
		}

		/** Đọc lại danh sách khế của trận; trả những khế mới xuất hiện. */
		List<String> nap(Collection<String> ds, Map<String, JsonObject> kho) {
			List<String> moi = ds.stream().filter(m -> kho.containsKey(m) && !khe.containsKey(m)).distinct().toList();
			khe.keySet().retainAll(ds);
			moi.forEach(m -> khe.put(m, kho.get(m)));
			return moi;
		}

		void moDot(int dot, int nay) {
			hetDot();
			this.dot = dot;
			lucDot = nay;
			dang = true;
		}

		void hetDot() {
			dang = false;
			tuoi = catCap = luaNo = gioNo = matNo = matHet = 0;
			lich = new Lich();
			lua.clear();
			tro.clear();
			che.clear();
			quai.clear();
			ai.values().forEach(a -> {
				a.no = a.lan = 0;
				a.tran = -1;
				a.mucTieu = null;
				a.nguoi = a.ngoai = false;
			});
		}

		private double yeu(double he, String ma, double macDinh, String vi) {
			lyDo = vi;
			return he * so(ma, "he", macDinh);
		}

		/** Hệ số đòn người đánh quái. laDan: đạn bay; phep: đòn của chiêu hay của thú nuôi; nhayBo: đang rơi bổ xuống. */
		double gay(UUID u, UUID doi, boolean trum, boolean laDan, boolean phep, boolean nhayBo, double khoang, int nay) {
			Ai a = ai(u);
			double he = 1;
			lyDo = "";
			boolean quet = a.chem == nay; // cùng một nhát quét trúng nhiều con
			if (co("khe_gio_nguoc") && laDan && khoang > so("khe_gio_nguoc", "xa", 8)) he = yeu(he, "khe_gio_nguoc", 0.35, "Gió ngược cuốn mất đà: áp sát rồi hãy bắn.");
			if (co("khe_giap_day") && !laDan && !phep && !nhayBo) he = yeu(he, "khe_giap_day", 0.55, "Đòn đứng đất bị giáp cản: nhảy lên mà bổ xuống.");
			if (co("khe_tay_nang") && !phep && !quet && nay - a.chem < tick("khe_tay_nang", "nghi", 0.9)) he = yeu(he, "khe_tay_nang", 0.4, "Vung dồn dập thì đòn nhẹ hều: chậm lại một nhịp.");
			if (co("khe_quen_don") && !phep && !trum && !quet) {
				a.lan = doi.equals(a.mucTieu) ? a.lan + 1 : 0;
				a.mucTieu = doi;
				if (a.lan > 0) {
					he *= Math.max(so("khe_quen_don", "it_nhat", 0.4), 1 - so("khe_quen_don", "buoc", 0.12) * a.lan);
					if (a.lan >= 3) lyDo = "Nó quen đòn của bạn rồi: đổi sang con khác.";
				}
			}
			if (co("khe_vo_bay") && che.contains(doi)) he = yeu(he, "khe_vo_bay", 0.5, "Bầy che cho nhau: nhử một con ra chỗ vắng.");
			if (!phep) a.chem = nay;
			a.vung = nay;
			return he;
		}

		/** Hệ số đòn quái đánh người. */
		double chiu(UUID u, int nay) {
			if (!co("khe_no_mau")) return 1;
			Ai a = ai(u);
			if (nay - a.noLuc > tick("khe_no_mau", "nghi", 6)) a.no = 0;
			double he = 1 + so("khe_no_mau", "buoc", 0.12) * a.no;
			a.no = Math.min((int) so("khe_no_mau", "toi_da", 5), a.no + 1);
			a.noLuc = nay;
			return he;
		}
	}

	/** Mọi khế đã làm xong và có mã thi hành. */
	static Map<String, JsonObject> tatKhe() {
		Map<String, JsonObject> ra = new LinkedHashMap<>();
		Kho2.tatCa("raid").forEach((ma, o) -> {
			if (LUAT.contains(ma) && Json2.chu(o, "kieu", "").equals("khe") && !Json2.co(o, "nhap", false)) ra.put(ma, o);
		});
		return ra;
	}

	/** Tổng quà của các khế, theo nguyên liệu. */
	static Map<String, Integer> qua(Collection<JsonObject> khe) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		for (JsonObject o : khe) if (o.get("loi") instanceof JsonObject l && l.has("qua")) ra.merge(Json2.chu(l, "qua", ""), Json2.nguyen(l, "so", 1), Integer::sum);
		return ra;
	}

	static @Nullable Holder<MobEffect> hieuUng(String ten) {
		return switch (ten) {
			case "strength" -> MobEffects.STRENGTH;
			case "speed" -> MobEffects.SPEED;
			case "resistance" -> MobEffects.RESISTANCE;
			case "absorption" -> MobEffects.ABSORPTION;
			case "jump_boost" -> MobEffects.JUMP_BOOST;
			case "haste" -> MobEffects.HASTE;
			case "regeneration" -> MobEffects.REGENERATION;
			default -> null;
		};
	}

	static @Nullable Cuoc cuoc(MoRaid.Tran t) {
		return t.nho().get(GOI) instanceof Cuoc c ? c : null;
	}

	/** Khế Khát Chiến đang chịu và đợt đang đánh: thuốc hồi máu dùng lúc này là phí. */
	static boolean camHoi(MoRaid.Tran t) {
		return cuoc(t) instanceof Cuoc c && c.dang && c.co("khe_khat_chien");
	}

	/** Dựng tầng cho một trận. sau: công tắc raid2.sau; tắt thì trận đánh như tầng 1. */
	static void chuanBi(MoRaid.Tran t, Cuoc c, boolean sau, Map<String, JsonObject> kho, RandomGenerator r) {
		if (sau) {
			if (t.tang() > 1) t.nhanHe(heMau(t.tang()), heDau(t.tang()));
			for (String ma : boc(kho.keySet(), t.khe(), soKhe(t.tang(), kho.size()), r)) {
				t.khe().add(ma);
				c.cuaToi.add(ma);
			}
		}
		c.nap(t.khe(), kho);
	}

	// ---------- Đăng ký ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		LopDon.them("raid2.sau", LuatDon.KHE, TangSau::heDon);
		Nhip2.DUNG_MON.add((p, tay, mon) -> chanAn(p, mon));
		// bùa đứng dậy có thể kéo người lên ngay cuối tick họ gục, trước khi nhịp 10 tick kịp thấy: quên mức máu đang giữ ngay lúc gục
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(TRUOC_NHIP, Event.DEFAULT_PHASE);
		ServerTickEvents.END_SERVER_TICK.register(TRUOC_NHIP, s -> {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				if (Guc.dangGuc(p) && MoRaid.cua.apply(p.getUUID()) instanceof MoRaid.Tran t && cuoc(t) instanceof Cuoc c) c.ai(p.getUUID()).tran = -1;
			}
		});
		So2.trang(TRANG, "Raid", "Tầng sâu", "minecraft:soul_lantern", () -> Bat.co("raid2") && Bat.co("raid2.sau"), TangSau::veBang, (p, n) -> {});
		So2.trang(TRANG_KHE, "Raid", "Khế tầng sâu", "minecraft:paper", () -> Bat.co("raid2") && Bat.co("raid2.sau"), TangSau::veKhe, (p, n) -> {});
	}

	/** Trận đang đánh giữa đợt của người này, ngay trong sân; không thì null. */
	private static @Nullable Cuoc dangDanh(ServerPlayer p) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		return t != null && cuoc(t) instanceof Cuoc c && c.dang && p.level() == t.w() ? c : null;
	}

	private static double heDon(LopDon.Don d) {
		ServerPlayer p = d.nguoi();
		if (!(dangDanh(p) instanceof Cuoc c) || c.khe.isEmpty()) return 1;
		int nay = Nhip2.tick();
		if (!d.nguoiDanh()) {
			double he = c.chiu(p.getUUID(), nay);
			int no = c.ai(p.getUUID()).no;
			if (c.co("khe_no_mau") && no > 0 && !c.lich.dangBao(c.tuoi)) Chu.nhanh(p, "Nợ máu nấc " + no + ": đòn kế đau thêm " + Math.round(c.so("khe_no_mau", "buoc", 0.12) * no * 100) + "%. Lùi ra cho hết nợ.", ChatFormatting.GOLD);
			return he;
		}
		boolean laDan = d.nguon().getDirectEntity() instanceof Projectile;
		// gai trên giáp phản đòn không phải một nhát vung: không tính vào Tay Nặng, Quen Đòn, Giáp Dày
		boolean phep = d.tuChieu() || d.nguon().is(DamageTypes.THORNS) || !laDan && d.nguon().getDirectEntity() != p;
		double he = c.gay(p.getUUID(), d.doi().getUUID(), d.doi().entityTags().contains(THE_TRUM), laDan,
			phep, !p.onGround() && p.fallDistance > 0, p.distanceTo(d.doi()), nay);
		Ai a = c.ai(p.getUUID());
		if (!c.lyDo.isEmpty() && nay - a.nhac >= 60 && !c.lich.dangBao(c.tuoi)) { // người chơi phải hiểu vì sao đòn yếu
			a.nhac = nay;
			Chu.nhanh(p, c.lyDo, ChatFormatting.GRAY);
		}
		return he;
	}

	private static InteractionResult chanAn(ServerPlayer p, ItemStack mon) {
		if (!mon.has(DataComponents.CONSUMABLE) || !(dangDanh(p) instanceof Cuoc c) || !c.co("khe_nhin_mieng")) return InteractionResult.PASS;
		if (p.getHealth() < p.getMaxHealth() * c.so("khe_nhin_mieng", "duoi", 0.3)) return InteractionResult.PASS;
		Chu.nhanh(p, "Giữa đợt chỉ được ăn uống khi máu gần cạn. Đợi giờ nghỉ.", ChatFormatting.YELLOW);
		return InteractionResult.FAIL;
	}

	// ---------- Mốc của trận ----------
	@Override
	public void batDau(MoRaid.Tran t) {
		Cuoc c = new Cuoc(Nhip2.tick());
		t.nho().put(GOI, c);
		boolean sau = Bat.co("raid2.sau");
		chuanBi(t, c, sau, tatKhe(), new Random());
		for (ServerPlayer p : t.nguoi()) c.ten.put(p.getUUID(), p.getGameProfile().name());
		if (sau && t.tang() > 1) for (ServerPlayer p : caDoi(t)) {
			Chu.chat(p, String.format(Locale.forLanguageTag("vi"), "Tầng %d: quái trâu gấp %.1f, đánh đau gấp %.1f.", t.tang(), heMau(t.tang()), heDau(t.tang())), ChatFormatting.GOLD);
		}
		baoKhe(t, c, c.khe.keySet());
	}

	/** Cả đội đang trên máy chủ, kể cả người còn đang được đưa vào: lúc mở trận có thể chưa ai tới sân. */
	private static List<ServerPlayer> caDoi(MoRaid.Tran t) {
		ServerLevel w = t.w();
		if (w == null) return t.nguoi();
		List<ServerPlayer> ra = new ArrayList<>();
		for (UUID u : t.doi()) if (w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) ra.add(p);
		return ra;
	}

	private static void baoKhe(MoRaid.Tran t, Cuoc c, Collection<String> ds) {
		for (ServerPlayer p : caDoi(t)) for (String ma : ds) {
			Chu.chat(p, "Khế " + Json2.chu(c.khe.get(ma), "ten", ma) + ". " + Json2.chu(c.khe.get(ma), "mo_ta", ""), ChatFormatting.LIGHT_PURPLE);
		}
	}

	private static void rutKhe(MoRaid.Tran t, Cuoc c) {
		if (c.cuaToi.isEmpty() || Bat.co("raid2.sau")) return;
		t.khe().removeAll(c.cuaToi);
		c.cuaToi.clear();
		c.khe.keySet().retainAll(t.khe());
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		if (!(cuoc(t) instanceof Cuoc c)) return;
		rutKhe(t, c);
		baoKhe(t, c, c.nap(t.khe(), tatKhe()));
		c.moDot(dot, Nhip2.tick());
		for (JsonObject o : c.khe.values()) {
			if (!(o.get("loi") instanceof JsonObject l) || !(hieuUng(Json2.chu(l, "phuoc", "")) instanceof Holder<MobEffect> h)) continue;
			for (ServerPlayer p : t.nguoi()) p.addEffect(new MobEffectInstance(h, Json2.nguyen(l, "giay", 30) * 20, Json2.nguyen(l, "cap", 0)));
		}
	}

	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		if (cuoc(t) instanceof Cuoc c && c.dang) c.quai.put(m.getUUID(), m);
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		if (!(cuoc(t) instanceof Cuoc c) || !c.dang) return;
		c.quai.remove(m.getUUID());
		ServerLevel w = t.w();
		if (w == null) return;
		if (c.co("khe_khat_chien") && p != null && t.doi().contains(p.getUUID()) && !Guc.dangGuc(p)) {
			Ai a = c.ai(p.getUUID());
			a.tran = hoiKhiHa(a.tran, p.getHealth(), (float) c.so("khe_khat_chien", "hoi", 4), p.getMaxHealth());
			p.setHealth(a.tran);
		}
		if (c.co("khe_tro_tan") && c.tro.size() < 24) {
			c.tro.add(new Tro(m.position(), c.tuoi + c.tick("khe_tro_tan", "tre", 1.5)));
			w.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.7f, 0.6f);
		}
		if (c.co("khe_xac_nuoi_trum")) nuoi(c, w, m);
	}

	private static void nuoi(Cuoc c, ServerLevel w, LivingEntity xac) {
		double r = Math.min(16, c.so("khe_xac_nuoi_trum", "ban_kinh", 10));
		for (Mob x : w.getEntitiesOfClass(Mob.class, xac.getBoundingBox().inflate(r), e -> e != xac && e.isAlive() && e.getHealth() < e.getMaxHealth()
			&& (e.entityTags().contains(THE_TRUM) || e.entityTags().contains(THE_QUAI)))) {
			x.heal((float) (x.getMaxHealth() * c.so("khe_xac_nuoi_trum", x.entityTags().contains(THE_TRUM) ? "trum" : "quai", 0.02)));
			hat(w, ParticleTypes.HEART, x.position().add(0, x.getBbHeight() + 0.3, 0), 3, 0.3);
			hat(w, ParticleTypes.SOUL, xac.position().lerp(x.position(), 0.5).add(0, 1, 0), 4, 0.3);
		}
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoiTran) {
		if (!(cuoc(t) instanceof Cuoc c)) return;
		rutKhe(t, c);
		List<ServerPlayer> ds = t.nguoi();
		Set<UUID> co = new HashSet<>();
		for (ServerPlayer p : ds) {
			co.add(p.getUUID());
			c.ten.put(p.getUUID(), p.getGameProfile().name());
		}
		c.ai.forEach((u, a) -> {
			if (!co.contains(u)) a.tran = -1; // vắng hay chết thì mức máu đang giữ không còn nghĩa
		});
		ServerLevel w = t.w();
		if (w == null || !c.dang || c.khe.isEmpty()) return;
		c.tuoi += BUOC;
		c.quai.values().removeIf(m -> !m.isAlive());
		List<ServerPlayer> dung = ds.stream().filter(p -> !Guc.dangGuc(p)).toList();
		for (ServerPlayer p : ds) if (Guc.dangGuc(p)) c.ai(p.getUUID()).tran = -1;
		Vec3 tam = t.san().tam();
		if (c.co("khe_den_tat")) denTat(c, w, tam, dung);
		if (c.co("khe_khat_chien")) for (ServerPlayer p : dung) {
			Ai a = c.ai(p.getUUID());
			if (a.tran >= 0 && p.getHealth() > a.tran) p.setHealth(a.tran);
			else a.tran = p.getHealth();
		}
		if (c.co("khe_bay_lua")) bayLua(c, w, dung);
		if (c.co("khe_gio_xoay")) gioXoay(c, w, tam, dung);
		if (c.co("khe_con_mat")) conMat(c, w, dung);
		if (c.co("khe_tro_tan")) troTan(c, w, dung);
		if (c.co("khe_vo_bay")) voBay(c, w);
		if (c.co("khe_nguoi_tay") && t.conSong() > 0) nguoiTay(c, dung);
		if (c.co("khe_dong_ho_cat")) dongHo(t, c, w);
	}

	private static void denTat(Cuoc c, ServerLevel w, Vec3 tam, List<ServerPlayer> ds) {
		double r = banKinh(c.dot, c.so("khe_den_tat", "dau", 32), c.so("khe_den_tat", "bot", 4), c.so("khe_den_tat", "it_nhat", 12));
		if (c.tuoi % 20 == 0) vong(w, ParticleTypes.END_ROD, tam, r);
		for (ServerPlayer p : ds) {
			Ai a = c.ai(p.getUUID());
			boolean ngoai = Math.hypot(p.getX() - tam.x, p.getZ() - tam.z) > r;
			if (ngoai) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
			if (ngoai && !a.ngoai && !c.lich.dangBao(c.tuoi)) Chu.nhanh(p, "Ra khỏi vòng sáng nên tối mắt: lùi vào giữa sân.", ChatFormatting.GRAY);
			a.ngoai = ngoai;
		}
	}

	private static void bayLua(Cuoc c, ServerLevel w, List<ServerPlayer> ds) {
		double r = c.so("khe_bay_lua", "ban_kinh", 2.5);
		if (c.lua.isEmpty()) {
			int bao = c.tick("khe_bay_lua", "bao", 2);
			if (!c.lich.toi("lua", c.tuoi, c.tick("khe_bay_lua", "chu_ky", 9), bao, 0)) return;
			for (ServerPlayer p : ds) c.lua.add(p.position());
			c.luaNo = c.tuoi + bao;
			loi(ds, "Nền sắp bốc lửa: bước ra khỏi vòng!", ChatFormatting.RED, SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f);
		}
		for (Vec3 v : c.lua) vong(w, ParticleTypes.FLAME, v, r);
		if (c.tuoi < c.luaNo) return;
		for (Vec3 v : c.lua) {
			hat(w, ParticleTypes.LAVA, v.add(0, 0.2, 0), 14, r / 2);
			for (ServerPlayer p : ds) if (Math.hypot(p.getX() - v.x, p.getZ() - v.z) <= r && Math.abs(p.getY() - v.y) < 3) p.igniteForSeconds((float) c.so("khe_bay_lua", "chay", 4));
		}
		c.lua.clear();
	}

	private static void gioXoay(Cuoc c, ServerLevel w, Vec3 tam, List<ServerPlayer> ds) {
		if (c.gioNo == 0) {
			int bao = c.tick("khe_gio_xoay", "bao", 2);
			if (!c.lich.toi("gio", c.tuoi, c.tick("khe_gio_xoay", "chu_ky", 14), bao, 0)) return;
			c.gioNo = c.tuoi + bao;
			loi(ds, "Gió hú: cúi người để bám đất!", ChatFormatting.RED, SoundEvents.PHANTOM_AMBIENT, 0.6f);
		}
		for (ServerPlayer p : ds) hat(w, ParticleTypes.CLOUD, p.position().add(0, 0.2, 0), 4, 0.9);
		if (c.tuoi < c.gioNo) return;
		c.gioNo = 0;
		double luc = c.so("khe_gio_xoay", "luc", 1.3);
		for (ServerPlayer p : ds) {
			if (p.isShiftKeyDown()) continue;
			Vec3 ra = new Vec3(p.getX() - tam.x, 0, p.getZ() - tam.z);
			ra = (ra.lengthSqr() < 0.25 ? new Vec3(1, 0, 0) : ra.normalize()).scale(luc);
			p.setDeltaMovement(ra.x, 0.45, ra.z);
			if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), p.getDeltaMovement()));
		}
	}

	private static void conMat(Cuoc c, ServerLevel w, List<ServerPlayer> ds) {
		if (c.matNo == 0) {
			int bao = c.tick("khe_con_mat", "bao", 2), mo = c.tick("khe_con_mat", "mo", 2);
			if (!c.lich.toi("mat", c.tuoi, c.tick("khe_con_mat", "chu_ky", 17), bao, mo)) return;
			c.matNo = c.tuoi + bao;
			c.matHet = c.matNo + mo;
			c.ai.values().forEach(a -> {
				a.cho = null;
				a.nguoi = false;
			});
			loi(ds, "Con Mắt sắp mở: đứng yên!", ChatFormatting.RED, SoundEvents.BELL_BLOCK, 0.5f);
			return;
		}
		if (c.tuoi < c.matNo) return;
		for (ServerPlayer p : ds) {
			Ai a = c.ai(p.getUUID());
			hat(w, ParticleTypes.ENCHANT, p.position().add(0, 2.4, 0), 8, 0.2);
			if (a.nhucNhich(p.position(), p.hurtTime > 0, c.so("khe_con_mat", "lech", 0.6))) {
				int tick = c.tick("khe_con_mat", "phat", 4);
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, tick, 1));
				p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, tick, 0));
				Chu.nhanh(p, "Con Mắt thấy bạn động đậy: chân nặng, tay yếu.", ChatFormatting.RED);
			}
		}
		if (c.tuoi < c.matHet) return;
		c.matNo = 0; // phải báo lúc nhắm, không thì người chơi không biết đứng tới bao giờ
		loi(ds.stream().filter(p -> !c.ai(p.getUUID()).nguoi).toList(), "Con Mắt đã nhắm, đi được rồi.", ChatFormatting.GREEN, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f);
	}

	private static void troTan(Cuoc c, ServerLevel w, List<ServerPlayer> ds) {
		double r = c.so("khe_tro_tan", "ban_kinh", 2.5);
		for (Tro x : c.tro) {
			hat(w, ParticleTypes.SMOKE, x.cho().add(0, 0.3, 0), 8, r / 3);
			vong(w, ParticleTypes.SMALL_FLAME, x.cho(), r);
			if (c.tuoi < x.no()) continue;
			hat(w, ParticleTypes.LARGE_SMOKE, x.cho().add(0, 0.6, 0), 30, r / 2);
			w.playSound(null, x.cho().x, x.cho().y, x.cho().z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 0.8f, 0.7f);
			for (ServerPlayer p : ds) if (p.position().distanceToSqr(x.cho()) <= r * r) {
				p.addEffect(new MobEffectInstance(MobEffects.WITHER, c.tick("khe_tro_tan", "giay", 4), 0));
				Chu.nhanh(p, "Đứng trong đám tro lúc nó bùng nên bị héo.", ChatFormatting.RED);
			}
		}
		c.tro.removeIf(x -> c.tuoi >= x.no());
	}

	private static void voBay(Cuoc c, ServerLevel w) {
		Map<UUID, Vec3> cho = new HashMap<>();
		c.quai.forEach((u, m) -> cho.put(u, m.position()));
		c.che.clear();
		c.che.addAll(coBay(cho, c.so("khe_vo_bay", "ban_kinh", 4), (int) c.so("khe_vo_bay", "so_con", 3)));
		for (UUID u : c.che) hat(w, ParticleTypes.ENCHANTED_HIT, c.quai.get(u).position().add(0, c.quai.get(u).getBbHeight() + 0.2, 0), 3, 0.25);
	}

	private static void nguoiTay(Cuoc c, List<ServerPlayer> ds) {
		int cho = c.tick("khe_nguoi_tay", "cho", 6), nay = Nhip2.tick();
		for (ServerPlayer p : ds) {
			if (nay - Math.max(c.ai(p.getUUID()).vung, c.lucDot) <= cho) continue;
			p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0));
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0));
			if (c.tuoi % 40 == 0 && !c.lich.dangBao(c.tuoi)) Chu.nhanh(p, "Tay nguội rồi: đánh trúng một con để ấm lại.", ChatFormatting.GRAY);
		}
	}

	private static void dongHo(MoRaid.Tran t, Cuoc c, ServerLevel w) {
		int cap = capCat(c.tuoi, c.tick("khe_dong_ho_cat", "han", 75), c.tick("khe_dong_ho_cat", "buoc", 20), 3);
		if (cap == 0) return;
		if (cap > c.catCap) {
			c.catCap = cap;
			t.bao("Cát chảy hết: quái nổi điên, nấc " + cap + ". Hạ nhanh lên!");
			w.playSound(null, t.san().tam().x, t.san().tam().y, t.san().tam().z, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4, 1.4f);
		}
		for (Mob m : c.quai.values()) {
			m.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, Math.min(cap, 2) - 1));
			m.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, cap - 1));
		}
	}

	@Override
	public void nguoiChet(MoRaid.Tran t, ServerPlayer p) {
		if (cuoc(t) instanceof Cuoc c) c.ai(p.getUUID()).tran = -1;
	}

	@Override
	public void nghi(MoRaid.Tran t, int dotVuaXong) {
		if (cuoc(t) instanceof Cuoc c) c.hetDot();
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		if (!(cuoc(t) instanceof Cuoc c)) return;
		c.hetDot();
		ServerLevel w = t.w();
		if (kq != MoRaid.KetQua.THANG || w == null) return;
		MinecraftServer s = w.getServer();
		List<UUID> daVao = MayTrang.duPhan(t).stream().filter(c.ten::containsKey).toList(); // nhận lời mà chưa tới sân, hay bỏ đi sớm thì không có phần
		qua(c.khe.values()).forEach((nl, so) -> daVao.forEach(u -> Qua2.trao(s, u, "nl:" + nl, 1, so, "khế tầng sâu")));
		if (!Bat.co("raid2.sau")) return;
		Map<String, String> doi = new LinkedHashMap<>();
		for (UUID u : daVao) doi.put(u.toString(), c.ten.get(u));
		int giay = Math.max(0, Nhip2.tick() - c.batDau) / 20;
		ghiKyLuc(SoTG.so(SO), doi, t.tang(), giay, c.khe.size());
		SoTG.ghi(SO);
		for (ServerPlayer p : t.nguoi()) Chu.chat(p, "Qua tầng " + t.tang() + " trong " + phut(giay) + ". Thành tích đã vào trang Tầng sâu của Sổ.", ChatFormatting.GREEN);
	}

	// ---------- Trang trong Sổ ----------
	private static void veBang(ServerPlayer p, Man m) {
		int ke = (int) Math.min(9999, Math.max(0, HoSo.docSo(p, "raid2.tang")) + 1);
		m.them(Khoi.the(String.format(Locale.forLanguageTag("vi"), "Bạn gọi được tới tầng %d. Ở đó quái trâu gấp %.1f, đau gấp %.1f, kèm %d khế.",
			ke, heMau(ke), heDau(ke), soKhe(ke, tatKhe().size()))).mon("minecraft:soul_lantern"));
		m.them(Khoi.dong("Gọi trận và chọn tầng ở trang Raid. Thắng tầng nào thì mở tầng kế."));
		JsonObject so = SoTG.so(SO);
		if (so.get("nguoi") instanceof JsonObject n && n.get(p.getUUID().toString()) instanceof JsonObject o)
			m.them(Khoi.the("Kỷ lục của bạn: " + dong(o) + (o.getAsJsonArray("ai").isEmpty() ? " một mình" : " cùng " + String.join(", ", Json2.dsChu(o, "ai")))).mon("minecraft:clock"));
		m.them(Khoi.the("Kỷ lục cả máy chủ").mon("minecraft:bell"));
		if (!(so.get("doi") instanceof JsonArray a) || a.isEmpty()) {
			m.them(Khoi.dong("Chưa ai ghi tên. Thắng một trận là có ngay."));
			return;
		}
		for (int i = 0; i < a.size(); i++) m.them(Khoi.muc((i + 1) + ". " + dong(a.get(i).getAsJsonObject()) + ": " + String.join(", ", Json2.dsChu(a.get(i).getAsJsonObject(), "ai"))));
	}

	private static String dong(JsonObject o) {
		return "tầng " + Json2.nguyen(o, "tang", 1) + ", " + phut(Json2.nguyen(o, "giay", 0));
	}

	private static void veKhe(ServerPlayer p, Man m) {
		m.them(Khoi.dong("Cứ " + MOI_KHE + " tầng trận chịu thêm một khế. Quà của khế chỉ trao khi thắng."));
		for (JsonObject o : tatKhe().values()) m.them(Khoi.the(Json2.chu(o, "ten", "")).mon("minecraft:paper")).them(Khoi.dong(Json2.chu(o, "mo_ta", "")));
	}

	private static void vong(ServerLevel w, ParticleOptions hat, Vec3 c, double r) {
		int n = Math.clamp((int) (r * 4), 10, 72);
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			w.sendParticles(hat, true, true, c.x + Math.cos(g) * r, c.y + 0.2, c.z + Math.sin(g) * r, 1, 0, 0, 0, 0);
		}
	}

	private static void hat(ServerLevel w, ParticleOptions hat, Vec3 c, int n, double toa) {
		w.sendParticles(hat, true, true, c.x, c.y, c.z, n, toa, 0.2, toa, 0.01);
	}

	/** Báo một mệnh lệnh (hay hết lệnh): chữ trên thanh đồ và tiếng nghe được ngay chỗ mỗi người. */
	private static void loi(List<ServerPlayer> ds, String chu, ChatFormatting mau, SoundEvent tieng, float cao) {
		for (ServerPlayer p : ds) {
			Chu.nhanh(p, chu, mau);
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), tieng, SoundSource.HOSTILE, 0.9f, cao);
		}
	}
}
