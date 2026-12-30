package dq2uyhiep;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.HoSo;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Nối Uy Hiếp vào game: ghi sức đánh qua LopDon, chia và nhân đòn theo từng người, khế khó, tầng độ sâu, nguyên liệu.
 * Mọi thứ đứng yên khi công tắc "uyhiep" tắt. Công thức ở CongThuc, sổ đỉnh ở SoCong, luật thuần ở KheKho.
 */
public final class DqUyHiep implements Goi2 {
	static final String TRANG = "uyhiep";
	private static final String SO_TG = "uyhiep", NGAY_BAT = "ngay_bat";
	static final String DINH = "uyhiep.dinh", DINH_TUOI = "uyhiep.tuoi", BEN = "uyhiep.thu", BEN_TUOI = "uyhiep.thu.tuoi", PHEP = "uyhiep.phep", PHEP_TUOI = "uyhiep.phep.tuoi", KHE = "uyhiep.khe";
	/** Giờ chơi ở lần đổi khế gần nhất, để tính hồi khi nâng nấc. */
	private static final String KHE_LUC = "uyhiep.khe.luc";
	/** Đòn phép của MCEndgame: đi qua SpellDamageReducer nên giáp không đỡ, dù nó không nằm trong thẻ bypasses_armor. Không có mod ấy thì không đòn nào khớp. */
	private static final ResourceKey<DamageType> PHEP_MCE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("mcendgame", "spell"));
	private static final EquipmentSlot[] O_GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** Phần sống của một người, chỉ nằm trong RAM. */
	private static final class Nguoi {
		final SoCong so;
		/** Sát thương mỗi giây trên giấy của vũ khí mạnh nhất đang mang. */
		double trenGiay;
		int dem;

		Nguoi(SoCong so) {
			this.so = so;
		}
	}

	private static final Map<UUID, Nguoi> SONG = new HashMap<>();
	private static CongThuc.So so = CongThuc.So.TRUNG_TINH;
	private static double muNay;
	private static int muLuc = -1;

	@Override
	public void dangKy() {
		so = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));
		if (so == CongThuc.So.TRUNG_TINH) Khoi2.LOG.error("[2.0] bang/uyhiep thieu hoac sai, Uy Hiep giu moi he so bang 1");
		LopDon.nghe(DqUyHiep::ghi);
		LopDon.them("uyhiep", LuatDon.UY_HIEP, DqUyHiep::heSuc);
		LopDon.them("uyhiep.khe", LuatDon.KHE, DqUyHiep::heKhe);
		LopDon.them("uyhiep.nen", LuatDon.NEN, DqUyHiep::tran);
		NguyenLieu.HE_SO.add(p -> bat() ? KheKho.heNguyenLieu(nac(p), tang(p)) : 1);
		Noi.the = DqUyHiep::the;
		Nhip2.moiNguoi(20, DqUyHiep::nhip);
		Nhip2.RA.add(DqUyHiep::bo);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			try {
				s.getPlayerList().getPlayers().forEach(DqUyHiep::cat);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] khong cat duoc so Uy Hiep", e);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SONG.clear();
			muLuc = -1;
			muNay = 0;
		});
		So2.trang(TRANG, "Chiến đấu", "Uy Hiếp", "minecraft:shield", DqUyHiep::bat, TrangUyHiep::ve, TrangUyHiep::bam);
	}

	static boolean bat() {
		return Bat.co("uyhiep");
	}

	/** Người sáng tạo, khán giả, đang chết không được chấm, kẻo đồ thử để lại đỉnh. */
	private static boolean doDuoc(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	private static boolean laQuai(LivingEntity e) {
		return KheKho.laQuai(e instanceof Enemy, e.entityTags());
	}

	// ---------- Các lớp sát thương ----------

	/** Chạy ngay trong lúc tính sát thương và LopDon không bắt hộ lỗi ở đây. */
	private static void ghi(LopDon.Don d, double st) {
		try {
			if (bat() && d.nguoiDanh() && doDuoc(d.nguoi()) && laQuai(d.doi())) cua(d.nguoi()).so.danh(Nhip2.tick(), st, d.doi().getHealth());
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] ghi cong Uy Hiep loi", e);
		}
	}

	private static double heSuc(LopDon.Don d) {
		if (!bat() || !laQuai(d.doi())) return 1;
		Nguoi n = cua(d.nguoi());
		double mu = mu(d.nguoi().level().getServer());
		double ben = d.nguoiDanh() || giapDo(d.nguon()) ? doBen(n) : n.so.phep().lucNay(Nhip2.tick());
		return KheKho.heDon(d.nguoiDanh(), true, d.doi().getHealth(), so.mauBoQua(), CongThuc.dai(so.c(sucDanh(n)), mu), CongThuc.dau(so.t(ben), mu));
	}

	/** Giáp có đỡ được đòn này không, theo đúng luật của game và của MCEndgame. */
	static boolean giapDo(DamageSource s) {
		return !s.is(DamageTypeTags.BYPASSES_ARMOR) && !s.is(PHEP_MCE);
	}

	private static double heKhe(LopDon.Don d) {
		if (!bat() || !laQuai(d.doi())) return 1;
		int nac = nac(d.nguoi());
		return KheKho.heDon(d.nguoiDanh(), true, d.doi().getHealth(), so.mauBoQua(), KheKho.daiKhe(nac), KheKho.dauKhe(nac) * KheKho.dauSau(tang(d.nguoi())));
	}

	private static double tran(LopDon.Don d) {
		if (!bat()) return Double.POSITIVE_INFINITY;
		// chiêu của boss đi bằng phép hoặc bằng đòn đánh, mà chiêu nào cũng báo trước
		boolean baoTruoc = KheKho.baoTruoc(d.nguon().is(DamageTypes.INDIRECT_MAGIC) || d.nguon().is(DamageTypes.MOB_ATTACK), d.doi().entityTags());
		return KheKho.tranNen(d.nguoiDanh(), laQuai(d.doi()), baoTruoc, so);
	}

	// ---------- Số của một người ----------

	/** Máy chủ có cho dùng khế khó không; tắt thì ai cũng ở nấc 0. */
	static boolean coKhe() {
		return Bat.co("uyhiep.the");
	}

	static int nac(ServerPlayer p) {
		return KheKho.nacDung(coKhe(), HoSo.docSo(p, KHE));
	}

	static void datNac(ServerPlayer p, int nac) {
		HoSo.ghiSo(p, KHE, KheKho.nac(nac));
		HoSo.ghiSo(p, KHE_LUC, Math.max(1, gioChoi(p)));
	}

	/** Số tick chơi còn phải chờ trước khi nâng nấc được. */
	static int choNang(ServerPlayer p) {
		return KheKho.choNang(HoSo.docSo(p, KHE_LUC), gioChoi(p));
	}

	private static long gioChoi(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
	}

	/** Sân đấu có độ khó riêng của nó, độ cao ở đó không phải là "đi sâu". */
	private static int tang(ServerPlayer p) {
		return p.level().dimension().identifier().toString().equals("thapdem:san") ? 0 : KheKho.tang(p.getBlockY());
	}

	private static double sucDanh(Nguoi n) {
		return so.sucDanh(n.so.cong().lucNay(Nhip2.tick()), n.trenGiay);
	}

	private static double doBen(Nguoi n) {
		return n.so.thu().lucNay(Nhip2.tick());
	}

	/** Số mũ của ngày game này, đếm từ lần đầu công tắc được bật trong thế giới; tính lại mỗi giây. */
	private static double mu(MinecraftServer s) {
		int giay = Nhip2.tick() / 20;
		if (giay != muLuc) {
			JsonObject o = SoTG.so(SO_TG);
			long nay = Ngay.homNay(s);
			if (!o.has(NGAY_BAT)) {
				o.addProperty(NGAY_BAT, nay);
				SoTG.ghi(SO_TG);
			}
			muNay = so.mu(Math.max(0, nay - (long) Json2.so(o, NGAY_BAT, nay)));
			muLuc = giay;
		}
		return muNay;
	}

	static TrangUyHiep.Xem xem(ServerPlayer p) {
		Nguoi n = cua(p);
		return new TrangUyHiep.Xem(so, sucDanh(n), doBen(n), mu(p.level().getServer()), nac(p), tang(p), Nhip2.tuGiaoChien(p), coKhe(), choNang(p));
	}

	/** Noi.the: trung bình nhân của độ dai và độ đau quái đang có với người này. */
	private static double the(ServerPlayer p) {
		if (!bat()) return 1;
		TrangUyHiep.Xem x = xem(p);
		return Math.sqrt(CongThuc.dai(so.c(x.sucDanh()), x.mu()) * KheKho.daiKhe(x.nac())
			* CongThuc.dau(so.t(x.doBen()), x.mu()) * KheKho.dauKhe(x.nac()) * KheKho.dauSau(x.tang()));
	}

	// ---------- Sổ sống và hồ sơ ----------

	private static Nguoi cua(ServerPlayer p) {
		Nguoi n = SONG.get(p.getUUID());
		if (n != null) return n;
		n = new Nguoi(new SoCong(so));
		n.so.cong().noiLai(Nhip2.tick(), HoSo.docThuc(p, DINH), (int) HoSo.docSo(p, DINH_TUOI));
		n.so.thu().noiLai(Nhip2.tick(), HoSo.docThuc(p, BEN), (int) HoSo.docSo(p, BEN_TUOI));
		n.so.phep().noiLai(Nhip2.tick(), HoSo.docThuc(p, PHEP), (int) HoSo.docSo(p, PHEP_TUOI));
		if (doDuoc(p)) doLai(p, n);
		SONG.put(p.getUUID(), n);
		return n;
	}

	private static void doLai(ServerPlayer p, Nguoi n) {
		double toi = satGiay(p.getOffhandItem());
		for (int i = 0; i < 9; i++) toi = Math.max(toi, satGiay(p.getInventory().getItem(i)));
		n.trenGiay = toi;
		doBenLai(p, n.so);
	}

	/** Máu tối đa của riêng người này, bỏ phần cộng tạm (KheKho.mauTam). */
	private static double mauRieng(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
		if (a == null) return p.getMaxHealth();
		List<AttributeModifier> ds = a.getModifiers().stream().filter(m -> m.amount() <= 0 || !KheKho.mauTam(m.id().getNamespace(), m.id().getPath())).toList();
		return Math.min(p.getMaxHealth(), gop(a.getBaseValue(), ds));
	}

	private static void nhip(ServerPlayer p) {
		if (!bat()) {
			// tắt giữa chừng: cất đỉnh rồi bỏ, bật lại thì nối tiếp như người vừa vào
			bo(p);
			return;
		}
		if (!doDuoc(p)) return;
		Nguoi n = cua(p);
		doLai(p, n);
		if (++n.dem % 10 == 0) cat(p);
	}

	private static void bo(ServerPlayer p) {
		cat(p);
		SONG.remove(p.getUUID());
	}

	private static void cat(ServerPlayer p) {
		Nguoi n = SONG.get(p.getUUID());
		if (n == null) return;
		int tick = Nhip2.tick();
		HoSo.ghiThuc(p, DINH, n.so.cong().lucNay(tick));
		HoSo.ghiSo(p, DINH_TUOI, n.so.cong().tuoi(tick));
		HoSo.ghiThuc(p, BEN, n.so.thu().lucNay(tick));
		HoSo.ghiSo(p, BEN_TUOI, n.so.thu().tuoi(tick));
		HoSo.ghiThuc(p, PHEP, n.so.phep().lucNay(tick));
		HoSo.ghiSo(p, PHEP_TUOI, n.so.phep().tuoi(tick));
	}

	// ---------- Chỉ số đồ ----------

	/** Sát thương mỗi giây trên giấy khi cầm món này ở tay chính; không phải vũ khí thì 0. Không tính phần vai nhân thêm. */
	private static double satGiay(ItemStack s) {
		if (s.isEmpty()) return 0;
		double moiNhat = thuocTinh(s, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND, 1);
		return moiNhat <= 1 ? 0 : KheKho.satGiay(moiNhat, cap(s, Enchantments.SHARPNESS), thuocTinh(s, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND, 4));
	}

	/**
	 * Đo độ bền theo đồ của chính mình: giáp, Bảo Vệ và bậc món; thêm một số bỏ phần giáp cho đòn giáp không đỡ được. Không đọc hiệu ứng Kháng hay giáp do chiêu cho:
	 * đó thường là đồ đồng đội cho, có chiêu cho miễn hẳn sát thương, và đỉnh sẽ giữ nó 20 phút.
	 */
	private static void doBenLai(ServerPlayer p, SoCong dinh) {
		double giap = 0, cung = 0, baoVe = 0;
		for (EquipmentSlot o : O_GIAP) {
			ItemStack s = p.getItemBySlot(o);
			giap += thuocTinh(s, Attributes.ARMOR, o, 0);
			cung += thuocTinh(s, Attributes.ARMOR_TOUGHNESS, o, 0);
			baoVe += cap(s, Enchantments.PROTECTION);
		}
		ItemStack tay = p.getMainHandItem();
		giap += thuocTinh(tay, Attributes.ARMOR, EquipmentSlot.MAINHAND, 0);
		double bac = 0;
		int b = Bat.co("bac") ? Mon2.bac(tay) : 0;
		JsonObject o = b > 0 ? Kho2.mot("bac", (b < 10 ? "b0" : "b") + b) : null;
		if (o != null) bac = 1 - 1 / Math.max(1, Json2.so(o, "thu", 1));
		int tick = Nhip2.tick();
		double mau = mauRieng(p), don = so.donThu();
		dinh.doThu(tick, mau, CongThuc.giamDo(true, giap, cung, baoVe, bac, don));
		dinh.doPhep(tick, mau, CongThuc.giamDo(false, giap, cung, baoVe, bac, don));
	}

	private static double thuocTinh(ItemStack s, Holder<Attribute> a, EquipmentSlot o, double goc) {
		List<AttributeModifier> ds = new ArrayList<>();
		for (var e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers())
			if (e.attribute().equals(a) && e.slot().test(o)) ds.add(e.modifier());
		return gop(goc, ds);
	}

	private static double gop(double goc, List<AttributeModifier> ds) {
		double thang = 0, nhanGoc = 0, nhanTong = 1;
		for (AttributeModifier m : ds) {
			if (m.operation() == AttributeModifier.Operation.ADD_VALUE) thang += m.amount();
			else if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) nhanGoc += m.amount();
			else nhanTong *= 1 + m.amount();
		}
		return KheKho.gop(goc, thang, nhanGoc, nhanTong);
	}

	private static int cap(ItemStack s, ResourceKey<Enchantment> bua) {
		for (var e : s.getEnchantments().entrySet()) if (e.getKey().is(bua)) return e.getIntValue();
		return 0;
	}
}
