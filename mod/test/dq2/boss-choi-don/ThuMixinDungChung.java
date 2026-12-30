package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.tools.ToolProvider;

/**
 * Mixin bảo vệ boss, đánh dấu quái lồng và giữ công trình phải nằm ở mục "mixins" thì chơi đơn mới có. Chúng viết require = 0 nên chèn hụt thì game
 * vẫn mở mà im lặng mất tác dụng, cả ở server riêng: bài này đối chiếu từng điểm chèn với jar thật.
 */
public class ThuMixinDungChung {
	private static final List<String> BOSS = List.of("ChuaNguoiMixin", "ContainmentCircletDispenseMixin", "ContainmentCircletMixin", "EndermanMixin", "LassoTypeMixin", "LivingEntityMixin", "NhamMixin",
		"PickupHandlerMixin", "RuneforgedCapMixin", "RuneforgedDaMixin", "RuneforgedEliteMixin", "WardenMixin", "ZombieMixin");
	private static final List<String> QUAN_TRI = List.of("BaseSpawnerMixin", "StructureSetMixin", "StructureTemplateManagerMixin", "TrialSpawnerMixin");
	/** Mod không có trong lớp nền của bài thử (dây moblassos, Carry On, Arcana Novum): chỉ xét được @Pseudo và require. */
	private static final List<String> VANG = List.of("fuzs/moblassos/", "tschipp/carryon/", "net/borisshoes/arcananovum/");

	private static final Path LOP = Path.of("lop-dung-chung");

	private static Path mod() {
		return Path.of(System.getProperty("dq2.res")).resolve("../..").normalize();
	}

	private static List<String> muc(JsonObject o, String ten) {
		List<String> ra = new ArrayList<>();
		if (o.has(ten)) o.getAsJsonArray(ten).forEach(x -> ra.add(x.getAsString()));
		return ra;
	}

	private static ClassModel lop(String duong) throws Exception {
		Path rieng = LOP.resolve(duong + ".class");
		if (Files.exists(rieng)) return ClassFile.of().parse(Files.readAllBytes(rieng));
		try (InputStream v = ThuMixinDungChung.class.getResourceAsStream("/" + duong + ".class")) {
			return v == null ? null : ClassFile.of().parse(v.readAllBytes());
		}
	}

	private static List<Annotation> chuThich(AttributedElement e) {
		List<Annotation> ra = new ArrayList<>();
		e.findAttribute(Attributes.runtimeVisibleAnnotations()).ifPresent(x -> ra.addAll(x.annotations()));
		e.findAttribute(Attributes.runtimeInvisibleAnnotations()).ifPresent(x -> ra.addAll(x.annotations()));
		return ra;
	}

	private static Optional<AnnotationValue> gia(Annotation x, String ten) {
		return x.elements().stream().filter(e -> e.name().equalsString(ten)).map(AnnotationElement::value).findFirst();
	}

	private static List<String> chu(AnnotationValue v) {
		return switch (v) {
			case AnnotationValue.OfArray m -> m.values().stream().flatMap(x -> chu(x).stream()).toList();
			case AnnotationValue.OfString s -> List.of(s.stringValue());
			case AnnotationValue.OfClass c -> List.of(c.classSymbol().descriptorString().replaceAll("^L|;$", ""));
			default -> List.of(v.toString());
		};
	}

	/** Mọi tên khai trong tệp đều có mã nguồn, không tên nào khai hai mục. */
	private static JsonObject cauHinh(String ten, String goi) throws Exception {
		JsonObject o = JsonParser.parseString(Files.readString(mod().resolve(ten))).getAsJsonObject();
		List<String> moi = new ArrayList<>(), thieu = new ArrayList<>();
		for (String m : List.of("mixins", "server", "client")) moi.addAll(muc(o, m));
		for (String x : moi) if (!Files.exists(mod().resolve("src/" + goi + "/mixin/" + x + ".java"))) thieu.add(x);
		Set<String> khac = new HashSet<>(moi);
		Kiem.dung(ten + ": mọi lớp khai đều có thật", thieu.isEmpty() && !moi.isEmpty(), moi.size() + " lớp, thiếu " + thieu);
		Kiem.dung(ten + ": không lớp nào khai hai lần", khac.size() == moi.size(), "");
		return o;
	}

	private static void dich(String goi, List<String> ten) throws Exception {
		Files.createDirectories(LOP);
		List<String> ts = new ArrayList<>(List.of("-proc:none", "-encoding", "UTF-8", "-nowarn", "-implicit:none", "-cp", System.getProperty("java.class.path"), "-d", LOP.toString()));
		for (String x : ten) ts.add(mod().resolve("src/" + goi + "/mixin/" + x + ".java").toString());
		int ma = ToolProvider.getSystemJavaCompiler().run(null, null, null, ts.toArray(String[]::new));
		Kiem.dung(goi + ": mixin biên dịch được", ma == 0, ma);
	}

	private static void soat(String goi, String ten) throws Exception {
		ClassModel m = lop(goi + "/mixin/" + ten);
		List<Annotation> tren = chuThich(m);
		Annotation dau = tren.stream().filter(x -> x.className().stringValue().endsWith("/Mixin;")).findFirst().orElseThrow();
		boolean ngoai = gia(dau, "targets").isPresent();
		Kiem.dung(ten + ": nhắm mod khác thì phải là @Pseudo", !ngoai || tren.stream().anyMatch(x -> x.className().stringValue().endsWith("/Pseudo;")), ngoai);
		int chen = 0;
		for (MethodModel h : m.methods()) for (Annotation x : chuThich(h)) {
			if (gia(x, "at").isEmpty()) continue;
			chen++;
			List<String> ham = chu(gia(x, "method").orElseThrow());
			Kiem.dung(ten + ": require = 0", gia(x, "require").orElse(null) instanceof AnnotationValue.OfInt i && i.intValue() == 0, ham);
			AnnotationValue at = gia(x, "at").orElseThrow();
			Annotation cho = (at instanceof AnnotationValue.OfArray ds ? (AnnotationValue.OfAnnotation) ds.values().getFirst() : (AnnotationValue.OfAnnotation) at).annotation();
			Optional<String> diem = gia(cho, "target").map(v -> chu(v).getFirst());
			for (String d : chu(gia(dau, "value").or(() -> gia(dau, "targets")).orElseThrow())) {
				String dich = d.replace('.', '/');
				ClassModel game = lop(dich);
				if (game == null && VANG.stream().anyMatch(dich::startsWith)) continue;
				for (String f : ham) {
					var trung = game == null ? List.<MethodModel>of() : game.methods().stream().filter(y -> f.contains("(") ? f.equals(y.methodName().stringValue() + y.methodType().stringValue()) : f.equals(y.methodName().stringValue())).toList();
					long so = trung.size() != 1 ? 0 : diem.isEmpty() ? 1 : trung.getFirst().code().orElseThrow().elementStream()
						.filter(y -> y instanceof InvokeInstruction g && diem.get().equals("L" + g.owner().asInternalName() + ";" + g.name().stringValue() + g.type().stringValue())).count();
					Kiem.dung(ten + ": điểm chèn có thật trong " + dich.replaceAll(".*/", "") + "." + f.replaceAll("\\(.*", ""), trung.size() == 1 && so > 0, trung.size() + " hàm, " + so + " chỗ");
				}
			}
		}
		Kiem.dung(ten + ": có hàm chèn", chen > 0, chen);
	}

	public static void main(String[] a) throws Exception {
		JsonObject boss = cauHinh("dqboss.mixins.json", "dqboss"), quanTri = cauHinh("quantri.mixins.json", "quantri");
		Kiem.dung("mixin bảo vệ boss gắn cả ở chơi đơn", muc(boss, "mixins").containsAll(BOSS), BOSS.size());
		Kiem.dung("PlayerListMixin gọi Bảng Dự Án của server riêng nên ở lại mục server", muc(boss, "server").equals(List.of("PlayerListMixin")), muc(boss, "server"));
		Kiem.dung("đánh dấu quái lồng, giữ công trình gắn cả ở chơi đơn; phần quản trị thì không", muc(quanTri, "mixins").equals(QUAN_TRI), muc(quanTri, "mixins"));
		dich("dqboss", BOSS);
		dich("quantri", QUAN_TRI);
		for (String x : BOSS) soat("dqboss", x);
		for (String x : QUAN_TRI) soat("quantri", x);
		Kiem.xong();
	}
}
