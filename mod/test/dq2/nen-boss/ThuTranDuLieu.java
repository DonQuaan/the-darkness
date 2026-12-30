package dqboss;

import chung.Kiem;
import dq2nen.Kho2;
import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.phys.Vec3;

/**
 * Luật chỉ có ở trận boss dữ liệu: vòng báo mất theo chiêu bị cắt, dịch tới đâu cũng còn trong tầm đánh, cách phá bắt đứng yên thì không bước,
 * không nhận cấp quái của Runeforged. Mỗi phần đều soi lại với một boss gốc: ở đó mọi thứ phải y như cũ.
 */
public class ThuTranDuLieu {
	private static ServerLevel THE_GIOI;
	private static final List<Entity> DA_THA = new ArrayList<>();
	private static int maVat;

	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public FeatureFlagSet enabledFeatures() { return FeatureFlags.VANILLA_SET; }
		@Override public RegistryAccess registryAccess() { return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY); }
		@Override public boolean addFreshEntity(Entity e) { return DA_THA.add(e); }
		@Override public int getNextEntityId() { return ++maVat; }
	}

	private static class Duong extends GroundPathNavigation {
		int di, dung;

		private Duong() {
			super(null, null);
		}

		@Override public void stop() { dung++; }
		@Override public boolean moveTo(Entity e, double toc) { return ++di > 0; }
		@Override public boolean moveTo(double x, double y, double z, double toc) { return ++di > 0; }
	}

	/** Mắt không nhìn đi đâu cả. */
	private static final LookControl NHIN = (LookControl) java.lang.reflect.Proxy.newProxyInstance(ThuTranDuLieu.class.getClassLoader(), new Class<?>[] {LookControl.class}, (x, h, y) -> null);

	private static class Than extends Zombie {
		List<String> the;
		Duong duong;
		AttributeMap so;
		float mau;
		int doi;

		private Than() {
			super((net.minecraft.world.level.Level) null);
		}

		@Override public boolean addTag(String x) { return the.add(x); }
		@Override public Vec3 position() { return Vec3.ZERO; }
		@Override public PathNavigation getNavigation() { return duong; }
		@Override public LookControl getLookControl() { return NHIN; }
		@Override public void move(MoverType k, Vec3 v) { doi++; }
		@Override public void setYRot(float y) {}
		@Override public void setYBodyRot(float y) {}
		@Override public void setYHeadRot(float y) {}
		@Override public void setXRot(float x) {}
		@Override public AttributeMap getAttributes() { return so; }
		@Override public float getHealth() { return mau; }
		@Override public void setHealth(float x) { mau = x; }
	}

	private static class Nguoi extends ServerPlayer {
		private Nguoi() {
			super(null, null, null, null);
		}

		@Override public Vec3 position() { return new Vec3(11, 0, 0); }
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	private static LoaiBoss loai(LoaiBoss.Kieu kieu) {
		return new LoaiBoss("thu_" + kieu, "Thử", 400, 5, 8, 0.27, 1.5, kieu, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, l -> l.soGd = 3);
	}

	private static Tran tran(LoaiBoss l) throws Exception {
		Tran t = new Tran(l, UUID.randomUUID(), THE_GIOI, Vec3.ZERO);
		Than m = rong(Than.class);
		m.the = new ArrayList<>();
		m.duong = rong(Duong.class);
		m.so = bang(Attributes.MAX_HEALTH);
		dat(m, "dimensions", EntityDimensions.scalable(0.6f, 2));
		t.boss = m;
		Nguoi p = rong(Nguoi.class);
		dat(p, "position", new Vec3(11, 0, 0));
		dat(m, "position", Vec3.ZERO);
		t.muc = p;
		return t;
	}

	private static void dat(Entity e, String ten, Object x) throws Exception {
		Field f = Entity.class.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(e, x);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		THE_GIOI = rong(TheGioi.class);
		vongBao();
		choDich();
		dungYen();
		goCap();
		theLinh();
		mixin();
		Kiem.xong();
	}

	// ---------- Vòng báo ----------
	/** Chiêu vẽ một vòng ở tick đầu, sống dai tick; het: tick nào tự hết. */
	private static Chieu.Dien chieu(Tran t, int het) {
		return i -> {
			if (i == 0) Ve.tranPhap(t, Vec3.ZERO, 3, 0xFFFFFF, 40);
			return i < het;
		};
	}

	private static long con() {
		return DA_THA.stream().filter(e -> !e.isRemoved()).count();
	}

	private static void ra(Tran t, Chieu.Dien d) {
		DA_THA.clear();
		t.dang = d;
		t.tDang = 0;
	}

	private static void vongBao() throws Exception {
		Tran t = tran(loai(LoaiBoss.Kieu.BO));
		ra(t, chieu(t, 99));
		t.nhipChieu(t.dang);
		t.nhipChieu(t.dang);
		Kiem.dung("đang báo: hai ô vuông của vòng đã ra, trận nhớ đủ hai", con() == 2 && t.soVongBao() == 2 && t.soBao() == 2, con() + " " + t.soVongBao());
		t.cat();
		Kiem.dung("cắt chiêu: vòng mất ngay, sổ rỗng", con() == 0 && t.soVongBao() == 0 && t.soBao() == 0, con() + " " + t.soVongBao());

		ra(t, i -> {
			Ve.tranPhap(t, Vec3.ZERO, 3, 0, 40);
			t.cat();
			Ve.tranPhap(t, Vec3.ZERO, 3, 0, 40);
			return true;
		});
		t.nhipChieu(t.dang);
		Kiem.dung("chiêu bị cắt giữa nhịp rồi còn vẽ thêm: cả bốn ô đều mất, sổ rỗng", DA_THA.size() == 4 && con() == 0 && t.soVongBao() == 0, DA_THA.size() + " " + con());

		ra(t, chieu(t, 0));
		boolean con = t.nhipChieu(t.dang);
		Kiem.dung("chiêu tự hết: sổ rỗng, vòng để tự hết giờ", !con && con() == 2 && t.soVongBao() == 0, con() + " " + t.soVongBao());

		ra(t, i -> true);
		Ve.tranPhap(t, Vec3.ZERO, 3, 0, 40);
		t.nhipChieu(t.dang);
		t.cat();
		Kiem.dung("vòng của luật sân, cách phá (vẽ ngoài nhịp chiêu) không bị gỡ nhầm", con() == 2 && t.soVongBao() == 0, con());

		Tran k = tran(loai(LoaiBoss.Kieu.BO));
		ra(k, chieu(k, 99));
		k.nhipChieu(k.dang);
		k.roi();
		Kiem.dung("chunk gỡ nạp giữa lúc báo: sổ rỗng", k.soVongBao() == 0 && k.soVat() == 0, k.soVongBao());

		Tran het = tran(loai(LoaiBoss.Kieu.BO));
		het.raid = true; // không lời thoại, không sổ thua: chỉ xem phần dọn
		ra(het, chieu(het, 99));
		het.nhipChieu(het.dang);
		het.boss = null;
		het.ketThuc();
		Kiem.dung("trận kết thúc giữa lúc báo: vòng mất, sổ rỗng", het.xong && con() == 0 && het.soVongBao() == 0 && het.soVat() == 0, con() + " " + het.soVongBao());
		het.dang = chieu(het, 99);
		het.tDang = 0;
		het.nhipChieu(het.dang);
		Kiem.dung("trận đã xong thì không nhớ thêm gì", het.soVongBao() == 0, het.soVongBao());

		Tran nem = tran(loai(LoaiBoss.Kieu.BO));
		ra(nem, i -> { throw new IllegalStateException("co y"); });
		Kiem.nem("lỗi trong nhịp chiêu vẫn ném ra", () -> nem.nhipChieu(nem.dang));
		Ve.tranPhap(nem, Vec3.ZERO, 3, 0, 40);
		Kiem.dung("sau lỗi thì cờ «trong nhịp chiêu» đã hạ", nem.soVongBao() == 0, nem.soVongBao());

		Tran cu = tran(LoaiBoss.MOC_TINH);
		ra(cu, chieu(cu, 99));
		cu.nhipChieu(cu.dang);
		cu.cat();
		Kiem.dung("boss gốc: cắt chiêu thì vòng vẫn tự hết giờ như cũ, không vào sổ", con() == 2 && cu.soVongBao() == 0 && cu.soBao() == 2, con());
	}

	// ---------- Chỗ dịch tới ----------
	private static void choDich() {
		List<String> hong = new ArrayList<>();
		double nho = 99, lon = 0;
		int so = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) {
			LoaiBoss l = DlNap.dung(e.getValue());
			float rong = l.than.getDimensions().scale((float) l.co).width();
			nho = Math.min(nho, rong);
			lon = Math.max(lon, rong);
			so++;
			double xa = Tran.xaDich(rong, Math.nextDown(1.0), l.laDuLieu()), gan = Tran.xaDich(rong, 0, l.laDuLieu());
			if (!l.laDuLieu() || xa > Tran.tamDanh(rong) - 0.19 || gan < rong / 2 + 0.99) hong.add(e.getKey() + " " + gan + ".." + xa + " tam " + Tran.tamDanh(rong));
		}
		Kiem.dung("cả " + so + " boss (thân rộng " + nho + " tới " + lon + "): dịch xa nhất vẫn dưới tầm đánh 0,2 khối, gần nhất vẫn cách mép thân 1 khối", so >= 214 && hong.isEmpty(), hong);
		int lech = 0;
		java.util.Random r = new java.util.Random(7);
		LoaiBoss[] goc = LoaiBoss.values();
		for (LoaiBoss l : goc) {
			float rong = l.than.getDimensions().scale((float) l.co).width();
			for (int i = 0; i < 1000; i++) {
				double b = r.nextDouble();
				if (Tran.xaDich(rong, b, l.laDuLieu()) != rong / 2 + 1 + b * 2.5) lech++;
			}
		}
		Kiem.dung("12 boss gốc: đúng từng số của công thức cũ", goc.length == 12 && lech == 0, goc.length + " " + lech);
	}

	// ---------- Đứng yên khi cách phá bắt ----------
	private static void dungYen() throws Exception {
		Method di = Tran.class.getDeclaredMethod("diLai");
		di.setAccessible(true);
		for (LoaiBoss.Kieu k : LoaiBoss.Kieu.values()) {
			Tran t = tran(loai(k));
			Than m = (Than) t.boss;
			t.dangNghe = true;
			for (int i = 0; i < 120; i++) {
				t.tuoi++;
				di.invoke(t);
			}
			Kiem.dung("Im Lặng đang nghe, thân " + k + ": 120 tick không một bước", m.duong.di == 0 && m.doi == 0 && m.duong.dung == 120, m.duong.di + " " + m.doi);
			if (k == LoaiBoss.Kieu.BOI) continue; // bơi thật phải hỏi khối nước, không có thế giới để hỏi
			t.dangNghe = false;
			for (int i = 0; i < 20; i++) {
				t.tuoi++;
				di.invoke(t);
			}
			Kiem.dung("nghe xong thì thân " + k + " lại đi", m.duong.di + m.doi > 0, m.duong.di + " " + m.doi);
		}
		Tran cu = tran(LoaiBoss.MOC_TINH);
		for (int i = 0; i < 20; i++) {
			cu.tuoi++;
			di.invoke(cu);
		}
		Kiem.dung("boss gốc đi bộ: cứ 5 tick một lần tìm đường như cũ", ((Than) cu.boss).duong.di == 4 && ((Than) cu.boss).duong.dung == 0, ((Than) cu.boss).duong.di);
	}

	// ---------- Cấp quái của Runeforged ----------
	private static final Identifier CUA_MINH = Identifier.fromNamespaceAndPath("dq2", "thu");

	@SafeVarargs
	private static AttributeMap bang(Holder<Attribute>... co) {
		var b = AttributeSupplier.builder();
		for (Holder<Attribute> a : co) b.add(a);
		return new AttributeMap(b.build());
	}

	private static void cong(Than m, Holder<Attribute> a, double goc, String ten, double them, AttributeModifier.Operation phep) {
		AttributeInstance i = m.so.getInstance(a);
		i.setBaseValue(goc);
		i.addTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("runeforged", ten), them, phep));
		if (!i.hasModifier(CUA_MINH)) i.addTransientModifier(new AttributeModifier(CUA_MINH, 1, AttributeModifier.Operation.ADD_VALUE));
	}

	private static Than coCap() throws Exception {
		Than m = rong(Than.class);
		m.the = new ArrayList<>();
		m.so = bang(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS);
		var them = AttributeModifier.Operation.ADD_VALUE;
		cong(m, Attributes.MAX_HEALTH, 99, "monster_level_health", 25, them);
		cong(m, Attributes.MAX_HEALTH, 99, "monster_level_health_step", 25, them);
		cong(m, Attributes.ATTACK_DAMAGE, 9, "monster_level_attack_damage", 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		cong(m, Attributes.ATTACK_DAMAGE, 9, "monster_level_attack_damage_step", 2, them);
		cong(m, Attributes.ARMOR, 4, "monster_level_armor", 2, them);
		cong(m, Attributes.ARMOR_TOUGHNESS, 1, "monster_level_armor_toughness", 2, them);
		return m;
	}

	private static void goCap() throws Exception {
		Than m = coCap();
		m.mau = 75; // một nửa của 150
		Kiem.dung("trước khi gỡ: máu, đòn, giáp đều đang bị cộng", m.getMaxHealth() == 150 && m.so.getInstance(Attributes.ATTACK_DAMAGE).getValue() > 11 && m.so.getInstance(Attributes.ARMOR).getValue() == 7, m.getMaxHealth());
		Tran.goCapQuai(m);
		Kiem.dung("gỡ xong về đúng số gốc, phần cộng của mod mình còn nguyên", m.getMaxHealth() == 100 && m.so.getInstance(Attributes.ATTACK_DAMAGE).getValue() == 10 && m.so.getInstance(Attributes.ARMOR).getValue() == 5
			&& m.so.getInstance(Attributes.ARMOR_TOUGHNESS).getValue() == 2 && List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS).stream().map(m.so::getInstance).allMatch(x -> x.hasModifier(CUA_MINH) && x.getModifiers().size() == 1), m.so.getInstance(Attributes.ATTACK_DAMAGE).getValue());
		Kiem.gan("con quái đang nửa máu vẫn nửa máu", m.mau, 50, 0.001);
		m.mau = 33;
		Tran.goCapQuai(m);
		Kiem.dung("không còn gì để gỡ thì không đụng vào máu", m.mau == 33, m.mau);
		m.so = bang(Attributes.MAX_HEALTH);
		Tran.goCapQuai(m);
		Kiem.dung("thân không có sức đánh, không có giáp: không lỗi", true, "");
	}

	/** Thẻ phải có sẵn ở lúc thả ra thế giới. */
	private static void theLinh() throws Exception {
		for (LoaiBoss l : List.of(loai(LoaiBoss.Kieu.BO), LoaiBoss.MOC_TINH)) {
			Tran t = tran(l);
			Than m = (Than) t.boss;
			m.mau = 20;
			try {
				t.nhan(m);
			} catch (NullPointerException e) {
				// thân rỗng không có ý chí để gỡ: thẻ gắn trước chỗ ấy
			}
			Kiem.dung(l.ma + ": thân " + (l.laDuLieu() ? "mang" : "không mang") + " thẻ khỏi nhận cấp ngay từ đầu Tran.nhan", m.the.contains(Tran.THE_KHONG_CAP) == l.laDuLieu(), m.the);
		}
		Kiem.dung("boss: Tran.nhan chạy trước lúc thả ra thế giới; lính: gắn thẻ trước lúc thả", goiTruocKhiTha("moi", "nhan") && goiTruocKhiTha("goi", "addTag"), "");
	}

	/** Hàm ham của Tran có gọi truoc rồi mới tới addFreshEntity không (theo thứ tự lệnh trong mã đã biên dịch). */
	private static boolean goiTruocKhiTha(String ham, String truoc) throws Exception {
		List<String> goi = new ArrayList<>();
		for (var m : ClassFile.of().parse(tep("dqboss.Tran")).methods()) if (m.methodName().equalsString(ham))
			m.code().ifPresent(c -> c.forEach(x -> { if (x instanceof InvokeInstruction g) goi.add(g.name().stringValue()); }));
		return goi.contains(truoc) && goi.indexOf(truoc) < goi.indexOf("addFreshEntity");
	}

	// ---------- Mixin ----------
	private static byte[] tep(String lop) throws Exception {
		try (var in = ThuTranDuLieu.class.getClassLoader().getResourceAsStream(lop.replace('.', '/') + ".class")) {
			return in == null ? new byte[0] : in.readAllBytes();
		}
	}

	private static boolean co(byte[] lop, String chu) {
		return new String(lop, StandardCharsets.ISO_8859_1).contains(chu);
	}

	/** require = 0 nên Runeforged đổi tên hàm hay tên phần cộng thì game vẫn chạy mà im lặng mất tác dụng: chỉ bài này bắt được. */
	private static void mixin() throws Exception {
		String dich = "com.ultimatearpg.monster.ArpgMonsterService";
		Class<?> c = Class.forName(dich, false, ThuTranDuLieu.class.getClassLoader());
		List<String> thieu = new ArrayList<>();
		for (var x : List.of(Map.entry("applyLevelScaling", List.of(LivingEntity.class, int.class, boolean.class, void.class)), Map.entry("refreshMainhandWeaponDropChance", List.of(Mob.class, void.class)),
			Map.entry("scaleOutgoingDamageByMonsterLevel", List.of(LivingEntity.class, float.class, float.class)))) {
			long n = Arrays.stream(c.getDeclaredMethods()).filter(h -> h.getName().equals(x.getKey())).count();
			boolean dung = Arrays.stream(c.getDeclaredMethods()).anyMatch(h -> {
				List<Class<?>> k = new ArrayList<>(List.of(h.getParameterTypes()));
				k.add(h.getReturnType());
				return h.getName().equals(x.getKey()) && k.equals(x.getValue()) && java.lang.reflect.Modifier.isStatic(h.getModifiers());
			});
			if (n != 1 || !dung) thieu.add(x.getKey());
		}
		Kiem.dung("ba hàm bị chặn có trong jar Runeforged, đúng chữ ký, không trùng tên", thieu.isEmpty(), thieu);
		byte[] goc = tep(dich), tran = tep("dqboss.Tran");
		TreeSet<String> ten = new TreeSet<>();
		var tim = java.util.regex.Pattern.compile("monster_level_[a-z_]+").matcher(new String(goc, StandardCharsets.ISO_8859_1));
		while (tim.find()) ten.add(tim.group());
		Kiem.dung("lưới an toàn biết đủ mọi phần cộng theo cấp trong jar", ten.size() == 6 && ten.stream().allMatch(x -> co(tran, x)) && co(goc, "runeforged"), ten);
		Path mod = Path.of(System.getProperty("dq2.res")).resolve("../..").normalize(); // không lớp nào gọi mixin nên bài thử không có bản đã biên dịch: đọc mã nguồn
		String minh = Files.readString(mod.resolve("src/dqboss/mixin/RuneforgedCapMixin.java"));
		Kiem.dung("mixin nhắm đúng lớp, dùng đúng thẻ của Tran", minh.contains('"' + Tran.THE_KHONG_CAP + '"') && minh.contains('"' + dich + '"'), Tran.THE_KHONG_CAP);
		Kiem.dung("mixin có khai trong dqboss.mixins.json, cả ba chỗ chèn đều require = 0", Files.readString(mod.resolve("dqboss.mixins.json")).contains("\"RuneforgedCapMixin\"") && minh.split("@Inject", -1).length == 4 && minh.split("require = 0\\)", -1).length == 4, "");
	}
}
