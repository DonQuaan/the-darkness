package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import java.io.InputStream;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import javax.tools.ToolProvider;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Thân boss dữ liệu: tốc của ravager, ngựa chồm, thú cuộn mình, chỗ kéo boss về; điểm chèn của từng mixin giữ thân còn đúng với jar game đang dùng
 * (require = 0 nên chèn hụt thì game vẫn chạy mà im lặng mất tác dụng: chỉ bài này bắt được); và mọi loại thân trong dữ liệu đều đã được soát.
 */
public class ThuGiuThan {
	/** Mixin giữ thân, viết với require = 0. */
	private static final List<String> MIXIN = List.of("CanCauMixin", "DiCanMixin", "DoiLoaiMixin", "EndermanNangMixin", "RavagerMixin", "RuaMixin", "StriderMixin", "WitchMixin");
	/** Loại thân đã đọc mã gốc trong jar 26.4.1; bảng đầy đủ nằm trong ghi chép thiết kế vòng 5B. Thêm thân mới thì đọc mã của nó trước. */
	private static final Set<String> DA_SOAT = Set.of("armadillo", "axolotl", "bee", "blaze", "bogged", "breeze", "cave_spider", "dolphin", "drowned", "elder_guardian", "enderman", "endermite", "evoker",
		"fox", "frog", "ghast", "giant", "goat", "happy_ghast", "hoglin", "horse", "husk", "illusioner", "iron_golem", "phantom", "piglin", "piglin_brute", "pillager", "polar_bear", "pufferfish",
		"ravager", "silverfish", "skeleton", "skeleton_horse", "sniffer", "snow_golem", "spider", "squid", "stray", "strider", "turtle", "vex", "vindicator", "witch", "wither_skeleton", "wolf",
		"zoglin", "zombie", "zombie_villager", "zombified_piglin");

	private static final Path LOP_MIXIN = Path.of("lop-mixin");

	private static class Voi extends Ravager {
		AttributeInstance toc, no;

		private Voi() {
			super(null, null);
		}

		@Override public @Nullable AttributeInstance getAttribute(Holder<Attribute> a) {
			return a == net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED ? toc : a == net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE ? no : null;
		}

		@Override public double getAttributeBaseValue(Holder<Attribute> a) { return getAttribute(a).getBaseValue(); }
	}

	private static class Ngua extends SkeletonHorse {
		boolean chom, an;

		private Ngua() {
			super(null, null);
		}

		@Override public boolean isStanding() { return chom; }
		@Override public boolean isEating() { return an; }
		@Override public void clearStanding() { chom = false; }
		@Override public void setEating(boolean x) { an = x; }
	}

	private static class TeTe extends Armadillo {
		ArmadilloState the;

		private TeTe() {
			super(null, null);
		}

		@Override public boolean isScared() { return the != ArmadilloState.IDLE; }
		@Override public void switchToState(ArmadilloState x) { the = x; }
	}

	private static class CoThe extends Voi {
		Set<String> the = new HashSet<>();
		UUID ma;

		@Override public Set<String> entityTags() { return the; }
		@Override public UUID getUUID() { return ma; }
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		ravager();
		dungSung();
		nhanRa();
		choVe();
		thuTu();
		dichMixin();
		for (String x : MIXIN) mixin(x);
		moiThan();
		Kiem.xong();
	}

	/** Đúng hai dòng cuối của Ravager.aiStep: kéo tốc gốc về 0,3, hoặc về 0 khi khựng. */
	private static void moiTick(Voi v, boolean khung) {
		v.toc.setBaseValue(khung ? 0 : Mth.lerp(0.1, v.toc.getBaseValue(), 0.3));
	}

	private static void ravager() throws Exception {
		Voi v = rong(Voi.class);
		v.toc = new AttributeInstance(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, x -> {});
		v.no = new AttributeInstance(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, x -> {});
		v.toc.setBaseValue(0.2);
		for (int i = 0; i < 200; i++) moiTick(v, false);
		Kiem.gan("không ai giữ thì tốc 0,2 trôi về 0,3 (lỗi cũ)", v.toc.getBaseValue(), 0.3, 1e-6);
		GiuThan g = new GiuThan();
		g.dau(v);
		Kiem.gan("chưa nhận boss thì không đụng vào tốc", v.toc.getBaseValue(), 0.3, 1e-6);
		v.toc.setBaseValue(0.2);
		g.nhan(v);
		Kiem.gan("nhận boss: cầu gió và thuốc nổ không thổi văng được", v.no.getBaseValue(), 1, 0);
		moiTick(v, false); // con thú chạy trước nhịp trận đầu tiên
		double lech = 0;
		for (int i = 0; i < 400; i++) {
			g.dau(v);
			lech = Math.max(lech, Math.abs(v.toc.getBaseValue() - 0.2));
			g.cuoi(v);
			moiTick(v, i % 50 == 7);
		}
		Kiem.gan("400 tick: đầu nhịp nào tốc cũng đúng số của boss", lech, 0, 0);
		// luật sân Trời Đêm nhân 1,15 giữa nhịp rồi trả lại: lớp ấy phải sống
		g.dau(v);
		v.toc.setBaseValue(0.2 * 1.15);
		g.cuoi(v);
		for (int i = 0; i < 40; i++) {
			moiTick(v, false);
			g.dau(v);
			g.cuoi(v);
		}
		Kiem.gan("luật sân tăng tốc giữa trận thì giữ đúng số đã tăng", v.toc.getBaseValue(), 0.23, 1e-12);
		v.toc.setBaseValue(0.2);
		g.cuoi(v);
		moiTick(v, false);
		g.dau(v);
		Kiem.gan("luật sân trả tốc lại thì về số cũ", v.toc.getBaseValue(), 0.2, 0);
	}

	private static void dungSung() throws Exception {
		GiuThan g = new GiuThan();
		Ngua n = rong(Ngua.class);
		n.chom = n.an = true;
		g.dau(n);
		Kiem.dung("ngựa chồm hay cúi ăn cỏ thì đi tiếp ngay nhịp sau", !n.chom && !n.an, n.chom + " " + n.an);
		TeTe t = rong(TeTe.class);
		t.the = Armadillo.ArmadilloState.ROLLING;
		g.dau(t);
		Kiem.dung("thú cuộn mình thì duỗi ra ngay, không giữ nửa sát thương", t.the == Armadillo.ArmadilloState.IDLE, t.the);
	}

	private static LoaiBoss loai(String ma, EntityType<? extends Mob> than) {
		return new LoaiBoss(ma, "Thử", 400, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, than, l -> l.soGd = 3);
	}

	private static void nhanRa() throws Exception {
		CoThe m = rong(CoThe.class);
		m.the = new HashSet<>();
		m.ma = UUID.randomUUID();
		SoTran.dang.put(m.ma, new Tran(loai("thu_giu", EntityTypes.RAVAGER), m.ma, null, Vec3.ZERO));
		Kiem.dung("không mang thẻ thì không phải boss", !GiuThan.la(m) && !GiuThan.khongDoiLoai(m), m.the);
		m.the.add(DqBoss.THE);
		Kiem.dung("boss dữ liệu đang có trận", GiuThan.la(m) && GiuThan.khongDoiLoai(m), m.the);
		SoTran.dang.put(m.ma, new Tran(LoaiBoss.MOC_TINH, m.ma, null, Vec3.ZERO));
		Kiem.dung("boss gốc của 1.5 không qua phần giữ thân", !GiuThan.la(m), LoaiBoss.MOC_TINH.ma);
		SoTran.dang.remove(m.ma);
		Kiem.dung("có thẻ mà không có trận thì thôi", !GiuThan.la(m), "");
		m.the.clear();
		m.the.add(DqBoss.LINH);
		Kiem.dung("lính của boss không đổi loài", !GiuThan.la(m) && GiuThan.khongDoiLoai(m), m.the);
	}

	private static void choVe() {
		Vec3 nha = new Vec3(100, 64, -20);
		Kiem.dung("giữa sân trống: về đúng giữa sân", GiuThan.choVe(nha, c -> c, c -> true).equals(nha), "");
		Vec3 canh = GiuThan.choVe(nha, c -> c, c -> c.distanceTo(nha) > 3);
		Kiem.dung("giữa sân bị lấp: chỗ trống gần nhất, không vào trong khối", canh.distanceTo(nha) > 3 && canh.distanceTo(nha) < 4.01, canh);
		Vec3 noc = GiuThan.choVe(nha, c -> c.add(0, 2, 0), c -> c.y > 65);
		Kiem.dung("đống khối thấp: đứng lên trên đống", noc.equals(nha.add(0, 2, 0)), noc);
		Kiem.dung("quanh đó toàn vực (không có sàn): vẫn giữa sân", GiuThan.choVe(nha, c -> null, c -> c != nha && !c.equals(nha)).equals(nha), "");
		Vec3 mep = GiuThan.choVe(nha, c -> c.distanceTo(nha) < 5 ? null : c, c -> c.distanceTo(nha) >= 5);
		Kiem.dung("giữa sân bị đào thủng: về mép hố còn sàn, không thả lại xuống hố", mep.distanceTo(nha) >= 5 && mep.distanceTo(nha) < 6.01, mep);
		Kiem.dung("sàn sâu hơn 5 khối thì không tính", GiuThan.choVe(nha, c -> c.add(0, -6, 0), c -> c.y < 60).equals(nha), "");
	}

	/** tick() luôn gọi cuoi(), kể cả khi nhip() ra sớm vì vùng của boss chưa nạp: dau() phải đứng trước lối ra ấy, không thì cuoi() nhớ nhầm tốc đã trôi. */
	private static void thuTu() throws Exception {
		MethodModel nhip = lop("dqboss/Tran").methods().stream().filter(x -> x.methodName().equalsString("nhip")).findFirst().orElseThrow();
		List<String> goi = nhip.code().orElseThrow().elementStream().filter(x -> x instanceof InvokeInstruction).map(x -> ((InvokeInstruction) x).name().stringValue()).toList();
		int dau = goi.indexOf("dau"), som = goi.indexOf("areEntitiesLoaded");
		Kiem.dung("trả tốc cho thân trước mọi lối ra sớm của nhịp", dau >= 0 && som >= 0 && dau < som, dau + " trước " + som);
	}

	// ---------- Điểm chèn của mixin ----------
	/** Không lớp nào gọi tới mixin nên javac của bài thử không tự dịch chúng: dịch từ nguồn mới nhất vào thư mục riêng. */
	private static void dichMixin() throws Exception {
		Path nguon = Path.of(System.getProperty("dq2.res")).resolve("../../src/dqboss/mixin");
		Files.createDirectories(LOP_MIXIN);
		List<String> ts = new ArrayList<>(List.of("-proc:none", "-encoding", "UTF-8", "-nowarn", "-implicit:none", "-cp", System.getProperty("java.class.path"), "-d", LOP_MIXIN.toString()));
		for (String x : MIXIN) ts.add(nguon.resolve(x + ".java").toString());
		int ma = ToolProvider.getSystemJavaCompiler().run(null, null, null, ts.toArray(String[]::new));
		Kiem.dung("mixin giữ thân biên dịch được", ma == 0, ma);
	}

	private static ClassModel lop(String duong) throws Exception {
		Path rieng = LOP_MIXIN.resolve(duong + ".class");
		if (Files.exists(rieng)) return ClassFile.of().parse(Files.readAllBytes(rieng));
		try (InputStream v = ThuGiuThan.class.getResourceAsStream("/" + duong + ".class")) {
			return ClassFile.of().parse(v.readAllBytes());
		}
	}

	private static List<Annotation> chuThich(java.lang.classfile.AttributedElement e) {
		List<Annotation> ra = new ArrayList<>();
		e.findAttribute(Attributes.runtimeVisibleAnnotations()).ifPresent(x -> ra.addAll(x.annotations()));
		e.findAttribute(Attributes.runtimeInvisibleAnnotations()).ifPresent(x -> ra.addAll(x.annotations()));
		return ra;
	}

	private static Optional<AnnotationValue> gia(Annotation x, String ten) {
		return x.elements().stream().filter(e -> e.name().equalsString(ten)).map(AnnotationElement::value).findFirst();
	}

	private static String chu(AnnotationValue v) {
		return switch (v) {
			case AnnotationValue.OfArray m -> chu(m.values().getFirst());
			case AnnotationValue.OfString s -> s.stringValue();
			case AnnotationValue.OfClass c -> c.classSymbol().descriptorString().replaceAll("^L|;$", "");
			default -> v.toString();
		};
	}

	private static void mixin(String ten) throws Exception {
		JsonObject o = JsonParser.parseString(Files.readString(Path.of(System.getProperty("dq2.res")).resolve("../../dqboss.mixins.json"))).getAsJsonObject();
		Kiem.dung(ten + ": có tên trong dqboss.mixins.json, chạy cả ở chơi đơn", o.getAsJsonArray("mixins").toString().contains("\"" + ten + "\""), "");
		ClassModel m = lop("dqboss/mixin/" + ten);
		Annotation dau = chuThich(m).stream().filter(x -> x.className().stringValue().endsWith("/Mixin;")).findFirst().orElseThrow();
		String dich = gia(dau, "value").or(() -> gia(dau, "targets")).map(ThuGiuThan::chu).orElseThrow().replace('.', '/');
		ClassModel game = lop(dich);
		int chen = 0;
		for (MethodModel h : m.methods()) for (Annotation x : chuThich(h)) {
			if (gia(x, "at").isEmpty()) continue;
			chen++;
			String ham = chu(gia(x, "method").orElseThrow());
			Kiem.dung(ten + ": require = 0", gia(x, "require").orElseThrow() instanceof AnnotationValue.OfInt i && i.intValue() == 0, ham);
			List<MethodModel> trung = game.methods().stream().filter(y -> ham.contains("(") ? ham.equals(y.methodName().stringValue() + y.methodType().stringValue()) : ham.equals(y.methodName().stringValue())).toList();
			Kiem.dung(ten + ": đúng một hàm " + ham.replaceAll("\\(.*", "") + " trong " + dich.replaceAll(".*/", ""), trung.size() == 1, trung.size());
			if (trung.size() != 1) continue;
			AnnotationValue at = gia(x, "at").orElseThrow();
			Annotation cho = (at instanceof AnnotationValue.OfArray ds ? (AnnotationValue.OfAnnotation) ds.values().getFirst() : (AnnotationValue.OfAnnotation) at).annotation();
			Optional<String> diem = gia(cho, "target").map(ThuGiuThan::chu);
			if (diem.isEmpty()) {
				if (h.methodType().stringValue().contains("CallbackInfo")) {
					String can = trung.getFirst().methodType().stringValue();
					String co = h.methodType().stringValue().replaceAll("Lorg/spongepowered/[^;]*;\\)V$", ")");
					Kiem.dung(ten + ": tham số khớp hàm gốc", can.startsWith(co), co);
				}
				continue;
			}
			long so = trung.getFirst().code().orElseThrow().elementStream().filter(y -> switch (y) {
				case InvokeInstruction g -> diem.get().equals("L" + g.owner().asInternalName() + ";" + g.name().stringValue() + g.type().stringValue());
				case FieldInstruction f -> diem.get().equals("L" + f.owner().asInternalName() + ";" + f.name().stringValue() + ":" + f.type().stringValue());
				default -> false;
			}).count();
			Kiem.dung(ten + ": điểm chèn có thật", so > 0, so + " chỗ");
		}
		Kiem.dung(ten + ": có hàm chèn", chen > 0, chen);
	}

	/** Thân mới trong dữ liệu mà chưa ai đọc mã gốc của nó thì bài này đỏ. */
	private static void moiThan() {
		Map<String, Integer> dem = new TreeMap<>();
		Kho2.tatCa("boss").forEach((ma, o) -> dem.merge(o.get("than").getAsString(), 1, Integer::sum));
		Set<String> la = new TreeSet<>(dem.keySet());
		la.removeAll(DA_SOAT);
		Kiem.dung("mọi loại thân trong dữ liệu đều đã soát mã gốc", !dem.isEmpty() && la.isEmpty(), dem.size() + " loại, chưa soát " + la);
	}
}
