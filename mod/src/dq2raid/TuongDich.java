package dq2raid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tướng địch mang cờ: từ đợt 2, mỗi đợt một con quái được phong tướng và cả đợt chịu một luật chừng nào tướng còn sống.
 * Chữ và số của mười hai luật ở dq2/raid/tg_*.json. Phần quyết định là hàm tĩnh thuần, phần đụng game chỉ thi hành.
 * Trạng thái để trong Tran.nho() nên mất cùng trận, lớp này không giữ gì ở biến tĩnh.
 */
public final class TuongDich implements Goi2, MoRaid.Nghe {
	static final String GOI = "raid-tuong";
	static final String SO = "raid_tuong";
	static final int DOT_DAU = 2;
	/** Chờ tinh anh chừng này tick kể từ con đầu tiên, không thấy thì phong con khoẻ nhất. */
	static final int CHO_TINH_ANH = 60;
	/** Hạ tướng thì cả bầy đứng sững chừng này tick. */
	static final int KHUNG = 40;
	/** Cờ đã gặp trong chừng này lần gần nhất thì tạm chưa ra lại. */
	static final int NHO_GAN = 6;
	static final double CO_TO = 0.2, MAU_THEM = 2;
	/** Vũng độc: độc chỉ cắn khi số tick còn lại chạm bội của 25, nên phải để nó chạy gần cạn rồi mới nạp lại. */
	static final int DOC = 60;
	/** Cờ Săn Mồi nhắc trước khi đánh dấu chừng này tick. */
	private static final int BAO_TRUOC = 20;
	private static final int GIU = 24, VUNG_TOI_DA = 10, BUOC = 10;
	static final Set<String> LUAT = Set.of("tg_hoi_mau", "tg_vung_chan", "tg_vung_doc", "tg_lech_ten", "tg_hieu_lenh", "tg_chieu_quan",
		"tg_dong_long", "tg_san_moi", "tg_man_dem", "tg_an_bong", "tg_khat_mau", "tg_gai");
	private static final Identifier MA_MAU = id("tuong_mau"), MA_TO = id("tuong_to"), MA_VUNG = id("tuong_vung_chan");

	record Luat(String ma, String ten, String moTa, String co, int rgb, JsonObject so) {
		double so(String khoa, double macDinh) {
			return Json2.so(so, khoa, macDinh);
		}

		/** Số ghi bằng giây trong tệp, đổi ra tick. */
		int tick(String khoa, double macDinh) {
			return (int) Math.round(so(khoa, macDinh) * 20);
		}
	}

	record Vung(Vec3 o, int het) {}

	/** Chỗ đứng lần trước của một người và đã đứng yên đó bao lâu. */
	record Dung(Vec3 o, int lau) {}

	static final class TrangThai {
		final Set<String> daDung = new HashSet<>();
		final Map<UUID, Mob> quai = new LinkedHashMap<>();
		final List<Vung> vung = new ArrayList<>();
		final Map<UUID, Dung> dung = new HashMap<>();
		int dot;
		boolean dangDot;
		boolean daPhong;
		int tuoi;
		int choTu = -1;
		@Nullable Mob tuong;
		@Nullable Luat luat;
		int batDau;
		int lan;
		int daGoi;
		@Nullable UUID goiTen;
		int hetGoi;
		/** Loài lính thường đã ra trong đợt: cờ Chiêu Quân chỉ gọi thêm trong số này. */
		final List<String> linh = new ArrayList<>();
		/** Tên con được phong trước và sau khi phong. */
		@Nullable Component tenCu;
		boolean hienCu;
		String ten = "";
		/** Tick của Nhip2 mà cả bầy hết khựng. */
		int khungDen;
	}

	private final Random r;

	TuongDich() {
		this(new Random());
	}

	TuongDich(Random r) {
		this.r = r;
	}

	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			try {
				lechTen(e);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[2.0] tuong dich: loi khi lam lech ten", x);
			}
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			try {
				doiXac(cu, moi);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[2.0] tuong dich: loi khi quai doi xac", x);
			}
		});
		Nhip2.BI_DANH.add((p, ke, nguon, st) -> khatMau(p, ke, st));
		Nhip2.DANH_TRUNG.add((p, doi, nguon, st) -> gai(p, doi, nguon));
	}

	// ---------- phần thuần ----------
	static boolean coTuong(int dot) {
		return dot >= DOT_DAU;
	}

	/** Chiến dịch Săn Tướng có tướng ẩn riêng và phạt khi hạ nhầm lính: chỉ đợt cuối, lúc luật ấy nghỉ, mới có tướng mang cờ. */
	static boolean coTuong(MoRaid.Tran t, int dot) {
		return coTuong(dot) && !(t.chienDich().equals("cd_san_tuong") && dot < t.soDot());
	}

	/** Cờ chưa dùng trong trận; tránh các cờ vừa gặp gần đây nếu còn cờ khác. null khi đã dùng hết. */
	static @Nullable String chonLuat(List<String> tat, Set<String> daDung, List<String> nho, Random r) {
		List<String> con = tat.stream().filter(m -> !daDung.contains(m)).toList();
		if (con.isEmpty()) return null;
		Set<String> gan = new HashSet<>(nho.subList(Math.max(0, nho.size() - NHO_GAN), nho.size()));
		List<String> la = con.stream().filter(m -> !gan.contains(m)).toList();
		List<String> tui = la.isEmpty() ? con : la;
		return tui.get(r.nextInt(tui.size()));
	}

	static boolean phongNgay(boolean tinhAnh, int daCho) {
		return tinhAnh || daCho >= CHO_TINH_ANH;
	}

	/** Trong vòng tròn bán kính tam trên mặt sàn, không lệch quá một tầng. */
	static boolean gan(Vec3 a, Vec3 b, double tam) {
		return Math.hypot(a.x - b.x, a.z - b.z) <= tam && Math.abs(a.y - b.y) <= 4;
	}

	/** Đúng một lần mỗi khi daQua vượt thêm một bội của ky, khi nhịp nhảy buoc tick một. */
	static boolean toiKy(int daQua, int ky, int buoc) {
		return ky > 0 && daQua >= ky && daQua / ky > (daQua - buoc) / ky;
	}

	/** Xoay vận tốc quanh trục đứng một góc (độ); thành phần đứng giữ nguyên. */
	static Vec3 lech(Vec3 v, double goc) {
		double c = Math.cos(Math.toRadians(goc)), s = Math.sin(Math.toRadians(goc));
		return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
	}

	/** Số con khác đứng cạnh con thứ i trong vòng ban. */
	static int demQuanh(List<Vec3> ds, int i, double ban) {
		int n = 0;
		for (int j = 0; j < ds.size(); j++) if (j != i && gan(ds.get(i), ds.get(j), ban)) n++;
		return n;
	}

	static int dungLau(int cu, double daDi, int buoc) {
		return daDi < 0.5 ? cu + buoc : 0;
	}

	static int denLuot(int lan, int so) {
		return so <= 0 ? -1 : Math.floorMod(lan, so);
	}

	static boolean napLai(int conLai) {
		return conLai <= BUOC;
	}

	/** Đúng một lần khi lau vừa chạm mốc dương moc. */
	static boolean vuaQua(int lau, int moc, int buoc) {
		return moc > 0 && lau >= moc && lau - buoc < moc;
	}

	/** Loài đã có chữ Tướng trong tên thì không ghép thêm lần nữa. */
	static String tenTuong(String ten) {
		return ten.contains("Tướng") ? ten : "Tướng " + ten;
	}

	static int soGoi(int daGoi, int toiDa, int moiLan) {
		return Math.max(0, Math.min(moiLan, toiDa - daGoi));
	}

	// ---------- dữ liệu và trạng thái ----------
	static @Nullable Luat doc(String ma) {
		JsonObject o = MoRaid.muc(ma);
		if (o == null) return null;
		JsonObject so = o.get("so") instanceof JsonObject x ? x : new JsonObject();
		return new Luat(ma, Json2.chu(o, "ten", ma), Json2.chu(o, "mo_ta", ""), Json2.chu(o, "co", "white_banner"), He.rgb(Json2.chu(o, "mau", "FFFFFF")), so);
	}

	static List<String> coDuLieu() {
		return Kho2.tatCa("raid").keySet().stream().filter(LUAT::contains).toList();
	}

	static List<String> nho() {
		List<String> ra = new ArrayList<>();
		if (SoTG.so(SO).get("luat") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonPrimitive x) ra.add(x.getAsString());
		return ra;
	}

	private static void ghiNho(String ma) {
		List<String> cu = nho();
		cu.add(ma);
		JsonArray a = new JsonArray();
		cu.subList(Math.max(0, cu.size() - GIU), cu.size()).forEach(a::add);
		SoTG.so(SO).add("luat", a);
		SoTG.ghi(SO);
	}

	static @Nullable TrangThai co(MoRaid.Tran t) {
		return t.nho().get(GOI) instanceof TrangThai s ? s : null;
	}

	private static TrangThai trangThai(MoRaid.Tran t) {
		return (TrangThai) t.nho().computeIfAbsent(GOI, k -> new TrangThai());
	}

	/** Cờ cho đợt đang mở: ghi vào trận và vào sổ thế giới để không lặp. */
	@Nullable Luat rutLuat(TrangThai s) {
		String ma = chonLuat(coDuLieu(), s.daDung, nho(), r);
		Luat l = ma == null ? null : doc(ma);
		if (l == null) return null;
		s.daDung.add(ma);
		ghiNho(ma);
		return l;
	}

	// ---------- mốc của trận ----------
	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		TrangThai s = trangThai(t);
		boLuat(s);
		s.quai.clear();
		s.linh.clear();
		s.dot = dot;
		s.dangDot = true;
		s.daPhong = false;
		s.choTu = -1;
	}

	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		TrangThai s = co(t);
		if (s == null) return;
		// con nhầy bị hạ lúc đang khựng tách ra mảnh mang theo cái khựng, không ai gỡ cho thì đứng mãi
		if (m.isNoAi() && Nhip2.tick() < s.khungDen) m.setNoAi(false);
		if (!s.dangDot || m.entityTags().contains("dqboss")) return;
		s.quai.put(m.getUUID(), m);
		String ma = Noi.quai.ma(m);
		boolean anh = tinhAnh(ma);
		if (!anh && !ma.isEmpty() && !s.linh.contains(ma)) s.linh.add(ma);
		if (s.luat != null) apLenMoi(s.luat, m);
		else if (!s.daPhong && coTuong(t, s.dot) && anh) phong(t, s, m);
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		TrangThai s = co(t);
		if (s == null) return;
		if (m == s.tuong) {
			haTuong(t, s);
			return;
		}
		if (s.quai.remove(m.getUUID()) == null || s.luat == null || !s.luat.ma.equals("tg_vung_doc")) return;
		if (s.vung.size() >= VUNG_TOI_DA) s.vung.removeFirst();
		s.vung.add(new Vung(m.position(), s.tuoi + s.luat.tick("song", 10)));
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		TrangThai s = co(t);
		if (s == null) return;
		s.tuoi = tuoi;
		if (s.tuong != null && !s.tuong.isAlive()) {
			if (s.tuong.isDeadOrDying()) haTuong(t, s);
			else boLuat(s); // bị dọn chứ không phải bị hạ
		}
		s.quai.values().removeIf(m -> !m.isAlive());
		if (s.luat != null) {
			thiHanh(t, s, s.tuong, s.luat);
			return;
		}
		if (!s.dangDot || s.daPhong || !coTuong(t, s.dot) || s.quai.isEmpty()) return;
		if (s.choTu < 0) s.choTu = tuoi;
		else if (phongNgay(false, tuoi - s.choTu)) {
			s.quai.values().stream().max(Comparator.comparingDouble(Mob::getMaxHealth)).ifPresent(m -> phong(t, s, m));
		}
	}

	@Override
	public void nghi(MoRaid.Tran t, int dotVuaXong) {
		TrangThai s = co(t);
		if (s == null) return;
		boLuat(s);
		s.dangDot = false;
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		nghi(t, 0);
	}

	@Override
	public void don(MoRaid.Tran t) {
		nghi(t, 0);
		t.nho().remove(GOI);
	}

	// ---------- phong và hạ tướng ----------
	private static boolean tinhAnh(String ma) {
		JsonObject o = Kho2.mot("quai", ma);
		return o != null && Json2.chu(o, "loai", "").equals("tinh_anh");
	}

	private void phong(MoRaid.Tran t, TrangThai s, Mob m) {
		s.daPhong = true;
		Luat l = rutLuat(s);
		if (l == null) return;
		s.tuong = m;
		s.luat = l;
		s.batDau = s.tuoi;
		s.lan = 0;
		s.daGoi = 0;
		s.goiTen = null;
		s.hetGoi = 0;
		JsonObject loai = Kho2.mot("quai", Noi.quai.ma(m));
		s.ten = tenTuong(loai == null ? m.getName().getString() : Json2.chu(loai, "ten", m.getName().getString()));
		s.tenCu = m.getCustomName();
		s.hienCu = m.isCustomNameVisible();
		khoac(m, l, s.ten);
		m.setHealth(m.getMaxHealth());
		for (Mob q : s.quai.values()) apLenMoi(l, q);
		for (ServerPlayer p : t.nguoi()) {
			Chu.chat(p, s.ten + " phất " + l.ten + ". " + l.moTa, ChatFormatting.GOLD);
			Chu.nhanh(p, l.ten + ": hạ tướng để phá cờ", ChatFormatting.RED);
		}
		tieng(t, SoundEvents.RAID_HORN.value(), 1);
	}

	/** Dáng của tướng: to hơn, máu gấp ba, cờ trên đầu, tên sáng. */
	private static void khoac(Mob m, Luat l, String ten) {
		sua(m, Attributes.SCALE, MA_TO, CO_TO);
		sua(m, Attributes.MAX_HEALTH, MA_MAU, MAU_THEM);
		BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(l.co)).ifPresent(i -> {
			m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(i));
			m.setDropChance(EquipmentSlot.HEAD, 0);
		});
		m.setCustomName(Component.literal(ten + " (" + l.ten + ")").withStyle(x -> x.withColor(l.rgb).withBold(true)));
		m.setCustomNameVisible(true);
		m.setGlowingTag(true);
	}

	/** Quái hoá thành con khác giữa trận (ngâm nước, tuyết bột): con mới chịu luật tiếp, là tướng thì giữ cờ. */
	private void doiXac(Mob cu, Mob moi) {
		if (!(cu.level() instanceof ServerLevel w)) return;
		for (ServerPlayer p : w.players()) {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			TrangThai s = t == null ? null : co(t);
			if (s == null || s.quai.remove(cu.getUUID()) == null) continue;
			s.quai.put(moi.getUUID(), moi);
			if (s.luat == null) return;
			apLenMoi(s.luat, moi);
			if (s.tuong == cu) {
				s.tuong = moi;
				khoac(moi, s.luat, s.ten);
				moi.setHealth(moi.getMaxHealth() * cu.getHealth() / cu.getMaxHealth());
			}
			return;
		}
	}

	private void haTuong(MoRaid.Tran t, TrangThai s) {
		Mob cu = s.tuong;
		if (cu != null) s.quai.remove(cu.getUUID());
		boLuat(s);
		List<Mob> khung = s.quai.values().stream().filter(m -> m.isAlive() && !m.isNoAi()).toList();
		for (Mob m : khung) {
			m.getNavigation().stop();
			m.setNoAi(true);
		}
		if (!khung.isEmpty()) {
			s.khungDen = Nhip2.tick() + KHUNG;
			Nhip2.sau(KHUNG, () -> {
				for (Mob m : khung) if (!m.isRemoved()) m.setNoAi(false);
			});
		}
		for (ServerPlayer p : t.nguoi()) {
			Chu.chat(p, khung.isEmpty() ? "Tướng đã ngã, cờ đổ!" : "Tướng đã ngã, cờ đổ! Cả bầy khựng lại, đánh ngay.", ChatFormatting.GREEN);
			Chu.nhanh(p, "Cờ đổ: luật hết hiệu lực", ChatFormatting.GREEN);
		}
		tieng(t, SoundEvents.GOAT_HORN_BREAK, 0.6f);
		tieng(t, SoundEvents.ITEM_BREAK.value(), 0.7f);
	}

	/** Gỡ mọi thứ luật đã đặt lên bầy và quên tướng; không báo gì. */
	private static void boLuat(TrangThai s) {
		Luat l = s.luat;
		if (l != null) for (Mob m : s.quai.values()) {
			AttributeInstance a = m.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
			if (a != null) a.removeModifier(MA_VUNG);
			if (l.ma.equals("tg_dong_long")) m.removeEffect(MobEffects.STRENGTH);
			if (l.ma.equals("tg_an_bong")) m.removeEffect(MobEffects.INVISIBILITY);
		}
		// trả tên cũ trước khi con nhầy tách đôi, kẻo mảnh con vẫn mang tên tướng và cờ
		if (s.tuong != null) {
			s.tuong.setCustomName(s.tenCu);
			s.tuong.setCustomNameVisible(s.hienCu);
		}
		s.tuong = null;
		s.luat = null;
		s.goiTen = null;
		s.vung.clear();
		s.dung.clear();
	}

	private static void apLenMoi(Luat l, Mob m) {
		if (!l.ma.equals("tg_vung_chan")) return;
		AttributeInstance a = m.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(MA_VUNG, l.so("khang", 1), AttributeModifier.Operation.ADD_VALUE));
	}

	// ---------- thi hành mỗi nhịp ----------
	private void thiHanh(MoRaid.Tran t, TrangThai s, Mob tuong, Luat l) {
		ParticleOptions bui = new DustParticleOptions(l.rgb, 1.5f);
		for (int i = 0; i < 4; i++) hat(t, bui, tuong.getX(), tuong.getY() + tuong.getBbHeight() + 0.4 + i * 0.3, tuong.getZ(), 2, 0.05);
		List<ServerPlayer> nguoi = t.nguoi();
		List<Mob> bay = List.copyOf(s.quai.values());
		switch (l.ma) {
			case "tg_hoi_mau" -> {
				double tam = l.so("tam", 8);
				vongTron(t, bui, tuong.position(), tam);
				for (Mob m : bay) if (m != tuong && m.getHealth() < m.getMaxHealth() && gan(m.position(), tuong.position(), tam)) {
					m.heal((float) (m.getMaxHealth() * l.so("hoi", 0.03)));
					hat(t, ParticleTypes.HEART, m.getX(), m.getY(1), m.getZ(), 1, 0.2);
				}
			}
			case "tg_vung_doc" -> {
				s.vung.removeIf(v -> v.het <= s.tuoi);
				double ban = l.so("ban", 2.5);
				for (Vung v : s.vung) {
					hat(t, ParticleTypes.ITEM_SLIME, v.o.x, v.o.y + 0.1, v.o.z, 12, ban / 2);
					for (ServerPlayer p : danhDuoc(nguoi)) if (gan(p.position(), v.o, ban)) {
						MobEffectInstance doc = p.getEffect(MobEffects.POISON);
						if (doc == null || napLai(doc.getDuration())) hieuUng(p, MobEffects.POISON, DOC, 0);
						hieuUng(p, MobEffects.SLOWNESS, 30, 0);
					}
				}
			}
			case "tg_lech_ten" -> vongTron(t, bui, tuong.position(), l.so("xa", 10));
			case "tg_hieu_lenh" -> hieuLenh(t, s, l, bay, nguoi);
			case "tg_chieu_quan" -> chieuQuan(t, s, l);
			case "tg_dong_long" -> {
				List<Vec3> cho = bay.stream().map(Entity::position).toList();
				int cum = (int) l.so("cum", 3);
				double ban = l.so("ban", 4);
				for (int i = 0; i < bay.size(); i++) if (demQuanh(cho, i, ban) >= cum - 1) {
					Mob m = bay.get(i);
					hieuUng(m, MobEffects.STRENGTH, 30, 0);
					hat(t, ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY(1), m.getZ(), 1, 0.2);
				}
			}
			case "tg_san_moi" -> sanMoi(t, s, l, bay, nguoi);
			case "tg_man_dem" -> {
				double xa = l.so("xa", 14);
				vongTron(t, bui, tuong.position(), xa);
				for (ServerPlayer p : danhDuoc(nguoi)) if (Math.hypot(p.getX() - tuong.getX(), p.getZ() - tuong.getZ()) > xa) hieuUng(p, MobEffects.DARKNESS, 40, 0);
			}
			case "tg_an_bong" -> {
				double xa = l.so("xa", 7);
				for (Mob m : bay) {
					if (m == tuong) continue;
					if (nguoi.stream().anyMatch(p -> m.distanceTo(p) <= xa)) m.removeEffect(MobEffects.INVISIBILITY);
					else hieuUng(m, MobEffects.INVISIBILITY, 30, 0);
				}
			}
			default -> {
				// vững chân gắn lúc quái ra, khát máu và gai chạy theo đòn đánh
			}
		}
	}

	private static List<ServerPlayer> danhDuoc(List<ServerPlayer> ds) {
		return ds.stream().filter(p -> !p.isCreative() && !Guc.dangGuc(p)).toList();
	}

	private void hieuLenh(MoRaid.Tran t, TrangThai s, Luat l, List<Mob> bay, List<ServerPlayer> nguoi) {
		List<ServerPlayer> duoc = danhDuoc(nguoi);
		if (toiKy(s.tuoi - s.batDau, l.tick("ky", 8), BUOC) && !duoc.isEmpty()) {
			ServerPlayer p = duoc.get(denLuot(s.lan++, duoc.size()));
			s.goiTen = p.getUUID();
			s.hetGoi = s.tuoi + l.tick("giu", 5);
			t.bao("Hiệu lệnh: cả bầy dồn vào " + p.getName().getString() + "!");
			hieuUng(p, MobEffects.GLOWING, l.tick("giu", 5), 0);
			tieng(t, SoundEvents.BELL_BLOCK, 0.8f);
		}
		if (s.goiTen == null || s.tuoi >= s.hetGoi) return;
		for (ServerPlayer p : duoc) if (p.getUUID().equals(s.goiTen)) bay.forEach(m -> m.setTarget(p));
	}

	private void chieuQuan(MoRaid.Tran t, TrangThai s, Luat l) {
		if (s.linh.isEmpty() || !toiKy(s.tuoi - s.batDau, l.tick("ky", 12), BUOC)) return;
		int can = soGoi(s.daGoi, (int) l.so("toi_da", 8), (int) l.so("so", 2));
		int ra = 0;
		for (int i = 0; i < can; i++) if (t.tha(s.linh.get(r.nextInt(s.linh.size())), -1) != null) ra++;
		if (ra == 0) return;
		s.daGoi += ra;
		t.bao("Tướng gọi thêm " + ra + " quân, hạ tướng mới dứt!");
		tieng(t, SoundEvents.RAID_HORN.value(), 1.3f);
	}

	private void sanMoi(MoRaid.Tran t, TrangThai s, Luat l, List<Mob> bay, List<ServerPlayer> nguoi) {
		int han = l.tick("dung", 3);
		List<ServerPlayer> duoc = danhDuoc(nguoi);
		// ai gục hay rời sân thì tính lại từ đầu, kẻo vừa được đỡ dậy đã bị đánh dấu ngay
		s.dung.keySet().removeIf(u -> duoc.stream().noneMatch(p -> p.getUUID().equals(u)));
		for (ServerPlayer p : duoc) {
			Dung cu = s.dung.get(p.getUUID());
			int lau = cu == null ? 0 : dungLau(cu.lau, cu.o.distanceTo(p.position()), BUOC);
			s.dung.put(p.getUUID(), new Dung(p.position(), lau));
			if (vuaQua(lau, han - BAO_TRUOC, BUOC)) {
				Chu.nhanh(p, "Đứng lâu quá, bầy đang đánh hơi. Đi ngay!", ChatFormatting.YELLOW);
				t.w().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1, 1.4f);
			}
			if (lau < han) continue;
			if (vuaQua(lau, han, BUOC)) Chu.nhanh(p, "Bầy đã đánh hơi thấy bạn, chạy đi!", ChatFormatting.RED);
			hieuUng(p, MobEffects.SLOWNESS, 30, 1);
			hieuUng(p, MobEffects.GLOWING, 30, 0);
			bay.forEach(m -> m.setTarget(p));
		}
	}

	// ---------- luật theo đòn đánh ----------
	/** Trạng thái của trận người này khi đúng cờ ma đang phất ở chỗ họ đứng, không thì null. */
	private static @Nullable TrangThai dangPhat(ServerPlayer p, String ma) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t == null || t.w() != p.level()) return null;
		TrangThai s = co(t);
		return s != null && s.luat != null && s.tuong != null && s.tuong.isAlive() && s.luat.ma.equals(ma) ? s : null;
	}

	private void lechTen(Entity e) {
		if (!(e instanceof AbstractArrow a) || a.tickCount > 0 || !(a.getOwner() instanceof ServerPlayer p)) return;
		TrangThai s = dangPhat(p, "tg_lech_ten");
		if (s == null || Math.hypot(p.getX() - s.tuong.getX(), p.getZ() - s.tuong.getZ()) <= s.luat.so("xa", 10)) return;
		Vec3 v = a.getDeltaMovement();
		if (v.lengthSqr() < 0.01) return;
		a.setDeltaMovement(lech(v, (r.nextBoolean() ? 1 : -1) * s.luat.so("goc", 25)));
		a.needsSync = true;
		Chu.nhanh(p, "Gió ngược thổi lệch tên, áp sát cờ rồi hãy bắn.", ChatFormatting.YELLOW);
	}

	private void khatMau(ServerPlayer p, LivingEntity ke, float st) {
		if (!(st > 0)) return; // đỡ trọn bằng khiên thì không tính là trúng
		TrangThai s = dangPhat(p, "tg_khat_mau");
		if (s == null || !(ke instanceof Mob m) || !m.isAlive() || !s.quai.containsKey(m.getUUID())) return;
		// tướng mang máu gấp ba: tính trên máu chưa nhân, kẻo mỗi nhát trúng trả lại hơn cả một đời máu của loài ấy
		double day = m.getMaxHealth() / (m == s.tuong ? 1 + MAU_THEM : 1);
		m.heal((float) (day * s.luat.so("hoi", 0.35)));
		p.level().sendParticles(ParticleTypes.HEART, m.getX(), m.getY(1), m.getZ(), 4, 0.3, 0.3, 0.3, 0);
	}

	private void gai(ServerPlayer p, LivingEntity doi, DamageSource nguon) {
		TrangThai s = dangPhat(p, "tg_gai");
		if (s == null || nguon.getDirectEntity() != p || !s.quai.containsKey(doi.getUUID())) return;
		hieuUng(p, MobEffects.MINING_FATIGUE, s.luat.tick("nang", 3), (int) s.luat.so("muc", 1));
	}

	// ---------- đồ vặt ----------
	private static Identifier id(String ten) {
		return Identifier.fromNamespaceAndPath("the-darkness", ten);
	}

	private static void sua(Mob m, Holder<Attribute> a, Identifier ma, double them) {
		AttributeInstance x = m.getAttribute(a);
		if (x != null) x.addOrReplacePermanentModifier(new AttributeModifier(ma, them, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void hieuUng(LivingEntity e, Holder<MobEffect> h, int tick, int muc) {
		e.addEffect(new MobEffectInstance(h, tick, muc));
	}

	private static void hat(MoRaid.Tran t, ParticleOptions h, double x, double y, double z, int so, double rong) {
		t.w().sendParticles(h, x, y, z, so, rong, 0.05, rong, 0);
	}

	/** Vành hạt trên sàn để người chơi thấy rìa vùng cờ. */
	private static void vongTron(MoRaid.Tran t, ParticleOptions h, Vec3 tam, double ban) {
		for (int i = 0; i < 24; i++) {
			double g = Math.PI * 2 * i / 24;
			hat(t, h, tam.x + Math.cos(g) * ban, tam.y + 0.2, tam.z + Math.sin(g) * ban, 1, 0);
		}
	}

	/** Phát một lần giữa sân, cỡ 4 thì góc nào cũng nghe; phát theo từng người thì đứng gần nhau nghe chồng lên. */
	private static void tieng(MoRaid.Tran t, SoundEvent am, float cao) {
		Vec3 o = t.san().tam();
		t.w().playSound(null, o.x, o.y, o.z, am, SoundSource.HOSTILE, 4, cao);
	}
}
